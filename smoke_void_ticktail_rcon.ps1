# RCON: VoidManager tickTail — living gains void_ticks; living NOT discarded at max; item destroys
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [int]$WaitGainSec = 6,
  [int]$WaitMaxLivingSec = 3,
  [int]$WaitItemDestroySec = 3,
  [switch]$NoStop
)

$ErrorActionPreference = 'Stop'

function New-RconPacket([int]$Id, [int]$Type, [string]$Body) {
  $bodyBytes = [System.Text.Encoding]::ASCII.GetBytes($Body)
  $len = 4 + 4 + $bodyBytes.Length + 2
  $ms = New-Object System.IO.MemoryStream
  $bw = New-Object System.IO.BinaryWriter $ms
  $bw.Write([int32]$len)
  $bw.Write([int32]$Id)
  $bw.Write([int32]$Type)
  if ($bodyBytes.Length -gt 0) { $bw.Write($bodyBytes) }
  $bw.Write([byte]0)
  $bw.Write([byte]0)
  $bw.Flush()
  return $ms.ToArray()
}

function Read-RconPacket([System.Net.Sockets.NetworkStream]$Stream) {
  $lenBuf = New-Object byte[] 4
  $read = 0
  while ($read -lt 4) {
    $n = $Stream.Read($lenBuf, $read, 4 - $read)
    if ($n -le 0) { throw 'RCON connection closed while reading length' }
    $read += $n
  }
  $len = [BitConverter]::ToInt32($lenBuf, 0)
  $payload = New-Object byte[] $len
  $read = 0
  while ($read -lt $len) {
    $n = $Stream.Read($payload, $read, $len - $read)
    if ($n -le 0) { throw 'RCON connection closed while reading payload' }
    $read += $n
  }
  $id = [BitConverter]::ToInt32($payload, 0)
  $type = [BitConverter]::ToInt32($payload, 4)
  $bodyLen = $len - 10
  $body = ''
  if ($bodyLen -gt 0) {
    $body = [System.Text.Encoding]::ASCII.GetString($payload, 8, $bodyLen)
  }
  return [pscustomobject]@{ Id = $id; Type = $type; Body = $body }
}

function Invoke-RconCommand([System.Net.Sockets.TcpClient]$Client, [string]$Command, [int]$Id = 2) {
  $stream = $Client.GetStream()
  $bytes = New-RconPacket -Id $Id -Type 2 -Body $Command
  $stream.Write($bytes, 0, $bytes.Length)
  $stream.Flush()
  $pkt = Read-RconPacket $stream
  return $pkt.Body
}

function Connect-Rcon {
  param([string]$HostName, [int]$Port, [string]$Password)
  $client = New-Object System.Net.Sockets.TcpClient
  $client.ReceiveTimeout = 30000
  $client.SendTimeout = 15000
  $client.Connect($HostName, $Port)
  $stream = $client.GetStream()
  $auth = New-RconPacket -Id 1 -Type 3 -Body $Password
  $stream.Write($auth, 0, $auth.Length)
  $stream.Flush()
  $resp = Read-RconPacket $stream
  if ($resp.Id -eq -1) { throw 'RCON auth failed' }
  return $client
}

function Wait-ForDone {
  param([string]$LogPath, [int]$TimeoutSec = 720)
  $deadline = (Get-Date).AddSeconds($TimeoutSec)
  $pos = 0
  while ((Get-Date) -lt $deadline) {
    if (Test-Path $LogPath) {
      $fs = [System.IO.File]::Open($LogPath, 'Open', 'Read', 'ReadWrite')
      try {
        if ($fs.Length -gt $pos) {
          $fs.Position = $pos
          $sr = New-Object System.IO.StreamReader($fs)
          $chunk = $sr.ReadToEnd()
          $pos = $fs.Position
          Write-Host $chunk -NoNewline
          if ($chunk -match 'Done \([0-9.]+s\)!') { return $true }
          if ($chunk -match 'Failed to start|Game crashed|Exception in server thread|BUILD FAILED|Could not reserve enough space') {
            return $false
          }
        }
      } finally { $fs.Close() }
    }
    Start-Sleep -Milliseconds 500
  }
  return $false
}

function Invoke-Logged {
  param($Client, [string]$Label, [string]$Command)
  Write-Host ""
  Write-Host ">>> [$Label] $Command"
  $body = Invoke-RconCommand -Client $Client -Command $Command
  Write-Host "RCON: $body"
  return [pscustomobject]@{ Label = $Label; Command = $Command; Response = $body }
}

function Get-VoidTicksFromResponse([string]$Body) {
  if ($Body -match 'entity data: (\d+)') { return [int]$Matches[1] }
  if ($Body -match '"enderscape:void_ticks":\s*(\d+)') { return [int]$Matches[1] }
  return -1
}

Write-Host '=== waiting for Done in log (skip if already up) ==='
$alreadyUp = $false
try {
  $probe = Connect-Rcon -HostName $HostName -Port $Port -Password $Password
  $probe.Close()
  $alreadyUp = $true
  Write-Host 'RCON already accepting connections; skipping Done wait'
} catch {
  $ok = Wait-ForDone -LogPath $LogPath -TimeoutSec 720
  if (-not $ok) {
    Write-Host 'FAIL: server did not reach Done'
    exit 2
  }
}

Write-Host ''
Write-Host '=== connecting RCON ==='
Start-Sleep -Seconds $(if ($alreadyUp) { 0 } else { 2 })
$client = $null
for ($i = 0; $i -lt 40; $i++) {
  try {
    $client = Connect-Rcon -HostName $HostName -Port $Port -Password $Password
    break
  } catch {
    Start-Sleep -Seconds 1
  }
}
if (-not $client) {
  Write-Host 'FAIL: could not connect RCON'
  exit 3
}

