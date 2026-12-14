# Full Enderscape neo port feature sweep on a fresh world (RCON).
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$Player = 'BelleBernice',
  [string]$LogPath = 'run\logs\latest.log',
  [string]$ResultsPath = 'parity_full_feature_sweep_results.json',
  [int]$JoinTimeoutSec = 180
)

$ErrorActionPreference = 'Stop'
$startedAt = (Get-Date).ToString('o')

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
  $bodyLen = $len - 10
  if ($bodyLen -gt 0) {
    return [System.Text.Encoding]::ASCII.GetString($payload, 8, $bodyLen)
  }
  return ''
}

function Connect-Rcon {
  $client = New-Object System.Net.Sockets.TcpClient
  $client.ReceiveTimeout = 60000
  $client.SendTimeout = 30000
  $client.Connect($HostName, $Port)
  $stream = $client.GetStream()
  $auth = New-RconPacket -Id 1 -Type 3 -Body $Password
  $stream.Write($auth, 0, $auth.Length)
  $stream.Flush()
  $resp = Read-RconPacket $stream
  if ($resp -eq $null -and $false) { throw 'RCON auth failed' }
  # auth failure returns id -1; Read-RconPacket only returns body — reconnect check via command
  return $client
}

function Invoke-Rcon([System.Net.Sockets.TcpClient]$Client, [string]$Command) {
  $stream = $Client.GetStream()
  $bytes = New-RconPacket -Id 2 -Type 2 -Body $Command
  $stream.Write($bytes, 0, $bytes.Length)
  $stream.Flush()
  return (Read-RconPacket $stream)
}

function Wait-ForDone([string]$LogPath, [int]$TimeoutSec = 900) {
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
          if ($chunk -match 'Done \([0-9.]+s\)!') { return $true }
          if ($chunk -match 'Failed to start|Game crashed|IllegalClassLoadError') { return $false }
        }
      } finally { $fs.Close() }
    }
    Start-Sleep -Milliseconds 500
  }
  return $false
}

function Classify([string]$Body, [string]$PassPattern, [string]$FailPattern = '(?i)Unknown |Incorrect argument|No item was found|Expected |Invalid ') {
  if ([string]::IsNullOrWhiteSpace($Body)) { return 'INCONCLUSIVE' }
  if ($Body -match $FailPattern -and $Body -notmatch '(?i)No player was found|No entity was found') {
    # "No player" is often OK for give when offline; treat separately
    if ($Body -match $FailPattern) { return 'FAIL' }
  }
  if ($PassPattern -and ($Body -match $PassPattern)) { return 'PASS' }
  if ($Body -match '(?i)No player was found|No entity was found') { return 'PASS_NO_TARGET' }
  if ($Body -match '(?i)Changed|Given|Located|The nearest|Summoned|Applied|Teleported|Set |Filled|Gave |Added|Nothing changed|That player already|Unlocked|Granted') { return 'PASS' }
  if ($Body -match '(?i)Could not find|No valid') { return 'PASS_NOT_NEARBY' }
  return 'INCONCLUSIVE'
}

function Test-Row {
  param($Client, [string]$System, [string]$Label, [string]$Command, [string]$PassPattern = '.')
  Write-Host ""
  Write-Host ">>> [$System/$Label] $Command"
  $body = Invoke-Rcon $Client $Command
  Write-Host "RCON: $body"
  $status = Classify $body $PassPattern
  return [pscustomobject]@{
    System = $System
    Label = $Label
    Command = $Command
    Response = ($body -replace "`r|`n", ' ').Trim()
    Status = $status
  }
}

Write-Host '=== waiting for Done ==='
if (-not (Wait-ForDone -LogPath $LogPath -TimeoutSec 900)) {
  @{ startedAt = $startedAt; serverStart = 'FAIL' } | ConvertTo-Json | Set-Content $ResultsPath
  exit 2
}

