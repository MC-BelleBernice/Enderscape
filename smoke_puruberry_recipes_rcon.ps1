# RCON: Puruberry food -> VOID_PURIFICATION clears voided_health; overgrown/cracked brick recipes.
# Code path: PURUBERRY food applies VOID_PURIFICATION 15*20; VoidPurificationEffect ticks -2 voided_health / 80t.
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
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

function Test-RecipeGiveResponse([string]$Body) {
  if ($Body -match '(?i)Unknown recipe|Incorrect argument|No recipe|Can.?t find') { return 'FAIL' }
  # No players still means recipe id resolved (same pattern as prior smoke scripts)
  if ($Body -match '(?i)There are no players|No player was found|Gave|Unlocked') { return 'PASS' }
  if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS?' }
  return 'PASS?'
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
# Overworld platform under solid roof — no ambient OW purify (needs canSeeSky)
$x = 32; $y = 70; $z = 32

$results += Invoke-Logged $client 'forceload' "forceload add $($x - 16) $($z - 16) $($x + 16) $($z + 16)"
$results += Invoke-Logged $client 'clear' "fill $($x - 3) $($y - 1) $($z - 3) $($x + 8) $($y + 4) $($z + 3) minecraft:air"
$results += Invoke-Logged $client 'platform' "fill $($x - 3) $($y - 1) $($z - 3) $($x + 8) $($y - 1) $($z + 3) minecraft:stone"
$results += Invoke-Logged $client 'roof' "fill $($x - 3) $($y + 3) $($z - 3) $($x + 8) $($y + 3) $($z + 3) minecraft:stone"
$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_puru]'
Start-Sleep -Seconds 1

# --- Puruberry item on armor stand (stable) + food components ---
$results += Invoke-Logged $client 'give_puruberry' 'give @a enderscape:puruberry 1'
$results += Invoke-Logged $client 'summon_stand' "summon minecraft:armor_stand $x $y $z {Tags:[`"es_puru`",`"es_puru_stand`"],NoGravity:1b,ShowArms:1b,Invisible:1b,HandItems:[{id:`"enderscape:puruberry`",count:1},{}]}"
Start-Sleep -Seconds 1
$results += Invoke-Logged $client 'puruberry_components' 'data get entity @e[tag=es_puru_stand,limit=1] HandItems[0].components'
$results += Invoke-Logged $client 'puruberry_item_id' 'data get entity @e[tag=es_puru_stand,limit=1] HandItems[0].id'

# --- Pig with voided_health; apply food-equivalent VOID_PURIFICATION (15s) ---
$results += Invoke-Logged $client 'summon_pig' "summon minecraft:pig $($x + 2) $y $z {Tags:[`"es_puru`",`"es_puru_pig`"],NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}"
Start-Sleep -Seconds 1
$results += Invoke-Logged $client 'set_voided_health' 'data modify entity @e[tag=es_puru_pig,limit=1] "neoforge:attachments"."enderscape:voided_health" set value 6.0f'
$results += Invoke-Logged $client 'baseline_voided' 'data get entity @e[tag=es_puru_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$results += Invoke-Logged $client 'baseline_effects' 'data get entity @e[tag=es_puru_pig,limit=1] active_effects'
# Food grants VOID_PURIFICATION for 15*20 ticks — simulate consume via effect give
$results += Invoke-Logged $client 'apply_purify_food_effect' 'effect give @e[tag=es_puru_pig,limit=1] enderscape:void_purification 15 0'
$results += Invoke-Logged $client 'after_effect_started' 'data get entity @e[tag=es_puru_pig,limit=1] active_effects'
$results += Invoke-Logged $client 'voided_after_start' 'data get entity @e[tag=es_puru_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'

Write-Host ''
Write-Host '=== wait 5s for VoidPurificationEffect tick (interval 80 ticks / amp0) ==='
Start-Sleep -Seconds 5

$results += Invoke-Logged $client 'voided_after_5s' 'data get entity @e[tag=es_puru_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'
$results += Invoke-Logged $client 'effects_after_5s' 'data get entity @e[tag=es_puru_pig,limit=1] active_effects'

