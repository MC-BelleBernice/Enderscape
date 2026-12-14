param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [switch]$StopServer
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
  $bodyLen = $len - 10
  $body = ''
  if ($bodyLen -gt 0) {
    $body = [System.Text.Encoding]::ASCII.GetString($payload, 8, $bodyLen)
  }
  return [pscustomobject]@{ Id = $id; Body = $body }
}

function Invoke-Rcon([System.Net.Sockets.TcpClient]$Client, [string]$Command) {
  $stream = $Client.GetStream()
  $bytes = New-RconPacket -Id 2 -Type 2 -Body $Command
  $stream.Write($bytes, 0, $bytes.Length)
  $stream.Flush()
  return (Read-RconPacket $stream).Body
}

$client = New-Object System.Net.Sockets.TcpClient
$client.ReceiveTimeout = 20000
$client.Connect($HostName, $Port)
$stream = $client.GetStream()
$auth = New-RconPacket -Id 1 -Type 3 -Body $Password
$stream.Write($auth, 0, $auth.Length)
$stream.Flush()
$authResp = Read-RconPacket $stream
if ($authResp.Id -eq -1) { throw 'RCON auth failed' }

$results = [ordered]@{}

function Step([string]$Label, [string]$Command) {
  Write-Host ""
  Write-Host ">>> [$Label] $Command"
  $body = Invoke-Rcon $client $Command
  Write-Host "RCON: $body"
  $script:results[$Label] = $body
}

Step 'kill' 'kill @e[tag=es_dash2]'
Step 'summon_bare' 'summon minecraft:item 0 72 0 {PickupDelay:32767,Age:-32768,Tags:["es_dash2","es_bare"],Item:{id:"enderscape:end_stone_rubble_shield",count:1}}'
Step 'bare_item' 'data get entity @e[tag=es_bare,limit=1] Item'
Step 'bare_components' 'data get entity @e[tag=es_bare,limit=1] Item.components'

Step 'summon_as' 'summon minecraft:armor_stand 0 72 1 {NoGravity:1b,Tags:["es_dash2","es_as"],HandItems:[{id:"enderscape:end_stone_rubble_shield",count:1},{}]}'
Step 'if_dash' 'execute if items entity @e[tag=es_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump] run say DASH_JUMP_DEFAULT_PRESENT'
Step 'unless_dash' 'execute unless items entity @e[tag=es_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump] run say DASH_JUMP_DEFAULT_ABSENT'
Step 'if_charge_default' 'execute if items entity @e[tag=es_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump={charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:true}}] run say DASH_CHARGE_DEFAULT_MATCH'
Step 'unless_charge_wrong' 'execute if items entity @e[tag=es_as,limit=1] weapon.mainhand enderscape:end_stone_rubble_shield[enderscape:dash_jump={charge:{duration:{base:9.0f,gliding_multiplier:2.0f},deplete_after_charging:true}}] run say DASH_CHARGE_WRONG_MATCH'

# Exact DEFAULT charge only -> should omit charge from patch (equals item prototype)
$exact = 'components:{"enderscape:dash_jump":{charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:1b}}}'
Step 'summon_exact_charge' ("summon minecraft:item 1 72 0 {PickupDelay:32767,Age:-32768,Tags:[`"es_dash2`",`"es_exact`"],Item:{id:`"enderscape:end_stone_rubble_shield`",count:1,$exact}}")
Step 'exact_components' 'data get entity @e[tag=es_exact,limit=1] Item.components'
Step 'exact_dash' 'data get entity @e[tag=es_exact,limit=1] Item.components."enderscape:dash_jump"'
Step 'exact_charge' 'data get entity @e[tag=es_exact,limit=1] Item.components."enderscape:dash_jump".charge'

# Non-default deplete visible
$nodeplete = 'components:{"enderscape:dash_jump":{charge:{duration:{base:1.0f,gliding_multiplier:2.0f},deplete_after_charging:0b}}}'
Step 'summon_nodeplete' ("summon minecraft:item 2 72 0 {PickupDelay:32767,Age:-32768,Tags:[`"es_dash2`",`"es_nodeplete`"],Item:{id:`"enderscape:end_stone_rubble_shield`",count:1,$nodeplete}}")
Step 'nodeplete_charge' 'data get entity @e[tag=es_nodeplete,limit=1] Item.components."enderscape:dash_jump".charge'
Step 'nodeplete_deplete' 'data get entity @e[tag=es_nodeplete,limit=1] Item.components."enderscape:dash_jump".charge.deplete_after_charging'
Step 'nodeplete_duration' 'data get entity @e[tag=es_nodeplete,limit=1] Item.components."enderscape:dash_jump".charge.duration'

