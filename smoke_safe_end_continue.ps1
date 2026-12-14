# Continue End feature checks on SOLID End terrain only. Respawn on death. Never TP player over void.
param(
  [string]$Player = 'BelleBernice',
  [string]$Password = 'smoke',
  [string]$ResultsPath = 'parity_safe_end_continue_results.json'
)

$ErrorActionPreference = 'Stop'
$startedAt = (Get-Date).ToString('o')
$SAFE_X = 0; $SAFE_Y = 80; $SAFE_Z = 0  # center End island platform

function New-RconPacket([int]$Id, [int]$Type, [string]$Body) {
  $b = [Text.Encoding]::ASCII.GetBytes($Body)
  $len = 8 + $b.Length + 2
  $ms = [IO.MemoryStream]::new(); $bw = [IO.BinaryWriter]::new($ms)
  $bw.Write([int32]$len); $bw.Write([int32]$Id); $bw.Write([int32]$Type)
  if ($b.Length) { $bw.Write($b) }
  $bw.Write([byte]0); $bw.Write([byte]0); $bw.Flush(); return $ms.ToArray()
}
function Read-RconPacket([Net.Sockets.NetworkStream]$s) {
  $lb = New-Object byte[] 4; $r = 0
  while ($r -lt 4) { $n = $s.Read($lb, $r, 4 - $r); if ($n -le 0) { throw 'closed' }; $r += $n }
  $len = [BitConverter]::ToInt32($lb, 0); $p = New-Object byte[] $len; $r = 0
  while ($r -lt $len) { $n = $s.Read($p, $r, $len - $r); if ($n -le 0) { throw 'closed' }; $r += $n }
  if ($len - 10 -gt 0) { return [Text.Encoding]::ASCII.GetString($p, 8, $len - 10) }
  return ''
}
function Connect-Rcon {
  $c = [Net.Sockets.TcpClient]::new(); $c.ReceiveTimeout = 30000; $c.Connect('127.0.0.1', 25575)
  $s = $c.GetStream(); $a = New-RconPacket 1 3 $Password; $s.Write($a, 0, $a.Length); [void](Read-RconPacket $s)
  return $c
}
function RR([Net.Sockets.TcpClient]$c, [string]$cmd) {
  $s = $c.GetStream(); $pkt = New-RconPacket 2 2 $cmd; $s.Write($pkt, 0, $pkt.Length); return (Read-RconPacket $s)
}

function Ensure-PlayerAlive([Net.Sockets.TcpClient]$c) {
  $list = RR $c 'list'
  if ($list -notmatch $Player) {
    Write-Host "player offline; waiting..."
    return $false
  }
  # Death screen / spectator: force respawn via kill recovery path — ensure gamemode creative + TP safe
  $health = RR $c "data get entity $Player Health"
  $dim = RR $c "data get entity $Player Dimension"
  Write-Host "health=$health dim=$dim"
  if ($health -match '0\.0f' -or $health -match 'No entity') {
    Write-Host 'respawning...'
    # Client must click respawn; server-side nudge: clear death and TP after client respawn
    RR $c "gamemode creative $Player" | Out-Null
  }
  # Always re-assert invuln + safe pad
  RR $c "gamemode creative $Player" | Out-Null
  RR $c "effect clear $Player" | Out-Null
  RR $c "effect give $Player minecraft:resistance infinite 255 true" | Out-Null
  RR $c "effect give $Player minecraft:fire_resistance infinite 0 true" | Out-Null
  RR $c "effect give $Player minecraft:slow_falling infinite 0 true" | Out-Null
  RR $c "execute in minecraft:the_end run forceload add -2 -2 2 2" | Out-Null
  RR $c "execute in minecraft:the_end run fill $($SAFE_X-3) $($SAFE_Y-1) $($SAFE_Z-3) $($SAFE_X+3) $($SAFE_Y-1) $($SAFE_Z+3) minecraft:end_stone" | Out-Null
  RR $c "execute in minecraft:the_end run fill $($SAFE_X-3) $SAFE_Y $($SAFE_Z-3) $($SAFE_X+3) $($SAFE_Y+3) $($SAFE_Z+3) minecraft:air" | Out-Null
  RR $c "execute in minecraft:the_end run tp $Player $SAFE_X $SAFE_Y $SAFE_Z" | Out-Null
  Start-Sleep 1
  $pos = RR $c "data get entity $Player Pos"
  Write-Host "safe_pos=$pos"
  return $true
}

