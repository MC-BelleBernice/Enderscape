# RCON verify: rustle NBT/conversion, end_haven_core BE, magnia_radio ticks/is_playing
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [switch]$SkipWait,
  [switch]$KeepAlive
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
          if ($chunk -match 'Failed to start|Game crashed|Exception in server thread|BUILD FAILED|Could not reserve enough space') { return $false }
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
Start-Sleep -Seconds 1
$client = $null
for ($i = 0; $i -lt 60; $i++) {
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

# Stable OW platform
$results += Invoke-Logged $client 'ow_forceload' 'forceload add 0 0'
$results += Invoke-Logged $client 'ow_platform' 'fill -2 63 -2 2 63 2 minecraft:stone'
$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_feat_probe]'

# ---- 1. Rustle ----
$results += Invoke-Logged $client 'rustle_summon' 'summon enderscape:rustle 0 64 0 {Tags:["es_feat_probe","es_rustle"],PersistenceRequired:1b,NoAI:0b}'
$results += Invoke-Logged $client 'rustle_sleeping' 'data get entity @e[tag=es_rustle,limit=1] Sleeping'
$results += Invoke-Logged $client 'rustle_sheared' 'data get entity @e[tag=es_rustle,limit=1] Sheared'
$results += Invoke-Logged $client 'rustle_from_bucket' 'data get entity @e[tag=es_rustle,limit=1] FromBucket'
$results += Invoke-Logged $client 'rustle_inventory' 'data get entity @e[tag=es_rustle,limit=1] Inventory'
$results += Invoke-Logged $client 'rustle_brain' 'data get entity @e[tag=es_rustle,limit=1] Brain'
$results += Invoke-Logged $client 'rustle_full' 'data get entity @e[tag=es_rustle,limit=1]'

# Try conversion: merge murublight_cap into Inventory (triggers readAdditionalSaveData -> restartConversion)
$results += Invoke-Logged $client 'rustle_feed_merge' 'data merge entity @e[tag=es_rustle,limit=1] {Inventory:[{id:"enderscape:murublight_cap",count:1b}]}'
Start-Sleep -Seconds 1
$results += Invoke-Logged $client 'rustle_inv_after' 'data get entity @e[tag=es_rustle,limit=1] Inventory'
$results += Invoke-Logged $client 'rustle_brain_after' 'data get entity @e[tag=es_rustle,limit=1] Brain'
$results += Invoke-Logged $client 'rustle_sleeping_after' 'data get entity @e[tag=es_rustle,limit=1] Sleeping'

# Also drop item nearby (AI food is block-based; conversion is player-feed; capture either spit or leftover)
$results += Invoke-Logged $client 'rustle_summon_item' 'summon minecraft:item 0 64 1 {Tags:["es_feat_probe","es_rustle_item"],Item:{id:"enderscape:murublight_cap",count:1},PickupDelay:0s,Age:0s}'
Start-Sleep -Seconds 3
$results += Invoke-Logged $client 'rustle_after_wait_inv' 'data get entity @e[tag=es_rustle,limit=1] Inventory'
$results += Invoke-Logged $client 'rustle_silk_nearby' 'execute as @e[type=item,nbt={Item:{id:"enderscape:rustle_silk"}},distance=..8] run data get entity @s Item'
$results += Invoke-Logged $client 'rustle_brain_wait' 'data get entity @e[tag=es_rustle,limit=1] Brain'

# ---- 2. End Haven Core in the_end ----
$results += Invoke-Logged $client 'end_forceload' 'execute in minecraft:the_end run forceload add 0 0'
$results += Invoke-Logged $client 'end_platform' 'execute in minecraft:the_end run fill -2 60 -2 2 60 2 minecraft:end_stone'
$results += Invoke-Logged $client 'haven_setblock' 'execute in minecraft:the_end run setblock 0 61 0 enderscape:end_haven_core'
$results += Invoke-Logged $client 'haven_be_nbt' 'execute in minecraft:the_end run data get block 0 61 0'
$results += Invoke-Logged $client 'haven_state_inactive' 'execute in minecraft:the_end if block 0 61 0 enderscape:end_haven_core[state=inactive] run say HAVEN_INACTIVE'
$results += Invoke-Logged $client 'haven_set_active' 'execute in minecraft:the_end run setblock 0 61 0 enderscape:end_haven_core[state=active]'
$results += Invoke-Logged $client 'haven_be_after_fuel' 'execute in minecraft:the_end run data get block 0 61 0'
$results += Invoke-Logged $client 'haven_state_active' 'execute in minecraft:the_end if block 0 61 0 enderscape:end_haven_core[state=active] run say HAVEN_ACTIVE'

# ---- 3. Magnia Radio ----
$results += Invoke-Logged $client 'radio_setblock' 'setblock 1 64 0 enderscape:magnia_radio[enabled=true,is_playing=false,powered=false,facing=north]'
$results += Invoke-Logged $client 'radio_be_t0' 'data get block 1 64 0'
$results += Invoke-Logged $client 'radio_ticks_t0' 'data get block 1 64 0 ticks_until_song'
$results += Invoke-Logged $client 'radio_enabled_check' 'execute if block 1 64 0 enderscape:magnia_radio[enabled=true] run say RADIO_ENABLED'
$results += Invoke-Logged $client 'radio_playing_t0' 'execute if block 1 64 0 enderscape:magnia_radio[is_playing=true] run say RADIO_PLAYING_T0'

Write-Host ''
Write-Host '=== waiting 8s for magnia radio song timer / play ==='
Start-Sleep -Seconds 8

$results += Invoke-Logged $client 'radio_be_t8' 'data get block 1 64 0'
$results += Invoke-Logged $client 'radio_ticks_t8' 'data get block 1 64 0 ticks_until_song'
$results += Invoke-Logged $client 'radio_playing_t8' 'execute if block 1 64 0 enderscape:magnia_radio[is_playing=true] run say RADIO_PLAYING_T8'
$results += Invoke-Logged $client 'radio_playing_false_t8' 'execute if block 1 64 0 enderscape:magnia_radio[is_playing=false] run say RADIO_NOT_PLAYING_T8'
$results += Invoke-Logged $client 'radio_song_tag' 'data get block 1 64 0 MagniaRadioSong'

Write-Host ''
Write-Host '=== waiting extra 4s if song not yet playing ==='
Start-Sleep -Seconds 4
$results += Invoke-Logged $client 'radio_be_t12' 'data get block 1 64 0'
$results += Invoke-Logged $client 'radio_ticks_t12' 'data get block 1 64 0 ticks_until_song'
$results += Invoke-Logged $client 'radio_playing_t12' 'execute if block 1 64 0 enderscape:magnia_radio[is_playing=true] run say RADIO_PLAYING_T12'
$results += Invoke-Logged $client 'radio_playing_false_t12' 'execute if block 1 64 0 enderscape:magnia_radio[is_playing=false] run say RADIO_NOT_PLAYING_T12'

if (-not $KeepAlive) {
  Write-Host ''
  Write-Host '=== stopping server ==='
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}" -f $_.Label, ($_.Response -replace "`r|`n", ' '))
}
$results | ConvertTo-Json -Depth 4 | Set-Content -Path 'smoke_rcon_verify_features_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_rcon_verify_features_results.json'
exit 0