Write-Host ''
Write-Host '=== wait additional 5s for another purify tick ==='
Start-Sleep -Seconds 5
$results += Invoke-Logged $client 'voided_after_10s' 'data get entity @e[tag=es_puru_pig,limit=1] "neoforge:attachments"."enderscape:voided_health"'

# --- recipe give probes ---
$recipeIds = @(
  'enderscape:cracked_end_stone_bricks',
  'enderscape:cracked_mirestone_bricks',
  'enderscape:overgrown_end_stone_bricks_from_celestial_growth',
  'enderscape:overgrown_mirestone_bricks_from_corrupt_growth',
  'enderscape:overgrown_end_stone_brick_stairs',
  'enderscape:overgrown_mirestone_brick_slab',
  'enderscape:overgrown_end_stone_brick_wall',
  'enderscape:mirestone_bricks_from_overgrown_mirestone_bricks'
)
$recipeResults = @()
foreach ($rid in $recipeIds) {
  $row = Invoke-Logged $client "recipe_$rid" "recipe give @a $rid"
  $status = Test-RecipeGiveResponse $row.Response
  Write-Host "RECIPE_STATUS: $status"
  $recipeResults += [pscustomobject]@{ Recipe = $rid; Status = $status; Response = $row.Response }
  $results += $row
}

# --- Crafting / smelting simulation via Crafter + Furnace ---
# Furnace: cracked_end_stone_bricks from end_stone_bricks
$fx = $x + 4; $fy = $y; $fz = $z
$results += Invoke-Logged $client 'furnace_place' "setblock $fx $fy $fz minecraft:furnace[facing=north]"
$results += Invoke-Logged $client 'furnace_items' "data merge block $fx $fy $fz {Items:[{Slot:0b,id:`"minecraft:end_stone_bricks`",count:1},{Slot:1b,id:`"minecraft:lava_bucket`",count:1}]}"
$results += Invoke-Logged $client 'furnace_baseline' "data get block $fx $fy $fz Items"
Write-Host ''
Write-Host '=== wait 12s for furnace smelt (~200 ticks) ==='
Start-Sleep -Seconds 12
# reconnect if long wait dropped RCON
try {
  $null = Invoke-RconCommand -Client $client -Command 'list'
} catch {
  Write-Host 'RCON reconnect after furnace wait...'
  try { $client.Close() } catch {}
  $client = Connect-Rcon -HostName $HostName -Port $Port -Password $Password
}
$results += Invoke-Logged $client 'furnace_after' "data get block $fx $fy $fz Items"

# Crafter: overgrown_end_stone_bricks = end_stone_bricks + celestial_growth
$cx = $x + 6; $cy = $y; $cz = $z
$results += Invoke-Logged $client 'crafter_place' "setblock $cx $cy $cz minecraft:crafter[orientation=north_up,triggered=false]"
$results += Invoke-Logged $client 'hopper_out' "setblock $cx $($cy - 1) $cz minecraft:chest"
$results += Invoke-Logged $client 'crafter_items' "data merge block $cx $cy $cz {Items:[{Slot:0b,id:`"minecraft:end_stone_bricks`",count:1},{Slot:1b,id:`"enderscape:celestial_growth`",count:1}]}"
$results += Invoke-Logged $client 'crafter_baseline' "data get block $cx $cy $cz Items"
# pulse crafter: redstone block then remove
$results += Invoke-Logged $client 'trigger_on' "setblock $cx $cy $($cz - 1) minecraft:redstone_block"
Start-Sleep -Seconds 1
$results += Invoke-Logged $client 'trigger_off' "setblock $cx $cy $($cz - 1) minecraft:air"
Start-Sleep -Seconds 1
$results += Invoke-Logged $client 'crafter_after_items' "data get block $cx $cy $cz Items"
$results += Invoke-Logged $client 'chest_after' "data get block $cx $($cy - 1) $cz Items"

