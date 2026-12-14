# RCON: verify enderscape:bounce_strength + lodestone_teleportation_maximum_range attribute surface
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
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

Write-Host '=== connecting RCON ==='
$client = $null
for ($i = 0; $i -lt 20; $i++) {
  try {
    $client = Connect-Rcon -HostName $HostName -Port $Port -Password $Password
    break
  } catch {
    Start-Sleep -Seconds 1
  }
}
if (-not $client) { throw 'FAIL: could not connect RCON' }

$tag = 'es_bounce_attr'
$cmds = @(
  [pscustomobject]@{ Label = 'cleanup'; Cmd = "/kill @e[tag=$tag]" },
  [pscustomobject]@{ Label = 'forceload'; Cmd = '/forceload add 10 10' },
  [pscustomobject]@{ Label = 'summon_zombie'; Cmd = "/summon minecraft:zombie 10 80 10 {Tags:[`"$tag`"],NoAI:1b,PersistenceRequired:1b,Silent:1b,Invulnerable:1b}" },
  [pscustomobject]@{ Label = 'bounce_get_baseline'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength get" },
  [pscustomobject]@{ Label = 'bounce_base_get'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength base get" },
  [pscustomobject]@{ Label = 'equip_rebound_elytra'; Cmd = "/item replace entity @e[tag=$tag,limit=1] armor.chest with minecraft:elytra[minecraft:enchantments={levels:{`"enderscape:rebound`":1}}]" },
  [pscustomobject]@{ Label = 'chest_item_check'; Cmd = "/data get entity @e[tag=$tag,limit=1] ArmorItems[2]" },
  [pscustomobject]@{ Label = 'bounce_get_after_elytra'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength get" },
  [pscustomobject]@{ Label = 'clear_chest'; Cmd = "/item replace entity @e[tag=$tag,limit=1] armor.chest with minecraft:air" },
  [pscustomobject]@{ Label = 'bounce_get_after_clear'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength get" },
  [pscustomobject]@{ Label = 'equip_rebound_boots'; Cmd = "/item replace entity @e[tag=$tag,limit=1] armor.feet with minecraft:iron_boots[minecraft:enchantments={levels:{`"enderscape:rebound`":1}}]" },
  [pscustomobject]@{ Label = 'feet_item_check'; Cmd = "/data get entity @e[tag=$tag,limit=1] ArmorItems[0]" },
  [pscustomobject]@{ Label = 'bounce_get_after_boots'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength get" },
  [pscustomobject]@{ Label = 'bounce_base_set'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength base set 1.25" },
  [pscustomobject]@{ Label = 'bounce_get_after_base_set'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:bounce_strength get" },
  [pscustomobject]@{ Label = 'lodestone_attr_get'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:lodestone_teleportation_maximum_range get" },
  [pscustomobject]@{ Label = 'lodestone_attr_base_get'; Cmd = "/attribute @e[tag=$tag,limit=1] enderscape:lodestone_teleportation_maximum_range base get" },
  [pscustomobject]@{ Label = 'cleanup_final'; Cmd = "/kill @e[tag=$tag]" }
)

$results = @()
foreach ($row in $cmds) {
  $body = Invoke-RconCommand -Client $client -Command $row.Cmd
  Write-Host ("[{0}] {1}" -f $row.Label, $row.Cmd)
  Write-Host ("  -> {0}" -f ($body -replace "`r|`n", ' ').Trim())
  $results += [pscustomobject]@{
    Label = $row.Label
    Command = $row.Cmd
    Response = $body
  }
  Start-Sleep -Milliseconds 80
}

# Verdicts
$baseline = ($results | Where-Object Label -eq 'bounce_get_baseline').Response
$afterElytra = ($results | Where-Object Label -eq 'bounce_get_after_elytra').Response
$afterBoots = ($results | Where-Object Label -eq 'bounce_get_after_boots').Response
$afterBase = ($results | Where-Object Label -eq 'bounce_get_after_base_set').Response
$lodestone = ($results | Where-Object Label -eq 'lodestone_attr_get').Response

function Parse-AttrValue([string]$text) {
  if ($text -match '([0-9]+(?:\.[0-9]+)?)') { return [double]$Matches[1] }
  return $null
}

$vBaseline = Parse-AttrValue $baseline
$vElytra = Parse-AttrValue $afterElytra
$vBoots = Parse-AttrValue $afterBoots
$vBase = Parse-AttrValue $afterBase

$verdicts = [ordered]@{
  bounce_strength_attribute_exists = if ($baseline -match '(?i)Unknown|Incorrect argument|Can''t find') { 'FAIL' } elseif ($null -ne $vBaseline) { 'PASS' } else { 'PASS?' }
  bounce_baseline_is_zero = if ($vBaseline -eq 0) { 'PASS' } else { "FAIL (got $vBaseline)" }
  bounce_after_rebound_elytra = if ($null -ne $vElytra -and [math]::Abs($vElytra - 0.45) -lt 0.001) { 'PASS' } else { "FAIL (got $vElytra, want 0.45)" }
  bounce_after_rebound_boots = if ($null -ne $vBoots -and [math]::Abs($vBoots - 0.45) -lt 0.001) { 'PASS' } elseif ($null -ne $vBoots -and $vBoots -eq 0) { 'EXPECTED_NO_EFFECT (rebound slots=chest/elytra)' } else { "PASS? (got $vBoots)" }
  bounce_attribute_base_set = if ($null -ne $vBase -and [math]::Abs($vBase - 1.25) -lt 0.001) { 'PASS' } else { "FAIL (got $vBase)" }
  lodestone_teleportation_maximum_range_is_attribute = if ($lodestone -match '(?i)Unknown|Incorrect argument|Can''t find|No attribute') { 'NOT_AN_ATTRIBUTE' } elseif ($lodestone -match '[0-9]') { 'PASS_AS_ATTRIBUTE' } else { "UNKNOWN ($lodestone)" }
}

$out = [ordered]@{
  timestamp = (Get-Date).ToString('s')
  verdicts = $verdicts
  results = $results
}
$jsonPath = Join-Path $PSScriptRoot 'smoke_bounce_attr_results.json'
$out | ConvertTo-Json -Depth 6 | Set-Content -Path $jsonPath -Encoding UTF8
Write-Host ''
Write-Host '=== VERDICTS ==='
$verdicts.GetEnumerator() | ForEach-Object { Write-Host ("{0}: {1}" -f $_.Key, $_.Value) }
Write-Host ("Wrote $jsonPath")

$client.Close()

if (-not $NoStop) {
  try {
    $stopClient = Connect-Rcon -HostName $HostName -Port $Port -Password $Password
    Invoke-RconCommand -Client $stopClient -Command '/stop' | Out-Null
    $stopClient.Close()
    Write-Host 'Issued /stop'
  } catch {
    Write-Host "Could not /stop: $_"
  }
}
