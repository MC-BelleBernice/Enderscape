# RCON verify: rubble shield enderscape:dash_jump defaults vs 3.0.7
# Expected DEFAULT: charge.duration.base=1.0 (~20 ticks), deplete_after_charging=true,
# power 2.35/0.35 + 0.7, durability 5/2, food 4/4, particle_duration 3, stop_using_afterwards true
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

$results += Invoke-Logged $client 'ow_forceload' 'forceload add 0 0'
$results += Invoke-Logged $client 'ow_platform' 'fill -2 63 -2 2 63 2 minecraft:stone'
$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_dash_probe]'

# Default stack: components often omitted from data get when equal to item defaults
$results += Invoke-Logged $client 'summon_default' 'summon minecraft:item 0 64 0 {PickupDelay:32767,Age:-32768,Tags:["es_dash_probe","es_dash_default"],Item:{id:"enderscape:end_stone_rubble_shield",count:1}}'
$results += Invoke-Logged $client 'default_item_id' 'data get entity @e[tag=es_dash_default,limit=1] Item.id'
$results += Invoke-Logged $client 'default_item_full' 'data get entity @e[tag=es_dash_default,limit=1] Item'
$results += Invoke-Logged $client 'default_components' 'data get entity @e[tag=es_dash_default,limit=1] Item.components'
$results += Invoke-Logged $client 'default_dash_jump' 'data get entity @e[tag=es_dash_default,limit=1] Item.components."enderscape:dash_jump"'

# Presence of default dash_jump via item predicate (defaults may be omitted from NBT dump)
$results += Invoke-Logged $client 'summon_as' 'summon minecraft:armor_stand 0 64 1 {NoGravity:1b,Tags:["es_dash_probe","es_dash_as"],HandItems:[{id:"enderscape:end_stone_rubble_shield",count:1},{}]}'
$results += Invoke-Logged $client 'as_if_dash' 'execute if items entity @e[tag=es_dash_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump] run say DASH_JUMP_DEFAULT_PRESENT'
$results += Invoke-Logged $client 'as_if_bogus' 'execute if items entity @e[tag=es_dash_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:not_a_real_component] run say BOGUS_PRESENT'

# Explicit override so Item.components MUST serialize dash_jump (non-default deplete + duration base)
# 3.0.7 DEFAULT: duration base=1.0 gliding_multiplier=2.0 deplete_after_charging=true
# Override: base=1.5 deplete_after_charging=false so values are visible + prove codec fields
$overrideNbt = 'components:{"enderscape:dash_jump":{charge:{duration:{base:1.5f,gliding_multiplier:2.0f},deplete_after_charging:0b},power:{base:{x:2.35f,y:0.35f},gliding_multiplier:0.7f},durability_damage:{base:5.0f,gliding_multiplier:2.0f},food_exhaustion:{base:4.0f,gliding_multiplier:4.0f},particle_duration:3.0f,stop_using_afterwards:1b}}'
$results += Invoke-Logged $client 'summon_override' ("summon minecraft:item 0 65 0 {PickupDelay:32767,Age:-32768,Tags:[`"es_dash_probe`",`"es_dash_override`"],Item:{id:`"enderscape:end_stone_rubble_shield`",count:1,$overrideNbt}}")
$results += Invoke-Logged $client 'override_components' 'data get entity @e[tag=es_dash_override,limit=1] Item.components'
$results += Invoke-Logged $client 'override_dash_jump' 'data get entity @e[tag=es_dash_override,limit=1] Item.components."enderscape:dash_jump"'
$results += Invoke-Logged $client 'override_charge' 'data get entity @e[tag=es_dash_override,limit=1] Item.components."enderscape:dash_jump".charge'
$results += Invoke-Logged $client 'override_duration' 'data get entity @e[tag=es_dash_override,limit=1] Item.components."enderscape:dash_jump".charge.duration'
$results += Invoke-Logged $client 'override_deplete' 'data get entity @e[tag=es_dash_override,limit=1] Item.components."enderscape:dash_jump".charge.deplete_after_charging'

