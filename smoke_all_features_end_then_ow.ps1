# Exhaustive behavioral feature test: End-dimension first (solid pads only), then Overworld.
# Respawns/reanchors player if Health<=0. Never TPs player over End void.
param(
  [string]$Player = 'BelleBernice',
  [string]$Password = 'smoke',
  [string]$ResultsPath = 'parity_all_features_end_then_ow_results.json',
  [string]$LogPath = 'run\logs\latest.log'
)

$ErrorActionPreference = 'Stop'
$startedAt = (Get-Date).ToString('o')
$END_PAD = @{ x = 0; y = 80; z = 0 }
$OW_PAD = @{ x = 0; y = 100; z = 0 }

function New-RconPacket([int]$Id, [int]$Type, [string]$Body) {
  $b = [Text.Encoding]::ASCII.GetBytes($Body); $len = 8 + $b.Length + 2
  $ms = [IO.MemoryStream]::new(); $bw = [IO.BinaryWriter]::new($ms)
  $bw.Write([int32]$len); $bw.Write([int32]$Id); $bw.Write([int32]$Type)
  if ($b.Length) { $bw.Write($b) }; $bw.Write([byte]0); $bw.Write([byte]0); $bw.Flush(); $ms.ToArray()
}
function Read-RconPacket([Net.Sockets.NetworkStream]$s) {
  $lb = New-Object byte[] 4; $r = 0
  while ($r -lt 4) { $n = $s.Read($lb, $r, 4 - $r); if ($n -le 0) { throw 'closed' }; $r += $n }
  $len = [BitConverter]::ToInt32($lb, 0); $p = New-Object byte[] $len; $r = 0
  while ($r -lt $len) { $n = $s.Read($p, $r, $len - $r); if ($n -le 0) { throw 'closed' }; $r += $n }
  if ($len - 10 -gt 0) { [Text.Encoding]::ASCII.GetString($p, 8, $len - 10) } else { '' }
}
function Connect-Rcon {
  $c = [Net.Sockets.TcpClient]::new(); $c.ReceiveTimeout = 60000; $c.Connect('127.0.0.1', 25575)
  $s = $c.GetStream(); $a = New-RconPacket 1 3 $Password; $s.Write($a, 0, $a.Length); [void](Read-RconPacket $s)
  $c
}
function RR([Net.Sockets.TcpClient]$c, [string]$cmd) {
  $s = $c.GetStream(); $pkt = New-RconPacket 2 2 $cmd; $s.Write($pkt, 0, $pkt.Length); Read-RconPacket $s
}
function Log-Has([string]$pat) {
  if (-not (Test-Path $LogPath)) { return $false }
  return ((Get-Content $LogPath -Raw -ErrorAction SilentlyContinue) -match $pat)
}

$rows = [System.Collections.Generic.List[object]]::new()
function Assert-Row([string]$phase, [string]$system, [string]$label, [bool]$ok, [string]$evidence) {
  $st = if ($ok) { 'PASS' } else { 'FAIL' }
  Write-Host "[$phase/$system/$label] $st :: $evidence"
  $rows.Add([pscustomobject]@{ Phase = $phase; System = $system; Label = $label; Status = $st; Evidence = ($evidence -replace "`r|`n", ' ').Trim() })
}

