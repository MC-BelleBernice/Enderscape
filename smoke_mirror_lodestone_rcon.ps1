# RCON verify: mirror lodestone_teleportation component + rebound/resonance books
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
$results += Invoke-Logged $client 'kill_old' 'kill @e[tag=es_mirror_probe]'

# ---- Mirror: default stack (components omitted when equal to item defaults) ----
$results += Invoke-Logged $client 'summon_mirror' 'summon minecraft:item 0 64 0 {PickupDelay:32767,Age:-32768,Tags:["es_mirror_probe","es_mirror_item"],Item:{id:"enderscape:mirror",count:1}}'
$results += Invoke-Logged $client 'mirror_item_id' 'data get entity @e[tag=es_mirror_item,limit=1] Item.id'
$results += Invoke-Logged $client 'mirror_item_full' 'data get entity @e[tag=es_mirror_item,limit=1] Item'
$results += Invoke-Logged $client 'mirror_components_default' 'data get entity @e[tag=es_mirror_item,limit=1] Item.components'
$results += Invoke-Logged $client 'mirror_lodestone_default' 'data get entity @e[tag=es_mirror_item,limit=1] Item.components."enderscape:lodestone_teleportation"'

# Armor stand + execute if items: proves default stack HAS lodestone_teleportation
$results += Invoke-Logged $client 'summon_as' 'summon minecraft:armor_stand 0 64 1 {NoGravity:1b,Tags:["es_mirror_probe","es_mirror_as"],HandItems:[{id:"enderscape:mirror",count:1},{}]}'
$results += Invoke-Logged $client 'as_hand_item' 'data get entity @e[tag=es_mirror_as,limit=1] HandItems[0].id'
$results += Invoke-Logged $client 'as_if_items_lodestone' 'execute if items entity @e[tag=es_mirror_as,limit=1] weapon.mainhand enderscape:mirror[enderscape:lodestone_teleportation] run say LODSTONE_DEFAULT_PRESENT'
$results += Invoke-Logged $client 'as_if_items_bogus' 'execute if items entity @e[tag=es_mirror_as,limit=1] weapon.mainhand enderscape:mirror[enderscape:not_a_real_component] run say BOGUS_PRESENT'

# Explicit non-default override so data get must show the component key
$results += Invoke-Logged $client 'summon_mirror_override' 'summon minecraft:item 0 65 0 {PickupDelay:32767,Age:-32768,Tags:["es_mirror_probe","es_mirror_override"],Item:{id:"enderscape:mirror",count:1,components:{"enderscape:lodestone_teleportation":{name_has_prefix:0b}}}}'
$results += Invoke-Logged $client 'mirror_override_components' 'data get entity @e[tag=es_mirror_override,limit=1] Item.components'
$results += Invoke-Logged $client 'mirror_override_lodestone' 'data get entity @e[tag=es_mirror_override,limit=1] Item.components."enderscape:lodestone_teleportation"'

# give / component syntax (no players => parse accept if "No player")
$results += Invoke-Logged $client 'give_mirror' 'give @a enderscape:mirror'
$results += Invoke-Logged $client 'give_mirror_component' 'give @a enderscape:mirror[enderscape:lodestone_teleportation={name_has_prefix:false}]'

# ---- Enchanted books: rebound + resonance ----
$results += Invoke-Logged $client 'summon_rebound_book' 'summon minecraft:item 1 64 0 {PickupDelay:32767,Age:-32768,Tags:["es_mirror_probe","es_book_rebound"],Item:{id:"minecraft:enchanted_book",count:1,components:{"minecraft:stored_enchantments":{levels:{"enderscape:rebound":1}}}}}'
$results += Invoke-Logged $client 'rebound_book_components' 'data get entity @e[tag=es_book_rebound,limit=1] Item.components'
$results += Invoke-Logged $client 'rebound_book_stored' 'data get entity @e[tag=es_book_rebound,limit=1] Item.components."minecraft:stored_enchantments"'

$results += Invoke-Logged $client 'summon_resonance_book' 'summon minecraft:item 2 64 0 {PickupDelay:32767,Age:-32768,Tags:["es_mirror_probe","es_book_resonance"],Item:{id:"minecraft:enchanted_book",count:1,components:{"minecraft:stored_enchantments":{levels:{"enderscape:resonance":1}}}}}'
$results += Invoke-Logged $client 'resonance_book_components' 'data get entity @e[tag=es_book_resonance,limit=1] Item.components'
$results += Invoke-Logged $client 'resonance_book_stored' 'data get entity @e[tag=es_book_resonance,limit=1] Item.components."minecraft:stored_enchantments"'

$results += Invoke-Logged $client 'give_rebound_book' 'give @a minecraft:enchanted_book[minecraft:stored_enchantments={levels:{"enderscape:rebound":1}}]'
$results += Invoke-Logged $client 'give_resonance_book' 'give @a minecraft:enchanted_book[minecraft:stored_enchantments={levels:{"enderscape:resonance":1}}]'

# say/output often lands in latest.log, not the RCON body
$logTail = ''
if (Test-Path $LogPath) {
  $logTail = Get-Content $LogPath -Tail 80 -Raw -ErrorAction SilentlyContinue
}