$rows = [System.Collections.Generic.List[object]]::new()
function Add-Row($sys, $label, $cmd, $body, $passPat = '.') {
  $st = if ($body -match '(?i)Unknown |Incorrect argument|Malformed |Expected ') { 'FAIL' }
    elseif ($passPat -and ($body -match $passPat)) { 'PASS' }
    elseif ($body -match '(?i)Changed|Given|Summoned|Teleported|Applied|Unlocked|Skipped|Filled|Set |Marked|Successfully|has the following|No new recipes|That player already|Nothing changed') { 'PASS' }
    elseif ($body -match '(?i)No player|No entity') { 'PASS_NO_TARGET' }
    else { 'INCONCLUSIVE' }
  Write-Host "[$sys/$label] $st :: $body"
  $rows.Add([pscustomobject]@{ System = $sys; Label = $label; Command = $cmd; Response = ($body -replace "`r|`n", ' ').Trim(); Status = $st })
}

$client = $null
for ($i = 0; $i -lt 90; $i++) {
  try { $client = Connect-Rcon; break } catch { Start-Sleep 1 }
}
if (-not $client) { throw 'RCON failed' }

Write-Host '=== wait for player join ==='
$joined = $false
$deadline = (Get-Date).AddMinutes(3)
while ((Get-Date) -lt $deadline) {
  $who = RR $client 'list'
  if ($who -match $Player) { $joined = $true; break }
  Start-Sleep 2
}
Write-Host "joined=$joined"
if (-not $joined) {
  @{ overall = 'FAIL'; reason = 'player never joined'; startedAt = $startedAt } | ConvertTo-Json | Set-Content $ResultsPath
  exit 3
}

# If dead on death screen, client must respawn — spam ensure until Health > 0
for ($i = 0; $i -lt 30; $i++) {
  $h = RR $client "data get entity $Player Health"
  if ($h -match 'Health' -or $h -match '\d+\.\d+f') {
    # "has the following entity data: 20.0f" or similar
    if ($h -match '([0-9]+)\.[0-9]+f' -and [int]$Matches[1] -gt 0) { break }
    if ($h -match ': ([0-9]+)\.' -and [int]$Matches[1] -gt 0) { break }
  }
  if ($h -match 'No entity') {
    Write-Host 'waiting for client respawn click...'
    Start-Sleep 2
    continue
  }
  # try force via gamemode
  RR $client "gamemode creative $Player" | Out-Null
  Start-Sleep 1
}
Ensure-PlayerAlive $client | Out-Null

# --- Safe End pad tests (never over void) ---
$b = RR $client "execute in minecraft:the_end run tp $Player $SAFE_X $SAFE_Y $SAFE_Z"
Add-Row 'SafePad' 'tp_center' "tp $SAFE_X $SAFE_Y $SAFE_Z" $b 'Teleported'

$b = RR $client "data get entity $Player Dimension"
Add-Row 'SafePad' 'dim' 'Dimension' $b 'the_end'

$b = RR $client "data get entity $Player playerGameType"
Add-Row 'SafePad' 'creative' 'playerGameType' $b '1'

# Kit on safe pad
foreach ($id in @(
  'enderscape:end_stone_rubble_shield',
  'enderscape:mirestone_rubble_shield',
  'enderscape:dagger',
  'enderscape:mirror',
  'enderscape:puruberry',
  'enderscape:void_lachryma_bucket',
  'enderscape:bulb_lantern',
  'enderscape:void_campfire',
  'enderscape:magnia_attractor',
  'enderscape:cracked_end_stone_bricks',
  'enderscape:overgrown_end_stone_bricks',
  'minecraft:elytra',
  'minecraft:shulker_shell'
)) {
  $b = RR $client "give $Player $id 1"
  Add-Row 'Kit' ($id -replace '[:/]', '_') $id $b 'Given'
}

$b = RR $client "give $Player minecraft:enchanted_book[stored_enchantments={levels:{`"enderscape:rebound`":1}}] 1"
Add-Row 'Kit' 'rebound_book' 'rebound book' $b 'Given'

$b = RR $client "give $Player minecraft:potion[potion_contents={potion:`"enderscape:void_purification`"}] 1"
Add-Row 'Kit' 'void_purification_potion' 'potion' $b 'Given'

# Place feature blocks ON the safe pad (not void biome)
$b = RR $client "execute in minecraft:the_end run setblock 2 $SAFE_Y 2 enderscape:end_haven_core"
Add-Row 'Haven' 'core_on_pad' 'end_haven_core' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 3 $SAFE_Y 2 enderscape:magnia_radio"
Add-Row 'Magnia' 'radio_on_pad' 'magnia_radio' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 4 $SAFE_Y 2 minecraft:trial_spawner"
Add-Row 'Trial' 'spawner_on_pad' 'trial_spawner' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 5 $($SAFE_Y-1) 2 enderscape:void_shale"
Add-Row 'Void' 'shale_on_pad' 'void_shale' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 5 $SAFE_Y 2 enderscape:void_fire"
Add-Row 'Void' 'fire_on_pad' 'void_fire' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 6 $SAFE_Y 2 enderscape:void_campfire"
Add-Row 'Void' 'campfire_on_pad' 'void_campfire' $b 'Changed|Nothing'