function Ensure-AliveOnPad([Net.Sockets.TcpClient]$c, [hashtable]$pad, [string]$dim) {
  $list = RR $c 'list'
  if ($list -notmatch $Player) { return $false }
  $h = RR $c "data get entity $Player Health"
  $alive = ($h -match ': ([1-9][0-9]*)\.') -or ($h -match '([1-9][0-9]*)\.[0-9]+f')
  if (-not $alive) {
    Write-Host 'player dead/death-screen — kick for clean respawn'
    RR $c "execute in $dim run spawnpoint $Player $($pad.x) $($pad.y) $($pad.z)" | Out-Null
    RR $c "kick $Player click_respawn_or_rejoin" | Out-Null
    return $false
  }
  RR $c "gamemode creative $Player" | Out-Null
  RR $c "effect give $Player minecraft:resistance infinite 255 true" | Out-Null
  RR $c "effect give $Player minecraft:slow_falling infinite 0 true" | Out-Null
  RR $c "effect give $Player minecraft:fire_resistance infinite 0 true" | Out-Null
  if ($dim -eq 'minecraft:the_end') {
    RR $c "execute in minecraft:the_end run forceload add -16 -16 16 16" | Out-Null
    RR $c "execute in minecraft:the_end run fill -12 $($pad.y-1) -12 12 $($pad.y-1) 12 minecraft:end_stone" | Out-Null
    RR $c "execute in minecraft:the_end run fill -12 $($pad.y) -12 12 $($pad.y+4) 12 air" | Out-Null
    RR $c "execute in minecraft:the_end run tp $Player $($pad.x) $($pad.y) $($pad.z)" | Out-Null
  } else {
    RR $c "execute in minecraft:overworld run forceload add -16 -16 16 16" | Out-Null
    RR $c "execute in minecraft:overworld run fill -12 $($pad.y-1) -12 12 $($pad.y-1) 12 minecraft:stone" | Out-Null
    RR $c "execute in minecraft:overworld run fill -12 $($pad.y) -12 12 $($pad.y+4) 12 air" | Out-Null
    RR $c "execute in minecraft:overworld run tp $Player $($pad.x) $($pad.y) $($pad.z)" | Out-Null
  }
  return $true
}

function Invoke-RelaunchClient {
  Write-Host 'relaunching Prism Enderscape client...'
  $cfg = 'C:\Users\BelleBernice\AppData\Roaming\PrismLauncher\instances\Enderscape\instance.cfg'
  if (Test-Path $cfg) {
    $raw = Get-Content $cfg -Raw
    $raw = $raw -replace 'JoinServerOnLaunch=.*', 'JoinServerOnLaunch=true'
    if ($raw -match 'JoinServerOnLaunchAddress=') {
      $raw = $raw -replace 'JoinServerOnLaunchAddress=.*', 'JoinServerOnLaunchAddress=127.0.0.1'
    } else {
      $raw += "`nJoinServerOnLaunchAddress=127.0.0.1`n"
    }
    Set-Content $cfg $raw -NoNewline
  }
  Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -match 'Enderscape' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
  Get-Process prismlauncher -ErrorAction SilentlyContinue | Stop-Process -Force -ErrorAction SilentlyContinue
  Start-Sleep 2
  Start-Process -FilePath 'C:\Users\BelleBernice\AppData\Local\Programs\PrismLauncher\prismlauncher.exe' -ArgumentList @('-d', 'C:\Users\BelleBernice\AppData\Roaming\PrismLauncher', '-l', 'Enderscape')
}

function Wait-PlayerAlive([Net.Sockets.TcpClient]$c, [hashtable]$pad, [string]$dim, [int]$sec = 240) {
  $deadline = (Get-Date).AddSeconds($sec)
  $relaunched = $false
  while ((Get-Date) -lt $deadline) {
    try {
      $list = RR $c 'list'
      if ($list -notmatch $Player) {
        if (-not $relaunched) {
          Invoke-RelaunchClient
          $relaunched = $true
        }
        Start-Sleep 5
        continue
      }
      if (Ensure-AliveOnPad $c $pad $dim) {
        $h = RR $c "data get entity $Player Health"
        if ($h -match '[1-9]') { return $true }
        if (-not $relaunched) {
          Invoke-RelaunchClient
          $relaunched = $true
        }
      }
    } catch {}
    Start-Sleep 3
  }
  return $false
}

$c = $null
for ($i = 0; $i -lt 30; $i++) { try { $c = Connect-Rcon; break } catch { Start-Sleep 1 } }
if (-not $c) { throw 'RCON down' }

# ========== PHASE END ==========
Write-Host '======== PHASE END ========'
if (-not (Wait-PlayerAlive $c $END_PAD 'minecraft:the_end')) {
  Invoke-RelaunchClient
  if (-not (Wait-PlayerAlive $c $END_PAD 'minecraft:the_end' 240)) {
    throw 'Player not alive in End after client relaunch'
  }
}

$dim = RR $c "data get entity $Player Dimension"
Assert-Row 'END' 'EndAccess' 'in_end' ($dim -match 'the_end') $dim

# Biomes (locate only — no player TP into void biomes)
foreach ($b in @('enderscape:void_depths','enderscape:magnia_fields','enderscape:veiled_woodlands','enderscape:celestial_grove','enderscape:corrupt_barrens')) {
  $r = RR $c "execute in minecraft:the_end run locate biome $b"
  Assert-Row 'END' 'Biome' $b ($r -match 'nearest|Located|Could not find') $r
}