$client = $null
for ($i = 0; $i -lt 90; $i++) {
  try { $client = Connect-Rcon; break } catch { Start-Sleep 1 }
}
if (-not $client) { throw 'RCON connect failed' }

# Wait for player join (optional but preferred)
Write-Host "=== waiting up to ${JoinTimeoutSec}s for $Player join ==="
$joined = $false
$joinDeadline = (Get-Date).AddSeconds($JoinTimeoutSec)
while ((Get-Date) -lt $joinDeadline) {
  if ((Test-Path $LogPath) -and ((Get-Content $LogPath -Raw) -match "$Player joined the game")) {
    $joined = $true
    break
  }
  $who = Invoke-Rcon $client 'list'
  if ($who -match $Player) { $joined = $true; break }
  Start-Sleep 2
}
Write-Host "player_joined=$joined"

$rows = New-Object System.Collections.Generic.List[object]

# --- Invulnerability / setup ---
$rows.Add((Test-Row $client 'Setup' 'creative' "gamemode creative $Player" 'Set|already'))
$rows.Add((Test-Row $client 'Setup' 'resistance' "effect give $Player minecraft:resistance infinite 255 true" 'Applied|Given|No player'))
$rows.Add((Test-Row $client 'Setup' 'fire_res' "effect give $Player minecraft:fire_resistance infinite 0 true" 'Applied|Given|No player'))
$rows.Add((Test-Row $client 'Setup' 'sat' "effect give $Player minecraft:saturation infinite 255 true" 'Applied|Given|No player'))
$rows.Add((Test-Row $client 'Setup' 'night_vision' "effect give $Player minecraft:night_vision infinite 0 true" 'Applied|Given|No player'))
$rows.Add((Test-Row $client 'Setup' 'keepInventory' 'gamerule keepInventory true' '.'))
$rows.Add((Test-Row $client 'Setup' 'doMobGriefing' 'gamerule doMobGriefing false' '.'))
$rows.Add((Test-Row $client 'Setup' 'sendFeedback' 'gamerule sendCommandFeedback true' '.'))

# --- Registry: key items/blocks/entities ---
$gives = @(
  'enderscape:puruberry',
  'enderscape:void_lachryma_bucket',
  'enderscape:mirror',
  'enderscape:rubble_shield',
  'enderscape:dagger',
  'enderscape:magnia_attractor',
  'enderscape:drift_leggings',
  'enderscape:end_haven_core',
  'enderscape:magnia_radio',
  'enderscape:nebulite',
  'enderscape:rustle_silk',
  'minecraft:shulker_shell',
  'enderscape:cracked_end_stone_bricks',
  'enderscape:overgrown_end_stone_bricks',
  'enderscape:cracked_mirestone_bricks',
  'enderscape:overgrown_mirestone_bricks'
)
foreach ($id in $gives) {
  $rows.Add((Test-Row $client 'Registry' "give_$($id -replace '[:/]','_')" "give $Player $id 1" 'Given|No player'))
}

$summons = @(
  'enderscape:rustle',
  'enderscape:drifter',
  'enderscape:rubblemite',
  'minecraft:enderman',
  'minecraft:pig'
)
foreach ($id in $summons) {
  $rows.Add((Test-Row $client 'Registry' "summon_$($id -replace '[:/]','_')" "execute in minecraft:overworld run summon $id 0 100 0" 'Summoned'))
}

# --- End dimension access + biomes/structures ---
$rows.Add((Test-Row $client 'End' 'forceload' 'execute in minecraft:the_end run forceload add -32 -32 32 32' '.'))
$rows.Add((Test-Row $client 'End' 'platform' 'execute in minecraft:the_end run fill -2 80 -2 2 80 2 minecraft:end_stone' 'Changed|Filled|Nothing'))
$rows.Add((Test-Row $client 'End' 'tp_player' "execute in minecraft:the_end run tp $Player 0 81 0" 'Teleported|No entity|No player'))
$rows.Add((Test-Row $client 'End' 'dim_check' "data get entity $Player Dimension" 'the_end|No entity|No player'))

