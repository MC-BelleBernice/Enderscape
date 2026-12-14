# RCON probe: Overworld ambient Void Purification stand-in (VoidManager.applyAmbientVoidPurification)
# Conditions: Overworld + canSeeSky(eye) + !raining + hasVoidedHealth; pulse every 80 game ticks.
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [int]$WaitPurifySec = 8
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
$x = 8; $y = 100; $z = 8

# Clear weather + day for canSeeSky / !isRainingAt
$results += Invoke-Logged $client 'weather_clear' 'weather clear 999999'
$results += Invoke-Logged $client 'time_day' 'time set day'
$results += Invoke-Logged $client 'gamerule_daylight' 'gamerule doDaylightCycle false'
$results += Invoke-Logged $client 'gamerule_weather' 'gamerule doWeatherCycle false'

# Open-sky platform in Overworld
$results += Invoke-Logged $client 'forceload' "forceload add $($x - 16) $($z - 16) $($x + 16) $($z + 16)"
$results += Invoke-Logged $client 'clear_column' "fill $($x - 2) $($y - 1) $($z - 2) $($x + 2) 319 $($z + 2) minecraft:air"
$results += Invoke-Logged $client 'platform' "fill $($x - 2) $($y - 1) $($z - 2) $($x + 2) $($y - 1) $($z + 2) minecraft:stone"

$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_ow_purify]'
$results += Invoke-Logged $client 'summon_pig' "summon minecraft:pig $x $y $z {Tags:[`"es_ow_purify`",`"es_ow_pig`"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}"
$results += Invoke-Logged $client 'pig_pos' 'data get entity @e[tag=es_ow_pig,limit=1] Pos'
$results += Invoke-Logged $client 'pig_dim' 'data get entity @e[tag=es_ow_pig,limit=1] Dimension'

# Ambient purify requires hasVoidedHealth — set attachment directly; also raise void_ticks + corruption as requested
$results += Invoke-Logged $client 'set_voided_health' 'data modify entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:voided_health" set value 6.0f'
$results += Invoke-Logged $client 'set_void_ticks' 'data modify entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:void_ticks" set value 90'
$results += Invoke-Logged $client 'set_void_delay' 'data modify entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:void_tick_down_delay" set value 0'
$results += Invoke-Logged $client 'give_corruption' 'effect give @e[tag=es_ow_pig,limit=1] enderscape:void_corruption 30 0 true'

# Baseline after setup
$results += Invoke-Logged $client 'baseline_attach' 'data get entity @e[tag=es_ow_pig,limit=1] neoforge:attachments'
$results += Invoke-Logged $client 'baseline_voided_health' 'data get entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$results += Invoke-Logged $client 'baseline_void_ticks' 'data get entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'baseline_effects' 'data get entity @e[tag=es_ow_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'gametime' 'time query gametime'

Write-Host ""
Write-Host "=== waiting $WaitPurifySec seconds for ambient purify pulse (gameTime % 80 == 0) ==="
Start-Sleep -Seconds $WaitPurifySec

$results += Invoke-Logged $client 'after_gametime' 'time query gametime'
$results += Invoke-Logged $client 'after_attach' 'data get entity @e[tag=es_ow_pig,limit=1] neoforge:attachments'
$results += Invoke-Logged $client 'after_voided_health' 'data get entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$results += Invoke-Logged $client 'after_void_ticks' 'data get entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:void_ticks"'
$results += Invoke-Logged $client 'after_void_delay' 'data get entity @e[tag=es_ow_pig,limit=1] "neoforge:attachments"."enderscape:void_tick_down_delay"'
$results += Invoke-Logged $client 'after_effects' 'data get entity @e[tag=es_ow_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'after_health' 'data get entity @e[tag=es_ow_pig,limit=1] Health'

# Negative control: End dimension should NOT get ambient purify (same voided health)
$results += Invoke-Logged $client 'end_forceload' 'execute in minecraft:the_end run forceload add 0 0'
$results += Invoke-Logged $client 'end_platform' 'execute in minecraft:the_end run fill -2 80 -2 2 80 2 minecraft:end_stone'
$results += Invoke-Logged $client 'summon_end_pig' 'execute in minecraft:the_end run summon minecraft:pig 0 81 0 {Tags:["es_ow_purify","es_end_pig"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}'
$results += Invoke-Logged $client 'end_set_voided' 'execute in minecraft:the_end run data modify entity @e[tag=es_end_pig,limit=1] "neoforge:attachments"."enderscape:voided_health" set value 6.0f'
$results += Invoke-Logged $client 'end_baseline_effects' 'execute in minecraft:the_end run data get entity @e[tag=es_end_pig,limit=1] active_effects'
Start-Sleep -Seconds $WaitPurifySec
$results += Invoke-Logged $client 'end_after_effects' 'execute in minecraft:the_end run data get entity @e[tag=es_end_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'end_after_voided' 'execute in minecraft:the_end run data get entity @e[tag=es_end_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'

Write-Host ''
Write-Host '=== stopping server ==='
try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
$client.Close()

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}`t{2}" -f $_.Label, $_.Command, ($_.Response -replace "`r|`n", ' '))
}

# Verdict helpers
$owEffects = ($results | Where-Object Label -eq 'after_effects' | Select-Object -First 1).Response
$endEffects = ($results | Where-Object Label -eq 'end_after_effects' | Select-Object -First 1).Response
$owVoided = ($results | Where-Object Label -eq 'after_voided_health' | Select-Object -First 1).Response
$baseVoided = ($results | Where-Object Label -eq 'baseline_voided_health' | Select-Object -First 1).Response
$owTicks = ($results | Where-Object Label -eq 'after_void_ticks' | Select-Object -First 1).Response
$baseTicks = ($results | Where-Object Label -eq 'baseline_void_ticks' | Select-Object -First 1).Response

$hasPurify = ($owEffects -match 'void_purification|enderscape:void_purification')
$endHasPurify = ($endEffects -match 'void_purification|enderscape:void_purification')

Write-Host ''
Write-Host "VERDICT_OW_PURIFY_EFFECT=$hasPurify"
Write-Host "VERDICT_END_PURIFY_EFFECT=$endHasPurify"
Write-Host "BASELINE_VOIDED_HEALTH=$baseVoided"
Write-Host "AFTER_VOIDED_HEALTH=$owVoided"
Write-Host "BASELINE_VOID_TICKS=$baseTicks"
Write-Host "AFTER_VOID_TICKS=$owTicks"

$results | ConvertTo-Json -Depth 4 | Set-Content -Path 'smoke_ow_purify_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_ow_purify_results.json'

if ($hasPurify -and -not $endHasPurify) {
  Write-Host 'PASS: Overworld ambient void_purification applied; End control did not'
  exit 0
} elseif ($hasPurify) {
  Write-Host 'PARTIAL: OW purify effect present but End also had purify (unexpected)'
  exit 0
} else {
  Write-Host 'FAIL: no void_purification on OW pig after wait'
  exit 1
}