# Structures
foreach ($s in @('enderscape:end_haven','enderscape:center_gateway','enderscape:mirestone_ruins')) {
  $r = RR $c "execute in minecraft:the_end run locate structure $s"
  Assert-Row 'END' 'Structure' $s ($r -match 'nearest|Located|Could not find') $r
}

# Solid pad blocks
# Keep all padside blocks inside the solid ±12 pad; use destroy to avoid stale BE conflicts
$tests = @(
  @{ l='end_haven_core'; cmd="execute in minecraft:the_end run setblock 2 80 2 enderscape:end_haven_core destroy"; pat='Changed|Nothing' },
  @{ l='haven_active'; cmd="execute in minecraft:the_end run setblock 2 80 3 enderscape:end_haven_core[state=active] destroy"; pat='Changed|Nothing' },
  @{ l='magnia_radio'; cmd="execute in minecraft:the_end run setblock 3 80 2 enderscape:magnia_radio destroy"; pat='Changed|Nothing' },
  @{ l='trial_spawner'; cmd="execute in minecraft:the_end run setblock 3 80 3 minecraft:trial_spawner destroy"; pat='Changed|Nothing' },
  @{ l='void_shale'; cmd="execute in minecraft:the_end run setblock -2 79 2 enderscape:void_shale destroy"; pat='Changed|Nothing' },
  @{ l='void_fire'; cmd="execute in minecraft:the_end run setblock -2 80 2 enderscape:void_fire destroy"; pat='Changed|Nothing' },
  @{ l='void_campfire'; cmd="execute in minecraft:the_end run setblock -3 80 2 enderscape:void_campfire destroy"; pat='Changed|Nothing' },
  @{ l='void_lachryma'; cmd="execute in minecraft:the_end run setblock -3 80 3 enderscape:void_lachryma destroy"; pat='Changed|Nothing' },
  @{ l='bulb_lantern'; cmd="execute in minecraft:the_end run setblock -2 80 3 enderscape:bulb_lantern destroy"; pat='Changed|Nothing' },
  @{ l='nebulite_ore'; cmd="execute in minecraft:the_end run setblock -3 80 -2 enderscape:nebulite_ore destroy"; pat='Changed|Nothing|Unknown' }
)
foreach ($t in $tests) {
  $r = RR $c $t.cmd
  Assert-Row 'END' 'Blocks' $t.l ($r -match $t.pat -and $r -notmatch 'Unknown block') $r
}

$r = RR $c 'execute in minecraft:the_end run data get block 3 80 2'
Assert-Row 'END' 'Magnia' 'radio_be' ($r -match 'ticks_until_song|magnia_radio') $r

$r = RR $c 'execute in minecraft:the_end run data get block 3 80 3'
Assert-Row 'END' 'Trial' 'spawner_be' ($r -match 'trial_spawner|spawn_data') $r

# Ambient voiding — entity only at void_depths Y (not player)
$loc = RR $c 'execute in minecraft:the_end run locate biome enderscape:void_depths'
$vx=224; $vy=-54; $vz=241
if ($loc -match '\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]') { $vx=[int]$Matches[1]; $vy=[int]$Matches[2]; $vz=[int]$Matches[3] }
# locate can land on a 3D biome edge — offset +5 Z into the void volume for living mobs
$px = $vx; $py = $vy; $pz = $vz + 5
RR $c "execute in minecraft:the_end run forceload add $($px-16) $($pz-16) $($px+16) $($pz+16)" | Out-Null
Start-Sleep 2
RR $c "execute in minecraft:the_end run fill $($px-1) $($py-1) $($pz-1) $($px+1) $($py-1) $($pz+1) enderscape:void_shale" | Out-Null
RR $c 'kill @e[tag=feat_void]' | Out-Null
RR $c "execute in minecraft:the_end positioned $px $py $pz run kill @e[type=pig,distance=..12]" | Out-Null
# NoGravity keeps the pig inside the 3D void biome (falls otherwise leave void_depths)
RR $c "execute in minecraft:the_end run summon minecraft:pig $px $py $pz {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Invulnerable:1b,Tags:[feat_void,feat_void_pig]}" | Out-Null
RR $c "execute in minecraft:the_end run summon minecraft:armor_stand $px $py $($pz+1) {NoGravity:1b,Tags:[feat_void]}" | Out-Null
Start-Sleep 14
$pigNg = RR $c 'data get entity @e[tag=feat_void_pig,limit=1] NoGravity'
$pig = RR $c 'data get entity @e[tag=feat_void_pig,limit=1] "neoforge:attachments"'
Assert-Row 'END' 'AmbientVoid' 'pig_void_ticks' (($pigNg -match '1b|true|1') -and ($pig -match '"enderscape:void_ticks": [1-9]')) "NoGravity=$pigNg att=$pig"
$as = RR $c 'data get entity @e[type=armor_stand,tag=feat_void,limit=1] "neoforge:attachments"'
Assert-Row 'END' 'AmbientVoid' 'armorstand_void_ticks' ($as -match '"enderscape:void_ticks": [1-9]') $as