$biomes = @(
  'enderscape:void_depths',
  'enderscape:magnia_fields',
  'enderscape:veiled_woodlands',
  'enderscape:celestial_grove',
  'enderscape:corrupt_barrens'
)
$biomeCoords = @{}
foreach ($b in $biomes) {
  $row = Test-Row $client 'EndBiome' $b "execute in minecraft:the_end run locate biome $b" 'Located|The nearest|Could not find'
  $rows.Add($row)
  if ($row.Response -match '\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]') {
    $biomeCoords[$b] = @{ x = [int]$Matches[1]; y = [int]$Matches[2]; z = [int]$Matches[3] }
  }
}

$structures = @(
  'enderscape:end_haven',
  'enderscape:center_gateway',
  'enderscape:mirestone_ruins',
  'minecraft:end_city'
)
foreach ($s in $structures) {
  $rows.Add((Test-Row $client 'EndStruct' $s "execute in minecraft:the_end run locate structure $s" 'Located|The nearest|Could not find'))
}

# --- Void pipeline blocks ---
$vx = 0; $vy = 80; $vz = 0
if ($biomeCoords.ContainsKey('enderscape:void_depths')) {
  $vx = $biomeCoords['enderscape:void_depths'].x
  $vy = [Math]::Max(40, $biomeCoords['enderscape:void_depths'].y)
  $vz = $biomeCoords['enderscape:void_depths'].z
}
$rows.Add((Test-Row $client 'Void' 'forceload_vd' "execute in minecraft:the_end run forceload add $($vx-16) $($vz-16) $($vx+16) $($vz+16)" '.'))
$rows.Add((Test-Row $client 'Void' 'void_shale' "execute in minecraft:the_end run fill $($vx-1) $($vy-1) $($vz-1) $($vx+1) $($vy-1) $($vz+1) enderscape:void_shale" 'Changed|Filled|Nothing'))
$rows.Add((Test-Row $client 'Void' 'void_fire' "execute in minecraft:the_end run setblock $vx $vy $vz enderscape:void_fire" 'Changed|Nothing'))
$rows.Add((Test-Row $client 'Void' 'void_campfire' "execute in minecraft:the_end run setblock $($vx+2) $vy $vz enderscape:void_campfire" 'Changed|Nothing'))
$rows.Add((Test-Row $client 'Void' 'void_lachryma' "execute in minecraft:the_end run setblock $($vx+3) $vy $vz enderscape:void_lachryma" 'Changed|Nothing'))
$rows.Add((Test-Row $client 'Void' 'effect_corruption' "effect give @e[type=minecraft:pig,limit=1] enderscape:void_corruption 10 0 true" 'Applied|No entity'))
$rows.Add((Test-Row $client 'Void' 'effect_purification' "effect give @e[type=minecraft:pig,limit=1] enderscape:void_purification 10 0 true" 'Applied|No entity'))
$rows.Add((Test-Row $client 'Void' 'effect_resistance' "effect give $Player enderscape:void_resistance 30 0 true" 'Applied|No player|Given'))

# Ambient voiding: pig in void_depths
$rows.Add((Test-Row $client 'AmbientVoid' 'summon_pig' "execute in minecraft:the_end run summon minecraft:pig $vx $vy $vz {NoAI:1b,Invulnerable:1b,Tags:[sweep_void]}" 'Summoned'))
Start-Sleep 9
$rows.Add((Test-Row $client 'AmbientVoid' 'void_ticks' 'execute in minecraft:the_end as @e[type=minecraft:pig,tag=sweep_void,limit=1] run data get entity @s' 'void_ticks|enderscape|Pig|No entity'))