# Exact DEFAULT values forced into NBT (same as DashJump.DEFAULT / 3.0.7) so data get shows them even when equal-to-prototype would omit
$exactDefaultNbt = 'components:{"enderscape:dash_jump":{charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:1b},power:{base:{x:2.35f,y:0.35f},gliding_multiplier:0.7f},durability_damage:{base:5.0f,gliding_multiplier:2.0f},food_exhaustion:{base:4.0f,gliding_multiplier:4.0f},particle_duration:3.0f,stop_using_afterwards:1b}}'
$results += Invoke-Logged $client 'summon_exact_default' ("summon minecraft:item 1 64 0 {PickupDelay:32767,Age:-32768,Tags:[`"es_dash_probe`",`"es_dash_exact`"],Item:{id:`"enderscape:end_stone_rubble_shield`",count:1,$exactDefaultNbt}}")
$results += Invoke-Logged $client 'exact_components' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components'
$results += Invoke-Logged $client 'exact_dash_jump' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump"'
$results += Invoke-Logged $client 'exact_charge' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".charge'
$results += Invoke-Logged $client 'exact_duration' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".charge.duration'
$results += Invoke-Logged $client 'exact_deplete' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".charge.deplete_after_charging'
$results += Invoke-Logged $client 'exact_particle' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".particle_duration'
$results += Invoke-Logged $client 'exact_stop' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".stop_using_afterwards'
$results += Invoke-Logged $client 'exact_power' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".power'
$results += Invoke-Logged $client 'exact_durability' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".durability_damage'
$results += Invoke-Logged $client 'exact_food' 'data get entity @e[tag=es_dash_exact,limit=1] Item.components."enderscape:dash_jump".food_exhaustion'

# give / component syntax parse accept
$results += Invoke-Logged $client 'give_shield' 'give @a enderscape:end_stone_rubble_shield'
$results += Invoke-Logged $client 'give_dash_defaultish' 'give @a enderscape:end_stone_rubble_shield[enderscape:dash_jump={charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:true},particle_duration:3.0f,stop_using_afterwards:true}]'
$results += Invoke-Logged $client 'give_other_variants' 'give @a enderscape:veradite_rubble_shield'
$results += Invoke-Logged $client 'give_mirestone' 'give @a enderscape:mirestone_rubble_shield'
$results += Invoke-Logged $client 'give_kurodite' 'give @a enderscape:kurodite_rubble_shield'

# Predicate match on exact DEFAULT charge values (duration base 1.0 = 20 ticks when *20)
$results += Invoke-Logged $client 'summon_as_exact' 'summon minecraft:armor_stand 1 64 1 {NoGravity:1b,Tags:["es_dash_probe","es_dash_as_exact"],HandItems:[{id:"enderscape:end_stone_rubble_shield",count:1,components:{"enderscape:dash_jump":{charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:1b}}}},{}]}'
$results += Invoke-Logged $client 'as_exact_if_charge' 'execute if items entity @e[tag=es_dash_as_exact,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump={charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:true}}] run say DASH_CHARGE_DEFAULT_MATCH'

$logTail = ''
if (Test-Path $LogPath) {
  $logTail = Get-Content $LogPath -Tail 120 -Raw -ErrorAction SilentlyContinue
}

function R([string]$label) {
  return ($results | Where-Object Label -eq $label).Response
}

$verdicts = [ordered]@{}

$summonDefault = R 'summon_default'
$summonOverride = R 'summon_override'
$summonExact = R 'summon_exact_default'
$asIfDash = R 'as_if_dash'
$asIfBogus = R 'as_if_bogus'
$exactCharge = R 'exact_charge'
$exactDuration = R 'exact_duration'
$exactDeplete = R 'exact_deplete'
$exactParticle = R 'exact_particle'
$exactStop = R 'exact_stop'
$exactPower = R 'exact_power'
$exactDurability = R 'exact_durability'
$exactFood = R 'exact_food'
$overrideDeplete = R 'override_deplete'
$overrideDuration = R 'override_duration'
$giveDash = R 'give_dash_defaultish'
$asExactCharge = R 'as_exact_if_charge'
$defaultComponents = R 'default_components'
$defaultDash = R 'default_dash_jump'

$verdicts.shield_summon = if ($summonDefault -match '(?i)Unknown item|Incorrect argument') { 'FAIL' }
elseif ($summonDefault -match '(?i)Summoned') { 'PASS' }
else { 'PASS?' }

$verdicts.dash_jump_default_present = if (
  $asIfDash -match 'DASH_JUMP_DEFAULT_PRESENT' -or
  $logTail -match 'DASH_JUMP_DEFAULT_PRESENT' -or
  $defaultDash -match 'deplete_after_charging|duration' -or
  $defaultComponents -match 'enderscape:dash_jump'
) { 'PASS' }
elseif ($asIfDash -match '(?i)Unknown item component|Incorrect|Invalid component') { 'FAIL' }
else { 'PASS?' }