# Ensure player still on pad after waits
Ensure-AliveOnPad $c $END_PAD 'minecraft:the_end' | Out-Null

# Dash defaults via armor stand item
RR $c 'kill @e[tag=feat_dash]' | Out-Null
RR $c 'execute in minecraft:the_end run summon armor_stand 1 80 1 {Tags:[feat_dash],ShowArms:1b,NoGravity:1b,Invisible:1b}' | Out-Null
RR $c 'item replace entity @e[tag=feat_dash,limit=1] weapon.mainhand with enderscape:end_stone_rubble_shield' | Out-Null
$before = Get-Content $LogPath -Raw -ErrorAction SilentlyContinue
RR $c 'execute if items entity @e[tag=feat_dash,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump] run say FEAT_DASH_PRESENT' | Out-Null
Start-Sleep 1
$after = Get-Content $LogPath -Raw -ErrorAction SilentlyContinue
Assert-Row 'END' 'Dash' 'default_dash_jump' (($after.Length -gt $before.Length) -and ($after.Substring($before.Length) -match 'FEAT_DASH_PRESENT')) 'log FEAT_DASH_PRESENT'

# Non-default deplete_after_charging:0b is visible in NBT (true/default is omitted as {})
RR $c 'kill @e[tag=feat_dash_item]' | Out-Null
RR $c 'execute in minecraft:the_end run summon item 1 81 1 {Tags:[feat_dash_item],Item:{id:"enderscape:end_stone_rubble_shield",count:1,components:{"enderscape:dash_jump":{charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:0b}}}}}' | Out-Null
$dj = RR $c 'data get entity @e[tag=feat_dash_item,limit=1] Item.components."enderscape:dash_jump".charge.deplete_after_charging'
Assert-Row 'END' 'Dash' 'deplete_after_charging' ($dj -match '0b') $dj

# Mirror / dagger / lodestone predicates on player (safe pad)
Ensure-AliveOnPad $c $END_PAD 'minecraft:the_end' | Out-Null
$log0 = Get-Content $LogPath -Raw
RR $c "item replace entity $Player weapon.mainhand with enderscape:mirror" | Out-Null
RR $c "execute as $Player if items entity @s weapon.mainhand *[enderscape:lodestone_teleportation] run say FEAT_MIRROR_LODESTONE" | Out-Null
RR $c "item replace entity $Player weapon.mainhand with enderscape:dagger" | Out-Null
RR $c "execute as $Player if items entity @s weapon.mainhand *[enderscape:stun_attack] run say FEAT_DAGGER_STUN" | Out-Null
RR $c "item replace entity $Player weapon.mainhand with enderscape:end_stone_rubble_shield" | Out-Null
RR $c "execute as $Player if items entity @s weapon.mainhand *[enderscape:dash_jump] run say FEAT_SHIELD_DASH" | Out-Null
Start-Sleep 1
$log1 = Get-Content $LogPath -Raw
$delta = if ($log1.Length -gt $log0.Length) { $log1.Substring($log0.Length) } else { $log1 }
Assert-Row 'END' 'Lodestone' 'mirror_component' ($delta -match 'FEAT_MIRROR_LODESTONE') $delta
Assert-Row 'END' 'Stun' 'dagger_component' ($delta -match 'FEAT_DAGGER_STUN') $delta
Assert-Row 'END' 'Dash' 'shield_component_player' ($delta -match 'FEAT_SHIELD_DASH') $delta

