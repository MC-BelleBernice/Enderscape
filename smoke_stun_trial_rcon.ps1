# RCON probe: stun immobilization + creative End trial spawner defaults
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [string]$OutJson = 'smoke_stun_trial_results.json',
  [switch]$SkipWait,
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
  $client.ReceiveTimeout = 20000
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

function Parse-Motion([string]$Body) {
  # e.g. Pig has the following entity data: [0.0d, -0.0784d, 0.0d]
  if ($Body -match '\[([-0-9.]+)d?,\s*([-0-9.]+)d?,\s*([-0-9.]+)d?\]') {
    return [pscustomobject]@{
      X = [double]$Matches[1]
      Y = [double]$Matches[2]
      Z = [double]$Matches[3]
      Raw = $Body
    }
  }
  return [pscustomobject]@{ X = $null; Y = $null; Z = $null; Raw = $Body }
}

if (-not $SkipWait) {
  Write-Host '=== waiting for Done in log ==='
  $ok = Wait-ForDone -LogPath $LogPath -TimeoutSec 720
  if (-not $ok) {
    Write-Host 'FAIL: server did not reach Done'
    exit 2
  }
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
$verdict = [ordered]@{
  stun_effect_id = $null
  stun_duration_ticks = $null
  stun_default_expected_ticks = 60
  stun_ticks_attachment = $null
  noai_flag = $null
  motion_samples = @()
  motion_max_abs_xz = $null
  stun_immobilized = $null
  end_trial_setblock = $null
  end_trial_spawn_data = $null
  end_trial_has_endermite = $null
  end_trial_has_rubblemite = $null
  vanilla_trial_contrast = $null
}

# Setup
$results += Invoke-Logged $client 'weather' 'weather clear'
$results += Invoke-Logged $client 'time' 'time set day'
$results += Invoke-Logged $client 'gamerule_day' 'gamerule doDaylightCycle false'
$results += Invoke-Logged $client 'forceload_ow' 'forceload add -1 -1 1 1'
$results += Invoke-Logged $client 'forceload_end' 'execute in minecraft:the_end run forceload add -1 -1 1 1'
$results += Invoke-Logged $client 'platform_ow' 'fill -2 63 -2 2 63 2 minecraft:stone'
$results += Invoke-Logged $client 'platform_end' 'execute in minecraft:the_end run fill -2 63 -2 2 63 2 minecraft:end_stone'
$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_stun]'
$results += Invoke-Logged $client 'kill_old_end' 'execute in minecraft:the_end run kill @e[tag=es_stun]'

# --- Stun probe ---
# Control pig (unstunned) then stunned pig. Stunned pig keeps AI on so we can see immobilization.
$results += Invoke-Logged $client 'summon_ctrl' 'summon minecraft:pig 0 64 0 {Tags:["es_stun","es_stun_ctrl"],PersistenceRequired:1b}'
$results += Invoke-Logged $client 'summon_stun' 'summon minecraft:pig 1 64 0 {Tags:["es_stun","es_stun_pig"],PersistenceRequired:1b}'
$results += Invoke-Logged $client 'baseline_noai' 'data get entity @e[tag=es_stun_pig,limit=1] NoAI'
$results += Invoke-Logged $client 'baseline_motion' 'data get entity @e[tag=es_stun_pig,limit=1] Motion'
$results += Invoke-Logged $client 'baseline_effects' 'data get entity @e[tag=es_stun_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'baseline_attach' 'data get entity @e[tag=es_stun_pig,limit=1] neoforge:attachments'

# Apply StunAttack default duration (3s = 60 ticks) via effect give
$results += Invoke-Logged $client 'effect_give' 'effect give @e[tag=es_stun_pig,limit=1] enderscape:stunned 3'
Start-Sleep -Milliseconds 250
$effects = Invoke-Logged $client 'after_effects' 'data get entity @e[tag=es_stun_pig,limit=1] active_effects'
$results += $effects
$verdict.stun_effect_id = if ($effects.Response -match 'enderscape:stunned') { 'enderscape:stunned' } else { $effects.Response }

# Duration: look for duration: N or amplifier patterns in SNBT
if ($effects.Response -match 'duration:\s*(-?\d+)') {
  $verdict.stun_duration_ticks = [int]$Matches[1]
} elseif ($effects.Response -match 'enderscape:stunned') {
  # effect give with seconds; remaining may appear differently
  $verdict.stun_duration_ticks = 'present_parse_failed'
}

Start-Sleep -Milliseconds 750
$attach = Invoke-Logged $client 'after_attach' 'data get entity @e[tag=es_stun_pig,limit=1] neoforge:attachments'
$results += $attach
$stunTicks = Invoke-Logged $client 'stun_ticks' 'data get entity @e[tag=es_stun_pig,limit=1] "neoforge:attachments"."enderscape:stun_ticks"'
$results += $stunTicks
$verdict.stun_ticks_attachment = $stunTicks.Response