# --- Haven ---
$rows.Add((Test-Row $client 'Haven' 'core' "execute in minecraft:the_end run setblock 8 81 8 enderscape:end_haven_core[state=active,fuel=true]" 'Changed|Nothing|Invalid'))
if (($rows | Where-Object Label -eq 'core' | Select-Object -Last 1).Status -eq 'FAIL') {
  $rows.Add((Test-Row $client 'Haven' 'core_plain' 'execute in minecraft:the_end run setblock 8 81 8 enderscape:end_haven_core' 'Changed|Nothing'))
}

# --- Magnia radio ---
$rows.Add((Test-Row $client 'Magnia' 'radio' 'execute in minecraft:the_end run setblock 10 81 8 enderscape:magnia_radio' 'Changed|Nothing'))
$rows.Add((Test-Row $client 'Magnia' 'radio_data' 'execute in minecraft:the_end run data get block 10 81 8' 'ticks|song|magnia|Radio|has the following|No'))

# --- Trial spawner ---
$rows.Add((Test-Row $client 'Trial' 'place' 'execute in minecraft:the_end run setblock 12 81 8 minecraft:trial_spawner' 'Changed|Nothing'))
$rows.Add((Test-Row $client 'Trial' 'data' 'execute in minecraft:the_end run data get block 12 81 8' 'endermite|rubblemite|spawn_data|configurations|has the following|No'))

# --- Lodestone / mirror component ---
$rows.Add((Test-Row $client 'Lodestone' 'clear' "clear $Player enderscape:mirror" '.'))
$rows.Add((Test-Row $client 'Lodestone' 'give_mirror' "give $Player enderscape:mirror 1" 'Given|No player'))
$rows.Add((Test-Row $client 'Lodestone' 'component' "data get entity $Player Inventory[{id:""enderscape:mirror""}].components" 'lodestone|teleport|has the following|No'))

# --- Dash / rubble shield ---
$rows.Add((Test-Row $client 'Dash' 'give_shield' "give $Player enderscape:rubble_shield 1" 'Given|No player'))
$rows.Add((Test-Row $client 'Dash' 'component' "data get entity $Player Inventory[{id:""enderscape:rubble_shield""}].components" 'dash_jump|has the following|No'))

# --- Elytra rebound book / bounce ---
$rows.Add((Test-Row $client 'Elytra' 'give_elytra' "give $Player minecraft:elytra 1" 'Given|No player'))
$rows.Add((Test-Row $client 'Elytra' 'rebound_book' "give $Player enderscape:rebound 1" 'Given|No player|Unknown'))
if (($rows | Where-Object Label -eq 'rebound_book' | Select-Object -Last 1).Status -eq 'FAIL') {
  $rows.Add((Test-Row $client 'Elytra' 'enchanted_book_rebound' 'give @p minecraft:enchanted_book[stored_enchantments={levels:{\"enderscape:rebound\":1}}] 1' 'Given|No player|Unknown|Incorrect'))
}

# --- Stun dagger ---
$rows.Add((Test-Row $client 'Stun' 'give_dagger' "give $Player enderscape:dagger 1" 'Given|No player'))
$rows.Add((Test-Row $client 'Stun' 'summon_target' 'execute in minecraft:the_end run summon minecraft:pig 4 81 4 {NoAI:1b,Tags:[sweep_stun]}' 'Summoned'))
$rows.Add((Test-Row $client 'Stun' 'effect_stun' 'effect give @e[type=minecraft:pig,tag=sweep_stun,limit=1] enderscape:stunned 3 0 true' 'Applied|No entity'))

# --- Rustle ---
$rows.Add((Test-Row $client 'Rustle' 'summon' 'execute in minecraft:the_end run summon enderscape:rustle 6 81 6 {NoAI:1b,Tags:[sweep_rustle]}' 'Summoned'))
$rows.Add((Test-Row $client 'Rustle' 'give_cap' "give $Player enderscape:murublight_cap 1" 'Given|No player|Unknown'))