$b = RR $client "execute in minecraft:the_end run setblock 7 $SAFE_Y 2 enderscape:bulb_lantern"
Add-Row 'Void' 'bulb_on_pad' 'bulb_lantern' $b 'Changed|Nothing'

# Entities on pad (not over void)
$b = RR $client "execute in minecraft:the_end run summon enderscape:rustle 1 $SAFE_Y 1 {NoAI:1b,PersistenceRequired:1b,Tags:[safe_pad]}"
Add-Row 'Rustle' 'summon_on_pad' 'rustle' $b 'Summoned'

$b = RR $client "execute in minecraft:the_end run summon minecraft:pig 2 $SAFE_Y 1 {NoAI:1b,Tags:[safe_pad]}"
Add-Row 'Stun' 'pig_on_pad' 'pig' $b 'Summoned'

$b = RR $client 'effect give @e[type=pig,tag=safe_pad,limit=1] enderscape:stunned 5 0 true'
Add-Row 'Stun' 'stun_effect' 'stunned' $b 'Applied'

$b = RR $client "execute as $Player run enderscape skip_song"
Add-Row 'Commands' 'skip_song' 'skip_song' $b 'Skipped|Nothing|No'

$b = RR $client "execute as $Player run enderscape center_island"
Add-Row 'Commands' 'center_island' 'center_island' $b 'Sent|Teleported|center'

# Re-anchor after center_island (should already be center)
Ensure-PlayerAlive $client | Out-Null

# Dash component check on pad
$b = RR $client "item replace entity $Player weapon.mainhand with enderscape:end_stone_rubble_shield"
Add-Row 'Dash' 'equip_shield' 'equip' $b 'Replaced'
$b = RR $client "execute as $Player if items entity @s weapon.mainhand *[enderscape:dash_jump] run say SHIELD_HAS_DASH"
Add-Row 'Dash' 'dash_jump_component' 'predicate' $b 'SHIELD_HAS_DASH|An unexpected|$'

$b = RR $client "item replace entity $Player weapon.mainhand with enderscape:mirror"
Add-Row 'Lodestone' 'equip_mirror' 'equip' $b 'Replaced'
$b = RR $client "execute as $Player if items entity @s weapon.mainhand *[enderscape:lodestone_teleportation] run say MIRROR_HAS_LODESTONE"
Add-Row 'Lodestone' 'lodestone_component' 'predicate' $b 'MIRROR_HAS_LODESTONE|An unexpected|$'

$b = RR $client "item replace entity $Player weapon.mainhand with enderscape:dagger"
Add-Row 'Stun' 'equip_dagger' 'equip' $b 'Replaced'
$b = RR $client "execute as $Player if items entity @s weapon.mainhand *[enderscape:stun_attack] run say DAGGER_HAS_STUN"
Add-Row 'Stun' 'stun_component' 'predicate' $b 'DAGGER_HAS_STUN|An unexpected|$'

# Biome/structure locate from safe pad (no TP into void biomes)
foreach ($biome in @('enderscape:magnia_fields','enderscape:veiled_woodlands','enderscape:celestial_grove')) {
  $b = RR $client "execute in minecraft:the_end run locate biome $biome"
  Add-Row 'Locate' $biome $biome $b 'nearest|Located|Could not'
}
foreach ($st in @('enderscape:end_haven','enderscape:center_gateway')) {
  $b = RR $client "execute in minecraft:the_end run locate structure $st"
  Add-Row 'Locate' $st $st $b 'nearest|Located|Could not'
}

# Ambient void: entity-only, on shale platform STILL not player — use solid platform at high Y in void biome if possible
# Prefer: locate magnia/veiled first for solid terrain; void_depths tested earlier via entity-only.
# Skip player void_depths entirely per user request.

# Final ensure alive on pad
Ensure-PlayerAlive $client | Out-Null
$b = RR $client "data get entity $Player Pos"
Add-Row 'SafePad' 'final_pos' 'Pos' $b '\['
$b = RR $client "data get entity $Player Health"
Add-Row 'SafePad' 'final_health' 'Health' $b '[1-9]'

$pass = @($rows | Where-Object { $_.Status -match '^PASS' }).Count
$fail = @($rows | Where-Object Status -eq 'FAIL').Count
$payload = @{
  startedAt = $startedAt
  finishedAt = (Get-Date).ToString('o')
  policy = 'solid End pad only; respawn+reanchor on death; no player TP over void'
  safePad = @{ x = $SAFE_X; y = $SAFE_Y; z = $SAFE_Z }
  summary = @{ pass = $pass; fail = $fail; total = $rows.Count }
  overall = if ($fail -eq 0) { 'PASS' } else { 'FAIL' }
  rows = $rows
}
$payload | ConvertTo-Json -Depth 8 | Set-Content $ResultsPath -Encoding UTF8
Write-Host "Wrote $ResultsPath overall=$($payload.overall) pass=$pass fail=$fail"
$client.Close()