$noai = Invoke-Logged $client 'after_noai' 'data get entity @e[tag=es_stun_pig,limit=1] NoAI'
$results += $noai
$verdict.noai_flag = $noai.Response

# Sample Motion while stunned (AI cancelled + travel zeroed; expect near-zero xz)
$motionAbs = @()
for ($i = 1; $i -le 5; $i++) {
  Start-Sleep -Milliseconds 400
  $m = Invoke-Logged $client "motion_$i" 'data get entity @e[tag=es_stun_pig,limit=1] Motion'
  $results += $m
  $parsed = Parse-Motion $m.Response
  $verdict.motion_samples += $parsed
  if ($null -ne $parsed.X) {
    $motionAbs += [Math]::Max([Math]::Abs($parsed.X), [Math]::Abs($parsed.Z))
  }
}
if ($motionAbs.Count -gt 0) {
  $verdict.motion_max_abs_xz = ($motionAbs | Measure-Object -Maximum).Maximum
  # gravity may give small Y; XZ should stay tiny if AI cancelled
  $verdict.stun_immobilized = ($verdict.motion_max_abs_xz -lt 0.05)
} else {
  $verdict.stun_immobilized = $false
}

# Control pig motion for contrast (may wander)
$ctrl = Invoke-Logged $client 'ctrl_motion' 'data get entity @e[tag=es_stun_ctrl,limit=1] Motion'
$results += $ctrl
$verdict.ctrl_motion = $ctrl.Response

# Pos delta check: record Pos, wait, re-check
$pos1 = Invoke-Logged $client 'stun_pos1' 'data get entity @e[tag=es_stun_pig,limit=1] Pos'
$results += $pos1
Start-Sleep -Seconds 2
$pos2 = Invoke-Logged $client 'stun_pos2' 'data get entity @e[tag=es_stun_pig,limit=1] Pos'
$results += $pos2
$verdict.stun_pos1 = $pos1.Response
$verdict.stun_pos2 = $pos2.Response

# --- End trial spawner ---
# Mixin targets enderscape:end_trial_spawner only (not vanilla trial_spawner)
$results += Invoke-Logged $client 'set_air_end' 'execute in minecraft:the_end run setblock 0 64 0 minecraft:air'
$endSet = Invoke-Logged $client 'set_end_trial' 'execute in minecraft:the_end run setblock 0 64 0 enderscape:end_trial_spawner'
$results += $endSet
$verdict.end_trial_setblock = $endSet.Response

# Give block a tick to finish init
Start-Sleep -Milliseconds 300

$spawnData = Invoke-Logged $client 'end_trial_full' 'execute in minecraft:the_end run data get block 0 64 0'
$results += $spawnData
$verdict.end_trial_spawn_data = $spawnData.Response
$verdict.end_trial_has_endermite = ($spawnData.Response -match 'endermite')
$verdict.end_trial_has_rubblemite = ($spawnData.Response -match 'rubblemite')

$normalCfg = Invoke-Logged $client 'end_trial_normal' 'execute in minecraft:the_end run data get block 0 64 0 normal_config'
$results += $normalCfg
$verdict.end_trial_normal_config = $normalCfg.Response

$spawnPot = Invoke-Logged $client 'end_trial_spawn_potentials' 'execute in minecraft:the_end run data get block 0 64 0 normal_config.spawn_potentials'
$results += $spawnPot
$verdict.end_trial_spawn_potentials = $spawnPot.Response

# Contrast: vanilla trial_spawner in End should NOT get endermite/rubblemite defaults
$results += Invoke-Logged $client 'set_air_van' 'execute in minecraft:the_end run setblock 2 64 0 minecraft:air'
$vanSet = Invoke-Logged $client 'set_van_trial' 'execute in minecraft:the_end run setblock 2 64 0 minecraft:trial_spawner'
$results += $vanSet
Start-Sleep -Milliseconds 300
$vanData = Invoke-Logged $client 'van_trial_full' 'execute in minecraft:the_end run data get block 2 64 0'
$results += $vanData
$verdict.vanilla_trial_contrast = $vanData.Response
$verdict.vanilla_has_endermite = ($vanData.Response -match 'endermite')
$verdict.vanilla_has_rubblemite = ($vanData.Response -match 'rubblemite')

# Cleanup probe entities
$results += Invoke-Logged $client 'cleanup_kill' 'kill @e[tag=es_stun]'

Write-Host ''
Write-Host '=== VERDICT ==='
$verdict.GetEnumerator() | ForEach-Object {
  $v = $_.Value
  if ($v -is [System.Array]) { $v = ($v | ConvertTo-Json -Compress) }
  Write-Host ("{0} = {1}" -f $_.Key, $v)
}

$out = [pscustomobject]@{
  When = (Get-Date).ToString('o')
  Verdict = $verdict
  Results = $results
}
$out | ConvertTo-Json -Depth 8 | Set-Content -Path $OutJson -Encoding UTF8
Write-Host "Wrote $OutJson"

if (-not $NoStop) {
  Write-Host ''
  Write-Host '=== stopping server ==='
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()
Write-Host 'DONE'