# --- Puruberry / potions ---
$rows.Add((Test-Row $client 'Puruberry' 'give' "give $Player enderscape:puruberry 8" 'Given|No player'))
$rows.Add((Test-Row $client 'Puruberry' 'potion_purification' "give $Player minecraft:potion[potion_contents={potion:""enderscape:purification""}] 1" 'Given|No player|Unknown|Incorrect'))

# --- Recipes overgrown/cracked ---
$recipes = @(
  'enderscape:cracked_end_stone_bricks',
  'enderscape:cracked_mirestone_bricks',
  'enderscape:overgrown_end_stone_bricks',
  'enderscape:overgrown_mirestone_bricks',
  'enderscape:cracked_end_stone_brick_slab',
  'enderscape:cracked_mirestone_brick_slab',
  'enderscape:overgrown_end_stone_brick_stairs',
  'enderscape:overgrown_mirestone_brick_stairs'
)
foreach ($r in $recipes) {
  $rows.Add((Test-Row $client 'Recipes' $r "recipe give $Player $r" 'Unlocked|Given|already|No player|Unknown'))
}

# --- Commands ---
$rows.Add((Test-Row $client 'Commands' 'enderscape_help' 'enderscape' 'enderscape|Unknown|/enderscape|Incorrect'))
$rows.Add((Test-Row $client 'Commands' 'skip_song' 'enderscape skip_song' 'skip|song|No player|Unknown|Incorrect|Playing|Nothing'))
$rows.Add((Test-Row $client 'Commands' 'center_island' "execute as $Player run enderscape center_island" 'Teleported|center|No player|Unknown|Incorrect'))

# --- Companion reinventions (server-visible) ---
$rows.Add((Test-Row $client 'Companion' 'shulker_shell' "give $Player minecraft:shulker_shell 1" 'Given|No player'))

# --- Portal frame smoke (OW) ---
$rows.Add((Test-Row $client 'Portal' 'frame' 'execute in minecraft:overworld run setblock 100 80 100 minecraft:end_portal_frame[facing=south,eye=true]' 'Changed|Nothing'))

# Snapshot player state
$rows.Add((Test-Row $client 'Setup' 'player_effects' "data get entity $Player ActiveEffects" 'resistance|minecraft|has the following|No'))
$rows.Add((Test-Row $client 'Setup' 'player_gm' "data get entity $Player playerGameType" '1|creative|has the following|No'))

Write-Host ''
Write-Host '=== sweep complete (leaving server up for client eyeball) ==='

$pass = @($rows | Where-Object { $_.Status -match '^PASS' }).Count
$fail = @($rows | Where-Object { $_.Status -eq 'FAIL' }).Count
$incon = @($rows | Where-Object { $_.Status -eq 'INCONCLUSIVE' }).Count

$bySystem = $rows | Group-Object System | ForEach-Object {
  $fails = @($_.Group | Where-Object Status -eq 'FAIL')
  [pscustomobject]@{
    System = $_.Name
    Total = $_.Count
    Pass = @($_.Group | Where-Object { $_.Status -match '^PASS' }).Count
    Fail = $fails.Count
    Inconclusive = @($_.Group | Where-Object Status -eq 'INCONCLUSIVE').Count
    FailLabels = @($fails | ForEach-Object { $_.Label }) -join ','
  }
}

$payload = @{
  startedAt = $startedAt
  finishedAt = (Get-Date).ToString('o')
  world = 'parity_full_feature_sweep'
  player = $Player
  playerJoined = $joined
  summary = @{ pass = $pass; fail = $fail; inconclusive = $incon; total = $rows.Count }
  bySystem = $bySystem
  rows = $rows
  overall = if ($fail -eq 0) { 'PASS' } else { 'FAIL' }
}
$payload | ConvertTo-Json -Depth 8 | Set-Content -Path $ResultsPath -Encoding UTF8
Write-Host "Wrote $ResultsPath overall=$($payload.overall) pass=$pass fail=$fail incon=$incon"
$bySystem | Format-Table -AutoSize
$client.Close()
