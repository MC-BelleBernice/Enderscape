# RCON probe: ambient void ticks in enderscape:void_depths via summoned living entities
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [int]$WaitInBiomeSec = 6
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
          if ($chunk -match 'Done \([0-9.]+s\)!') {
            return $true
          }
          if ($chunk -match 'Failed to start|Game crashed|Exception in server thread|BUILD FAILED|Could not reserve enough space') {
            return $false
          }
        }
      } finally {
        $fs.Close()
      }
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

Write-Host '=== waiting for Done in log ==='
$ok = Wait-ForDone -LogPath $LogPath -TimeoutSec 720
if (-not $ok) {
  Write-Host 'FAIL: server did not reach Done'
  exit 2
}

Write-Host ''
Write-Host '=== connecting RCON ==='
Start-Sleep -Seconds 2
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

# Re-locate void_depths first
$locate = Invoke-Logged $client 'locate_void_depths' 'execute in minecraft:the_end run locate biome enderscape:void_depths'
$results += $locate

$x = 256; $y = -36; $z = -224
if ($locate.Response -match '\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]') {
  $x = [int]$Matches[1]
  $y = [int]$Matches[2]
  $z = [int]$Matches[3]
  Write-Host "Parsed locate coords: $x $y $z"
} else {
  Write-Host "Locate parse failed; using prior coords $x $y $z"
}

# forceload uses BLOCK coordinates (chunk containing that block). Spread a small area.
$results += Invoke-Logged $client 'forceload_biome' "execute in minecraft:the_end run forceload add $($x - 16) $($z - 16) $($x + 16) $($z + 16)"
$results += Invoke-Logged $client 'forceload_origin' 'execute in minecraft:the_end run forceload add 0 0'

# Platform so entities don't fall through void air at Y=-36
$results += Invoke-Logged $client 'platform' "execute in minecraft:the_end run fill $($x - 2) $($y - 1) $($z - 2) $($x + 2) $($y - 1) $($z + 2) minecraft:end_stone"

# Cleanup previous probes (all dimensions)
$results += Invoke-Logged $client 'kill_old' 'execute in minecraft:the_end run kill @e[tag=es_void_probe]'
$results += Invoke-Logged $client 'kill_old_ow' 'kill @e[tag=es_void_probe]'

# Summon directly in End void_depths (LivingEntity pig + armor stand; neither in void_immune)
$results += Invoke-Logged $client 'summon_pig' "execute in minecraft:the_end run summon minecraft:pig $x $y $z {Tags:[`"es_void_probe`",`"es_void_pig`"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}"
$results += Invoke-Logged $client 'summon_armor' "execute in minecraft:the_end run summon minecraft:armor_stand $x $y $z {Tags:[`"es_void_probe`",`"es_void_armor`"],NoGravity:1b,Marker:0b,PersistenceRequired:1b}"

# Also teleport (user requested teleport into coords) — reaffirm position
$results += Invoke-Logged $client 'tp_pig' "execute in minecraft:the_end run tp @e[tag=es_void_pig,limit=1] $x $y $z"
$results += Invoke-Logged $client 'tp_armor' "execute in minecraft:the_end run tp @e[tag=es_void_armor,limit=1] $x $y $z"

# Confirm biome + presence (query from End context)
$results += Invoke-Logged $client 'confirm_biome_pos' "execute in minecraft:the_end positioned $x $y $z run locate biome enderscape:void_depths"
$results += Invoke-Logged $client 'pig_pos' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] Pos'
$results += Invoke-Logged $client 'armor_pos' 'execute in minecraft:the_end run data get entity @e[tag=es_void_armor,limit=1] Pos'

# Baseline attachments in biome (t=0)
$results += Invoke-Logged $client 'baseline_pig_attach' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] neoforge:attachments'
$results += Invoke-Logged $client 'baseline_pig_health' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] Health'
$results += Invoke-Logged $client 'baseline_pig_effects' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'baseline_armor_attach' 'execute in minecraft:the_end run data get entity @e[tag=es_void_armor,limit=1] neoforge:attachments'
# effect query only accepts players — document failure on entities
$results += Invoke-Logged $client 'baseline_effect_query_pig' 'effect query @e[tag=es_void_pig,limit=1]'

Write-Host ""
Write-Host "=== waiting $WaitInBiomeSec seconds in void_depths ==="
Start-Sleep -Seconds $WaitInBiomeSec

# After wait: attachments, health, effects
$results += Invoke-Logged $client 'after_pig_attach' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] neoforge:attachments'
$results += Invoke-Logged $client 'after_pig_void_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'after_pig_void_delay' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] "neoforge:attachments"."enderscape:void_tick_down_delay"'
$results += Invoke-Logged $client 'after_pig_voided_health' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$results += Invoke-Logged $client 'after_pig_health' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] Health'
$results += Invoke-Logged $client 'after_pig_effects' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'after_pig_full' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1]'

$results += Invoke-Logged $client 'after_armor_attach' 'execute in minecraft:the_end run data get entity @e[tag=es_void_armor,limit=1] neoforge:attachments'
$results += Invoke-Logged $client 'after_armor_void_ticks' 'execute in minecraft:the_end run data get entity @e[tag=es_void_armor,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'after_armor_full' 'execute in minecraft:the_end run data get entity @e[tag=es_void_armor,limit=1]'

# Control: apply void_corruption then read active_effects (effect query is player-only)
$results += Invoke-Logged $client 'ctrl_effect_give' 'execute in minecraft:the_end run effect give @e[tag=es_void_pig,limit=1] enderscape:void_corruption 5 0 true'
$results += Invoke-Logged $client 'ctrl_effect_data' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'ctrl_effect_clear' 'execute in minecraft:the_end run effect clear @e[tag=es_void_pig,limit=1]'
$results += Invoke-Logged $client 'ctrl_after_clear_attach' 'execute in minecraft:the_end run data get entity @e[tag=es_void_pig,limit=1] neoforge:attachments'

Write-Host ''
Write-Host '=== stopping server ==='
try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
$client.Close()

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}`t{2}" -f $_.Label, $_.Command, ($_.Response -replace "`r|`n", ' '))
}
$results | ConvertTo-Json -Depth 4 | Set-Content -Path 'smoke_void_biome_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_void_biome_results.json'
exit 0