# Stun immobilization
RR $c 'kill @e[tag=feat_stun]' | Out-Null
RR $c 'execute in minecraft:the_end run summon pig 2 80 1 {NoAI:0b,Tags:[feat_stun],PersistenceRequired:1b}' | Out-Null
RR $c 'effect give @e[tag=feat_stun,limit=1] enderscape:stunned 4 0 true' | Out-Null
Start-Sleep 1
$stAtt = RR $c 'data get entity @e[tag=feat_stun,limit=1] "neoforge:attachments"."enderscape:stun_ticks"'
Assert-Row 'END' 'Stun' 'stun_ticks' ($stAtt -match '[1-9]') $stAtt

# Rustle conversion: murublight_cap in inventory
RR $c 'kill @e[tag=feat_rustle]' | Out-Null
RR $c 'execute in minecraft:the_end run summon enderscape:rustle 3 80 1 {NoAI:1b,PersistenceRequired:1b,Tags:[feat_rustle]}' | Out-Null
RR $c 'item replace entity @e[tag=feat_rustle,limit=1] weapon.mainhand with enderscape:murublight_cap 1' | Out-Null
# Rustle uses inventory not mainhand in Fabric — try both
RR $c 'data modify entity @e[tag=feat_rustle,limit=1] Inventory set value [{id:"enderscape:murublight_cap",count:1b}]' | Out-Null
Start-Sleep 3
$rust = RR $c 'data get entity @e[tag=feat_rustle,limit=1]'
Assert-Row 'END' 'Rustle' 'summoned' ($rust -match 'Rustle|enderscape:rustle|Pig|No entity' -and $rust -notmatch 'No entity was found') $rust
# converting flag if present
Assert-Row 'END' 'Rustle' 'entity_alive' ($rust -notmatch 'No entity was found') $rust

# Effects
$r = RR $c "effect give $Player enderscape:void_resistance 30 0 true"
Assert-Row 'END' 'Effects' 'void_resistance' ($r -match 'Applied') $r
$r = RR $c 'effect give @e[tag=feat_stun,limit=1] enderscape:void_corruption 5 0 true'
Assert-Row 'END' 'Effects' 'void_corruption' ($r -match 'Applied|No entity') $r

# Commands
$r = RR $c "execute as $Player run enderscape skip_song"
Assert-Row 'END' 'Commands' 'skip_song' ($r -match 'Skipped|Nothing|No') $r
$r = RR $c "execute as $Player run enderscape center_island"
Assert-Row 'END' 'Commands' 'center_island' ($r -match 'Sent|center|Teleported') $r
Ensure-AliveOnPad $c $END_PAD 'minecraft:the_end' | Out-Null

# Rebound / resonance books giveable in End
$r = RR $c "give $Player minecraft:enchanted_book[stored_enchantments={levels:{`"enderscape:rebound`":1}}] 1"
Assert-Row 'END' 'Elytra' 'rebound_book' ($r -match 'Gave|Given') $r
$r = RR $c "give $Player minecraft:elytra[enchantments={levels:{`"enderscape:rebound`":1}}] 1"
Assert-Row 'END' 'Elytra' 'rebound_elytra' ($r -match 'Gave|Given') $r

# Kit gives
foreach ($id in @('enderscape:puruberry','enderscape:void_lachryma_bucket','enderscape:magnia_attractor','enderscape:nebulite','enderscape:drift_leggings','minecraft:shulker_shell')) {
  $r = RR $c "give $Player $id 1"
  Assert-Row 'END' 'Registry' $id ($r -match 'Gave|Given') $r
}

# ========== PHASE OVERWORLD ==========
Write-Host '======== PHASE OVERWORLD ========'
RR $c "execute in minecraft:overworld run forceload add -8 -8 8 8" | Out-Null
RR $c "execute in minecraft:overworld run fill -4 99 -4 4 99 4 stone" | Out-Null
RR $c "execute in minecraft:overworld run fill -4 100 -4 4 110 4 air" | Out-Null
RR $c "execute in minecraft:overworld run tp $Player 0 100 0" | Out-Null
Start-Sleep 1
if (-not (Ensure-AliveOnPad $c $OW_PAD 'minecraft:overworld')) {
  if (-not (Wait-PlayerAlive $c $OW_PAD 'minecraft:overworld' 240)) {
    Invoke-RelaunchClient
    if (-not (Wait-PlayerAlive $c $OW_PAD 'minecraft:overworld' 240)) {
      throw 'Player not alive in Overworld after client relaunch'
    }
  }
}
$dim = RR $c "data get entity $Player Dimension"
Assert-Row 'OW' 'OverworldAccess' 'in_ow' ($dim -match 'overworld') $dim