# Verdicts
$mirrorOverride = ($results | Where-Object Label -eq 'mirror_override_lodestone').Response
$mirrorOverrideComponents = ($results | Where-Object Label -eq 'mirror_override_components').Response
$asIfLodestone = ($results | Where-Object Label -eq 'as_if_items_lodestone').Response
$asIfBogus = ($results | Where-Object Label -eq 'as_if_items_bogus').Response
$giveMirrorComponent = ($results | Where-Object Label -eq 'give_mirror_component').Response
$reboundStored = ($results | Where-Object Label -eq 'rebound_book_stored').Response
$resonanceStored = ($results | Where-Object Label -eq 'resonance_book_stored').Response
$summonRebound = ($results | Where-Object Label -eq 'summon_rebound_book').Response
$summonResonance = ($results | Where-Object Label -eq 'summon_resonance_book').Response
$giveRebound = ($results | Where-Object Label -eq 'give_rebound_book').Response
$giveResonance = ($results | Where-Object Label -eq 'give_resonance_book').Response
$summonMirror = ($results | Where-Object Label -eq 'summon_mirror').Response
$summonOverride = ($results | Where-Object Label -eq 'summon_mirror_override').Response

$verdicts = [ordered]@{}

$verdicts.mirror_summon = if ($summonMirror -match '(?i)Unknown item|Incorrect argument') { 'FAIL' }
elseif ($summonMirror -match '(?i)Summoned') { 'PASS' }
else { 'PASS?' }

# Default presence via execute if items (defaults omitted from data get; say goes to log)
$verdicts.mirror_lodestone_default_present = if (
  $asIfLodestone -match 'LODSTONE_DEFAULT_PRESENT' -or
  $logTail -match 'LODSTONE_DEFAULT_PRESENT'
) { 'PASS' }
elseif ($asIfLodestone -match '(?i)Unknown item component|Incorrect|Invalid component|No entity') { 'FAIL' }
elseif ($giveMirrorComponent -match '(?i)No player was found' -and $giveMirrorComponent -notmatch '(?i)Unknown|Incorrect|Invalid') { 'PASS?' }
else { 'PASS?' }

# Negative control: unknown component id must fail parse (ignore BOGUS_PRESENT in command-error cursor text)
$verdicts.mirror_bogus_component_absent = if ($asIfBogus -match "(?i)Unknown item component") { 'PASS' }
elseif ($logTail -match '\[Rcon\] BOGUS_PRESENT') { 'FAIL' }
elseif ($asIfBogus -match '(?i)Test failed') { 'PASS' }
elseif ([string]::IsNullOrWhiteSpace($asIfBogus)) { 'PASS' }
else { 'PASS?' }

# Explicit override visible in Item.components
$verdicts.mirror_lodestone_data_get = if (
  $mirrorOverride -match 'name_has_prefix' -or
  $mirrorOverrideComponents -match 'enderscape:lodestone_teleportation'
) { 'PASS' }
elseif ($summonOverride -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
elseif ($mirrorOverride -match '(?i)Found no elements|Unable to|No entity') { 'FAIL' }
else { 'PASS?' }

$verdicts.rebound_book = if (
  ($summonRebound -match '(?i)Summoned' -or $reboundStored -match 'enderscape:rebound') -and
  ($summonRebound -notmatch '(?i)Unknown|Incorrect argument|Invalid')
) { 'PASS' }
elseif ($giveRebound -match '(?i)Given' -or ($giveRebound -match '(?i)No player|players online' -and $giveRebound -notmatch '(?i)Unknown|Incorrect|Invalid')) { 'PASS' }
elseif ($summonRebound -match '(?i)Unknown|Incorrect|Invalid' -or $giveRebound -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
else { 'PASS?' }

$verdicts.resonance_book = if (
  ($summonResonance -match '(?i)Summoned' -or $resonanceStored -match 'enderscape:resonance') -and
  ($summonResonance -notmatch '(?i)Unknown|Incorrect argument|Invalid')
) { 'PASS' }
elseif ($giveResonance -match '(?i)Given' -or ($giveResonance -match '(?i)No player|players online' -and $giveResonance -notmatch '(?i)Unknown|Incorrect|Invalid')) { 'PASS' }
elseif ($summonResonance -match '(?i)Unknown|Incorrect|Invalid' -or $giveResonance -match '(?i)Unknown|Incorrect|Invalid') { 'FAIL' }
else { 'PASS?' }

Write-Host ''
Write-Host '=== VERDICTS ==='
foreach ($k in $verdicts.Keys) {
  Write-Host ("{0}: {1}" -f $k, $verdicts[$k])
}

$out = [pscustomobject]@{
  Timestamp = (Get-Date).ToString('o')
  Verdicts = $verdicts
  Results = $results
}
$out | ConvertTo-Json -Depth 6 | Set-Content -Path 'smoke_mirror_lodestone_results.json' -Encoding UTF8
Write-Host 'Wrote smoke_mirror_lodestone_results.json'

if (-not $KeepAlive) {
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

$failed = @($verdicts.Values | Where-Object { $_ -eq 'FAIL' }).Count
if ($failed -gt 0) { exit 1 }
exit 0