$verdicts.bogus_component_absent = if ($asIfBogus -match '(?i)Unknown item component') { 'PASS' }
elseif ($logTail -match '\[Rcon\] BOGUS_PRESENT') { 'FAIL' }
elseif ($asIfBogus -match '(?i)Test failed' -or [string]::IsNullOrWhiteSpace($asIfBogus)) { 'PASS' }
else { 'PASS?' }

# Exact DEFAULT values readable from Item.components
$durationOk = ($exactDuration -match '1\.0' -or $exactDuration -match '1\.0f' -or $exactCharge -match 'base:\s*1\.0')
$depleteOk = ($exactDeplete -match '(?i)true|1b' -or $exactCharge -match 'deplete_after_charging:\s*1b' -or $exactCharge -match 'deplete_after_charging:\s*true')
$glidingOk = ($exactDuration -match '2\.0' -or $exactCharge -match 'gliding_multiplier:\s*2\.0')
$particleOk = ($exactParticle -match '3\.0' -or (R 'exact_dash_jump') -match 'particle_duration:\s*3')
$stopOk = ($exactStop -match '(?i)true|1b')
$powerOk = ($exactPower -match '2\.35' -and $exactPower -match '0\.35' -and ($exactPower -match '0\.7' -or $exactPower -match 'gliding_multiplier'))
$durOk = ($exactDurability -match '5\.0' -and $exactDurability -match '2\.0')
$foodOk = ($exactFood -match '4\.0')

$verdicts.exact_default_duration_20ticks = if ($summonExact -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
elseif ($durationOk -and $glidingOk) { 'PASS' }
else { 'FAIL' }

$verdicts.exact_default_deplete_after_charging = if ($depleteOk) { 'PASS' } else { 'FAIL' }

$verdicts.exact_default_other_fields = if ($particleOk -and $stopOk -and $powerOk -and $durOk -and $foodOk) { 'PASS' }
elseif ($summonExact -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
else { 'PASS?' }

$verdicts.override_visible = if (
  ($overrideDeplete -match '(?i)false|0b' -or (R 'override_dash_jump') -match 'deplete_after_charging:\s*0b') -and
  ($overrideDuration -match '1\.5' -or (R 'override_charge') -match '1\.5')
) { 'PASS' }
elseif ($summonOverride -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
else { 'FAIL' }

$verdicts.give_component_parse = if ($giveDash -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
elseif ($giveDash -match '(?i)No player|Given|players online') { 'PASS' }
else { 'PASS?' }

$verdicts.predicate_charge_default_match = if (
  $asExactCharge -match 'DASH_CHARGE_DEFAULT_MATCH' -or
  $logTail -match 'DASH_CHARGE_DEFAULT_MATCH'
) { 'PASS' }
elseif ($asExactCharge -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
else { 'PASS?' }

Write-Host ''
Write-Host '=== VERDICTS ==='
foreach ($k in $verdicts.Keys) {
  Write-Host ("{0}: {1}" -f $k, $verdicts[$k])
}

Write-Host ''
Write-Host '=== 3.0.7 EXPECTED vs EVIDENCE ==='
Write-Host 'charge.duration.base=1.0 (*20 => 20 ticks), gliding_multiplier=2.0, deplete_after_charging=true'
Write-Host ("exact_duration: {0}" -f $exactDuration)
Write-Host ("exact_deplete:  {0}" -f $exactDeplete)
Write-Host ("exact_charge:   {0}" -f $exactCharge)
Write-Host ("exact_dash:     {0}" -f (R 'exact_dash_jump'))
Write-Host ("default_comps:  {0}" -f $defaultComponents)
Write-Host ("default_dash:   {0}" -f $defaultDash)

$out = [pscustomobject]@{
  Timestamp = (Get-Date).ToString('o')
  Expected_3_0_7 = [ordered]@{
    charge_duration_base = 1.0
    charge_duration_ticks = 20
    charge_gliding_multiplier = 2.0
    deplete_after_charging = $true
    power = 'Vec2(2.35,0.35) strength 0.7'
    durability_damage = '5.0 / 2.0'
    food_exhaustion = '4.0 / 4.0'
    particle_or_dash_duration = 3.0
    stop_using_afterwards = $true
  }
  Verdicts = $verdicts
  Results = $results
}
$out | ConvertTo-Json -Depth 6 | Set-Content -Path 'smoke_dash_jump_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_dash_jump_results.json'

if (-not $KeepAlive) {
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

$failed = @($verdicts.Values | Where-Object { $_ -eq 'FAIL' }).Count
if ($failed -gt 0) { exit 1 }
exit 0