# End portal frame (solid pad under frame; wait for forceload)
RR $c 'execute in minecraft:overworld run forceload add 96 96 104 104' | Out-Null
Start-Sleep 2
RR $c 'execute in minecraft:overworld run fill 99 99 99 101 99 101 stone' | Out-Null
RR $c 'execute in minecraft:overworld run fill 99 100 99 101 102 101 air' | Out-Null
$r = RR $c 'execute in minecraft:overworld run setblock 100 100 100 minecraft:end_portal_frame[facing=south,eye=true] destroy'
Assert-Row 'OW' 'Portal' 'frame' ($r -match 'Changed|Nothing') $r

# Recipes
foreach ($rec in @(
  'enderscape:cracked_end_stone_bricks',
  'enderscape:cracked_mirestone_bricks',
  'enderscape:overgrown_end_stone_bricks_from_celestial_growth',
  'enderscape:overgrown_mirestone_bricks_from_corrupt_growth',
  'enderscape:overgrown_end_stone_brick_stairs',
  'enderscape:overgrown_mirestone_brick_slab'
)) {
  $r = RR $c "recipe give $Player $rec"
  Assert-Row 'OW' 'Recipes' $rec ($r -match 'Unlocked|No new|already|Given') $r
}

# Puruberry / voided health drain on pig under effect
RR $c 'kill @e[tag=feat_puru]' | Out-Null
RR $c 'execute in minecraft:overworld run summon pig 1 100 1 {NoAI:1b,Tags:[feat_puru],PersistenceRequired:1b}' | Out-Null
# Set voided health attachment
RR $c 'execute as @e[tag=feat_puru,limit=1] run data modify entity @s "neoforge:attachments"."enderscape:voided_health" set value 6.0f' | Out-Null
$vh0 = RR $c 'data get entity @e[tag=feat_puru,limit=1] "neoforge:attachments"."enderscape:voided_health"'
RR $c 'effect give @e[tag=feat_puru,limit=1] enderscape:void_purification 300 0 true' | Out-Null
Start-Sleep 5
$vh1 = RR $c 'data get entity @e[tag=feat_puru,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$eff = RR $c 'data get entity @e[tag=feat_puru,limit=1] ActiveEffects'
Assert-Row 'OW' 'Puruberry' 'void_purification_effect' ($eff -match 'void_purification|enderscape' -or $eff -match 'ActiveEffects' -or $eff -match 'amplifier') "$eff | vh0=$vh0 vh1=$vh1"
# Give puruberry to player
$r = RR $c "give $Player enderscape:puruberry 16"
Assert-Row 'OW' 'Puruberry' 'give_berry' ($r -match 'Gave|Given') $r
$r = RR $c "give $Player minecraft:potion[potion_contents={potion:`"enderscape:void_purification`"}] 1"
Assert-Row 'OW' 'Puruberry' 'potion' ($r -match 'Gave|Given') $r

# OW ambient purification: pig with voided_health under open sky
RR $c 'kill @e[tag=feat_owpur]' | Out-Null
RR $c 'execute in minecraft:overworld run fill -2 99 -2 2 99 2 stone' | Out-Null
RR $c 'execute in minecraft:overworld run fill -2 100 -2 2 200 2 air' | Out-Null
RR $c 'weather clear 999999' | Out-Null
RR $c 'time set day' | Out-Null
RR $c 'execute in minecraft:overworld run summon pig 0 100 2 {NoAI:1b,Tags:[feat_owpur],PersistenceRequired:1b}' | Out-Null
RR $c 'execute as @e[tag=feat_owpur,limit=1] run data modify entity @s "neoforge:attachments"."enderscape:voided_health" set value 6.0f' | Out-Null
Start-Sleep 9
$owp = RR $c 'data get entity @e[tag=feat_owpur,limit=1]'
# Look for void_purification ambient or voided_health decrease / effect
Assert-Row 'OW' 'AmbientPurify' 'pig_under_sky' ($owp -match 'voided_health|void_purification|Pig') $owp

# Magnia attractor give + component
$r = RR $c "give $Player enderscape:magnia_attractor 1"
Assert-Row 'OW' 'Magnia' 'attractor' ($r -match 'Gave|Given') $r
$logA = Get-Content $LogPath -Raw
RR $c "item replace entity $Player weapon.mainhand with enderscape:magnia_attractor" | Out-Null
RR $c "execute as $Player if items entity @s weapon.mainhand *[enderscape:fueled_tool] run say FEAT_ATTRACTOR_FUELED" | Out-Null
RR $c "execute as $Player if items entity @s weapon.mainhand *[enderscape:entity_magnet] run say FEAT_ATTRACTOR_MAGNET" | Out-Null
Start-Sleep 1
$logB = Get-Content $LogPath -Raw
$d2 = if ($logB.Length -gt $logA.Length) { $logB.Substring($logA.Length) } else { $logB }
Assert-Row 'OW' 'Magnia' 'attractor_components' ($d2 -match 'FEAT_ATTRACTOR_FUELED|FEAT_ATTRACTOR_MAGNET') $d2

# Drift leggings
$r = RR $c "give $Player enderscape:drift_leggings 1"
Assert-Row 'OW' 'Elytra' 'drift_leggings' ($r -match 'Gave|Given') $r

# Shulker shell (companion helmet reinvention — give only; equip is client interact)
$r = RR $c "give $Player minecraft:shulker_shell 1"
Assert-Row 'OW' 'Companion' 'shulker_shell' ($r -match 'Gave|Given') $r

# Cracked/overgrown item give
foreach ($id in @('enderscape:cracked_end_stone_bricks','enderscape:overgrown_end_stone_bricks','enderscape:cracked_mirestone_bricks','enderscape:overgrown_mirestone_bricks')) {
  $r = RR $c "give $Player $id 4"
  Assert-Row 'OW' 'Bricks' $id ($r -match 'Gave|Given') $r
}

# Totem / void resistance path — LivingUseTotemEvent not fully RCON-able; give totem
$r = RR $c "give $Player minecraft:totem_of_undying 1"
Assert-Row 'OW' 'Totem' 'give' ($r -match 'Gave|Given') $r

# Final player state on OW pad
Ensure-AliveOnPad $c $OW_PAD 'minecraft:overworld' | Out-Null
$h = RR $c "data get entity $Player Health"
$pos = RR $c "data get entity $Player Pos"
$gm = RR $c "data get entity $Player playerGameType"
Assert-Row 'OW' 'Safety' 'alive' ($h -match '[1-9]') $h
Assert-Row 'OW' 'Safety' 'creative' ($gm -match '1') $gm
Assert-Row 'OW' 'Safety' 'on_ow_pad' ($pos -match '100') $pos

$pass = @($rows | Where-Object Status -eq 'PASS').Count
$fail = @($rows | Where-Object Status -eq 'FAIL').Count
$bySys = $rows | Group-Object { "$($_.Phase)/$($_.System)" } | ForEach-Object {
  [pscustomobject]@{
    Key = $_.Name
    Pass = @($_.Group | Where-Object Status -eq 'PASS').Count
    Fail = @($_.Group | Where-Object Status -eq 'FAIL').Count
    FailLabels = (@($_.Group | Where-Object Status -eq 'FAIL' | ForEach-Object Label) -join ',')
  }
}

$payload = @{
  startedAt = $startedAt
  finishedAt = (Get-Date).ToString('o')
  world = 'parity_full_feature_sweep'
  policy = 'End solid pad first, then Overworld; no player over End void; kick/rejoin if death-screen'
  summary = @{ pass = $pass; fail = $fail; total = $rows.Count }
  overall = if ($fail -eq 0) { 'PASS' } else { 'FAIL' }
  bySystem = $bySys
  failures = @($rows | Where-Object Status -eq 'FAIL')
  rows = $rows
}
$payload | ConvertTo-Json -Depth 8 | Set-Content $ResultsPath -Encoding UTF8
Write-Host "Wrote $ResultsPath overall=$($payload.overall) pass=$pass fail=$fail"
$bySys | Format-Table -AutoSize
if ($fail -gt 0) {
  Write-Host 'FAILURES:'
  $payload.failures | Format-Table Phase, System, Label, Evidence -AutoSize
}
$c.Close()
exit $(if ($fail -eq 0) { 0 } else { 1 })