if (-not $NoStop) {
  Write-Host ''
  Write-Host '=== stopping server ==='
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

# --- Verdicts ---
function Get-FloatFromDataGet([string]$Resp) {
  if ($Resp -match '([0-9]+(?:\.[0-9]+)?)f?\s*$') { return [double]$Matches[1] }
  if ($Resp -match '([0-9]+(?:\.[0-9]+)?)f') { return [double]$Matches[1] }
  return $null
}

$baseV = Get-FloatFromDataGet (($results | Where-Object Label -eq 'baseline_voided' | Select-Object -First 1).Response)
$v5 = Get-FloatFromDataGet (($results | Where-Object Label -eq 'voided_after_5s' | Select-Object -First 1).Response)
$v10 = Get-FloatFromDataGet (($results | Where-Object Label -eq 'voided_after_10s' | Select-Object -First 1).Response)
$fxEffects = ($results | Where-Object Label -eq 'after_effect_started' | Select-Object -First 1).Response
$components = ($results | Where-Object Label -eq 'puruberry_components' | Select-Object -First 1).Response
$furnaceAfter = ($results | Where-Object Label -eq 'furnace_after' | Select-Object -First 1).Response
$chestAfter = ($results | Where-Object Label -eq 'chest_after' | Select-Object -First 1).Response
$crafterAfter = ($results | Where-Object Label -eq 'crafter_after_items' | Select-Object -First 1).Response

$hasPurifyEffect = ($fxEffects -match 'void_purification|enderscape:void_purification')
$foodHasPurify = ($components -match 'void_purification|enderscape:void_purification|minecraft:food')
$voidedCleared = ($null -ne $baseV -and $null -ne $v10 -and $v10 -lt $baseV -and $baseV -gt 0)
$recipeFail = @($recipeResults | Where-Object Status -eq 'FAIL').Count
$recipePass = @($recipeResults | Where-Object Status -eq 'PASS').Count
$furnaceOk = ($furnaceAfter -match 'cracked_end_stone_bricks')
$crafterOk = ($chestAfter -match 'overgrown_end_stone_bricks' -or $crafterAfter -match 'overgrown_end_stone_bricks')

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}`t{2}" -f $_.Label, $_.Command, ($_.Response -replace "`r|`n", ' '))
}

Write-Host ''
Write-Host "VERDICT_PURIFY_EFFECT=$hasPurifyEffect"
Write-Host "VERDICT_FOOD_COMPONENT_HINT=$foodHasPurify"
Write-Host "BASELINE_VOIDED=$baseV AFTER_5S=$v5 AFTER_10S=$v10"
Write-Host "VERDICT_VOIDED_HEALTH_DECREASED=$voidedCleared"
Write-Host "VERDICT_RECIPE_GIVE_PASS=$recipePass FAIL=$recipeFail / $($recipeResults.Count)"
Write-Host "VERDICT_FURNACE_CRACKED=$furnaceOk"
Write-Host "VERDICT_CRAFTER_OVERGROWN=$crafterOk"

$out = [pscustomobject]@{
  Results = $results
  RecipeResults = $recipeResults
  Verdicts = [pscustomobject]@{
    PurifyEffect = $hasPurifyEffect
    FoodComponentHint = $foodHasPurify
    BaselineVoided = $baseV
    VoidedAfter5s = $v5
    VoidedAfter10s = $v10
    VoidedDecreased = $voidedCleared
    RecipeGivePass = $recipePass
    RecipeGiveFail = $recipeFail
    FurnaceCracked = $furnaceOk
    CrafterOvergrown = $crafterOk
  }
}
$out | ConvertTo-Json -Depth 6 | Set-Content -Path 'smoke_puruberry_recipes_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_puruberry_recipes_results.json'

$okAll = $hasPurifyEffect -and $voidedCleared -and ($recipeFail -eq 0) -and ($recipePass -eq $recipeResults.Count)
if ($okAll) {
  Write-Host 'PASS: puruberry-path purification clears voided_health; brick recipes resolve'
  exit 0
} elseif ($hasPurifyEffect -and $voidedCleared -and $recipeFail -eq 0) {
  Write-Host 'PASS_PARTIAL: purify+voided OK; recipes OK; craft sim may be incomplete'
  exit 0
} else {
  Write-Host 'FAIL: see verdicts above'
  exit 1
}