$results = @()
$x = 256; $y = -36; $z = -224

$locate = Invoke-Logged $client 'locate_void_depths' 'execute in minecraft:the_end run locate biome enderscape:void_depths'
$results += $locate
if ($locate.Response -match '\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]') {
  $x = [int]$Matches[1]; $y = [int]$Matches[2]; $z = [int]$Matches[3]
  Write-Host "Parsed locate coords: $x $y $z"
}

$results += Invoke-Logged $client 'forceload' "execute in minecraft:the_end run forceload add $($x - 16) $($z - 16) $($x + 16) $($z + 16)"
$results += Invoke-Logged $client 'platform' "execute in minecraft:the_end run fill $($x - 2) $($y - 1) $($z - 2) $($x + 2) $($y - 1) $($z + 2) minecraft:end_stone"
$results += Invoke-Logged $client 'kill_old' 'execute in minecraft:the_end run kill @e[tag=es_vt_probe]'

# --- A) Ambient void_ticks gain on living pig ---
$results += Invoke-Logged $client 'summon_pig_gain' "execute in minecraft:the_end run summon minecraft:pig $x $y $z {Tags:[`"es_vt_probe`",`"es_vt_pig_gain`"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b,Invulnerable:1b}"
$results += Invoke-Logged $client 'baseline_pig_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_gain,limit=1] "neoforge:attachments"."enderscape:void_ticks"'

Write-Host ""
Write-Host "=== waiting $WaitGainSec s for ambient void_ticks ==="
Start-Sleep -Seconds $WaitGainSec

$afterGain = Invoke-Logged $client 'after_pig_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_gain,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += $afterGain
$gainTicks = Get-VoidTicksFromResponse $afterGain.Response
$results += Invoke-Logged $client 'after_pig_present' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_gain,limit=1] Health'

# --- B) Living pig at max void_ticks must NOT be discarded ---
$results += Invoke-Logged $client 'summon_pig_max' "execute in minecraft:the_end run summon minecraft:pig $x $y $z {Tags:[`"es_vt_probe`",`"es_vt_pig_max`"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b,Invulnerable:1b}"
$results += Invoke-Logged $client 'set_pig_max_ticks' 'execute in minecraft:the_end run data modify entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_ticks" set value 90'
$results += Invoke-Logged $client 'set_pig_destr_high' 'execute in minecraft:the_end run data modify entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_destruction_ticks" set value 1200'
$results += Invoke-Logged $client 'confirm_pig_max_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'confirm_pig_destr' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_destruction_ticks"'

Write-Host ""
Write-Host "=== waiting $WaitMaxLivingSec s at max void_ticks (living must remain) ==="
Start-Sleep -Seconds $WaitMaxLivingSec

$livingAfter = Invoke-Logged $client 'living_after_max' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_max,limit=1] Health'
$results += $livingAfter
$results += Invoke-Logged $client 'living_after_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'living_after_destr' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_pig_max,limit=1] "neoforge:attachments"."enderscape:void_destruction_ticks"'
$results += Invoke-Logged $client 'living_count' 'execute in minecraft:the_end run execute as @e[tag=es_vt_pig_max] run data get entity @s UUID'

# --- C) Item entity at max void_ticks should destroy ---
# Use diamond (not void-immune / not lachryma recipe conversion target ideally)
$results += Invoke-Logged $client 'summon_item' "execute in minecraft:the_end run summon minecraft:item $x $y $z {Tags:[`"es_vt_probe`",`"es_vt_item`"],NoGravity:1b,Age:-32768,PickupDelay:32767,Item:{id:`"minecraft:dirt`",count:1}}"
$results += Invoke-Logged $client 'set_item_ticks' 'execute in minecraft:the_end run data modify entity @e[tag=es_vt_item,limit=1] "neoforge:attachments"."enderscape:void_ticks" set value 90'
$results += Invoke-Logged $client 'set_item_destr' 'execute in minecraft:the_end run data modify entity @e[tag=es_vt_item,limit=1] "neoforge:attachments"."enderscape:void_destruction_ticks" set value 1200'
$results += Invoke-Logged $client 'confirm_item_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_item,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'confirm_item_present' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_item,limit=1] Item'

Write-Host ""
Write-Host "=== waiting $WaitItemDestroySec s for item destruction (12.5%/tick after threshold) ==="
Start-Sleep -Seconds $WaitItemDestroySec

$itemAfter = Invoke-Logged $client 'item_after' 'execute in minecraft:the_end run data get entity @e[tag=es_vt_item,limit=1] Item'
$results += $itemAfter
$results += Invoke-Logged $client 'item_count_try' 'execute in minecraft:the_end run execute as @e[tag=es_vt_item] run data get entity @s UUID'

# Verdicts
$livingRemains = ($livingAfter.Response -notmatch 'No entity was found') -and ($livingAfter.Response -match 'entity data|Health')
$itemGone = ($itemAfter.Response -match 'No entity was found')
$gainOk = $gainTicks -gt 0

$verdict = [pscustomobject]@{
  pig_gained_void_ticks = $gainOk
  pig_void_ticks_value  = $gainTicks
  living_not_discarded  = $livingRemains
  item_destroyed        = $itemGone
  overall_pass          = ($gainOk -and $livingRemains -and $itemGone)
}

Write-Host ''
Write-Host '=== VERDICT ==='
$verdict | Format-List | Out-String | Write-Host

if (-not $NoStop) {
  Write-Host '=== stopping server ==='
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

$out = [pscustomobject]@{
  Verdict = $verdict
  Results = $results
}
$out | ConvertTo-Json -Depth 5 | Set-Content -Path 'smoke_void_ticktail_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_void_ticktail_results.json'

if (-not $verdict.overall_pass) { exit 4 }
exit 0