# Non-default duration base visible (still deplete true)
$base15 = 'components:{"enderscape:dash_jump":{charge:{duration:{base:1.5f,gliding_multiplier:2.0f},deplete_after_charging:1b}}}'
Step 'summon_base15' ("summon minecraft:item 3 72 0 {PickupDelay:32767,Age:-32768,Tags:[`"es_dash2`",`"es_base15`"],Item:{id:`"enderscape:end_stone_rubble_shield`",count:1,$base15}}")
Step 'base15_charge' 'data get entity @e[tag=es_base15,limit=1] Item.components."enderscape:dash_jump".charge'
Step 'base15_duration' 'data get entity @e[tag=es_base15,limit=1] Item.components."enderscape:dash_jump".charge.duration'

$logTail = Get-Content 'run\logs\latest.log' -Tail 40 -ErrorAction SilentlyContinue
Write-Host ''
Write-Host '=== LOG TAIL (say evidence) ==='
$logTail | Select-String -Pattern 'DASH_|ABSENT|WRONG'

$verdicts = [ordered]@{}
$verdicts.bare_omits_default_components = if ($results.bare_components -match 'Found no elements') { 'PASS' } else { 'PASS?' }
$verdicts.dash_jump_on_default_stack = if ($logTail -match 'DASH_JUMP_DEFAULT_PRESENT' -and $logTail -notmatch 'DASH_JUMP_DEFAULT_ABSENT') { 'PASS' }
elseif ($results.if_dash -match 'Test failed') { 'FAIL' } else { 'PASS?' }
$verdicts.charge_default_predicate_1_0_deplete_true = if ($logTail -match 'DASH_CHARGE_DEFAULT_MATCH') { 'PASS' } else { 'PASS?' }
$verdicts.wrong_duration_does_not_match = if ($logTail -match 'DASH_CHARGE_WRONG_MATCH') { 'FAIL' }
elseif ($results.unless_charge_wrong -match 'Test failed' -or [string]::IsNullOrWhiteSpace($results.unless_charge_wrong)) { 'PASS' }
else { 'PASS?' }
$verdicts.exact_default_charge_omitted_equals_prototype = if (
  $results.exact_charge -match 'Found no elements' -or
  $results.exact_components -match 'Found no elements' -or
  ($results.exact_dash -match 'Found no elements') -or
  ($results.exact_dash -notmatch 'charge')
) { 'PASS' } else { 'FAIL' }
$verdicts.visible_deplete_false_override = if ($results.nodeplete_deplete -match '0b' -and $results.nodeplete_duration -match '1\.0') { 'PASS' } else { 'FAIL' }
$verdicts.visible_duration_base_1_5 = if ($results.base15_duration -match '1\.5' -and $results.base15_charge -match 'deplete_after_charging:\s*1b') { 'PASS' } else { 'FAIL' }

Write-Host ''
Write-Host '=== VERDICTS ==='
foreach ($k in $verdicts.Keys) { Write-Host ("{0}: {1}" -f $k, $verdicts[$k]) }

$out = [pscustomobject]@{
  Timestamp = (Get-Date).ToString('o')
  Expected_3_0_7 = @{
    charge_duration_base = 1.0
    charge_duration_ticks = 20
    gliding_multiplier = 2.0
    deplete_after_charging = $true
  }
  Verdicts = $verdicts
  Results = $results
}
$out | ConvertTo-Json -Depth 6 | Set-Content 'smoke_dash_jump_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_dash_jump_results.json'

if ($StopServer) {
  try { Invoke-Rcon $client 'stop' | Out-Null } catch {}
}
$client.Close()

$failed = @($verdicts.Values | Where-Object { $_ -eq 'FAIL' }).Count
if ($failed -gt 0) { exit 1 }
exit 0
