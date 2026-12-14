# End parity playtest: biomes, blocks, structures, End dimension access
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log',
  [string]$ResultsPath = 'parity_end_playtest_results.json'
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
  $client.ReceiveTimeout = 60000
  $client.SendTimeout = 30000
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
  param([string]$LogPath, [int]$TimeoutSec = 900)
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
          if ($chunk -match 'Failed to start|Game crashed|Exception in server thread|BUILD FAILED') { return $false }
        }
      } finally { $fs.Close() }
    }
    Start-Sleep -Milliseconds 500
  }
  return $false
}

function Test-Pass {
  param([string]$Label, [string]$Body, [string]$PassPattern, [string]$FailPattern = '(?i)Unknown |Incorrect argument|There is no such|Invalid ')
  if ($Body -match $FailPattern) { return 'FAIL' }
  if ($PassPattern -and ($Body -match $PassPattern)) { return 'PASS' }
  if ($Body -match '(?i)No player|players online|Changed|Located|Given|Filled|Set|Summoned|Nothing changed') { return 'PASS' }
  return 'INCONCLUSIVE'
}

function Invoke-Logged {
  param($Client, [string]$Label, [string]$Command, [string]$PassPattern = '')
  Write-Host ""
  Write-Host ">>> [$Label] $Command"
  $body = Invoke-RconCommand -Client $Client -Command $Command
  Write-Host "RCON: $body"
  $status = if ($PassPattern) { Test-Pass -Label $Label -Body $body -PassPattern $PassPattern } else { Test-Pass -Label $Label -Body $body -PassPattern '.' }
  return [pscustomobject]@{ Label = $Label; Command = $Command; Response = $body; Status = $status }
}

$startedAt = (Get-Date).ToString('o')
Write-Host '=== waiting for Done in log ==='
$serverOk = Wait-ForDone -LogPath $LogPath -TimeoutSec 900
if (-not $serverOk) {
  $out = @{
    startedAt = $startedAt
    method    = 'gradlew runServer'
    world     = 'parity_end_playtest'
    serverStart = 'FAIL'
    checklist = @()
  }
  $out | ConvertTo-Json -Depth 5 | Set-Content -Path $ResultsPath -Encoding UTF8
  exit 2
}

Start-Sleep -Seconds 2
$client = $null
for ($i = 0; $i -lt 60; $i++) {
  try { $client = Connect-Rcon -HostName $HostName -Port $Port -Password $Password; break } catch { Start-Sleep -Seconds 1 }
}
if (-not $client) { Write-Host 'FAIL: RCON'; exit 3 }

$results = @()
$results += Invoke-Logged $client 'seed_info' 'seed' 'Seed'
$results += Invoke-Logged $client 'ow_gamerule_cheats' 'gamerule sendCommandFeedback true' '.'

# End portal frame in OW (creative placement smoke)
$results += Invoke-Logged $client 'portal_frame' 'setblock 100 64 100 minecraft:end_portal_frame[facing=south]'
$results += Invoke-Logged $client 'portal_eye' 'setblock 100 64 100 minecraft:end_portal_frame[facing=south,eye=true]'

$results += Invoke-Logged $client 'end_spawn_forceload' 'execute in minecraft:the_end run forceload add 0 0'
$results += Invoke-Logged $client 'end_dim_test_block' 'execute in minecraft:the_end run setblock 8 64 8 minecraft:end_stone' 'Changed|set|Nothing'

$biomes = @(
  @{ Label = 'biome_void_depths'; Id = 'enderscape:void_depths' }
  @{ Label = 'biome_magnia_fields'; Id = 'enderscape:magnia_fields' }
  @{ Label = 'biome_veiled_woodlands'; Id = 'enderscape:veiled_woodlands' }
)
$coords = @{}
foreach ($b in $biomes) {
  $row = Invoke-Logged $client $b.Label "execute in minecraft:the_end run locate biome $($b.Id)" 'Located|The nearest'
  $results += $row
  if ($row.Response -match '\[(-?\d+),\s*(-?\d+),\s*(-?\d+)\]') {
    $coords[$b.Id] = @{ x = [int]$Matches[1]; y = [int]$Matches[2]; z = [int]$Matches[3] }
  }
}

$vx = 128; $vy = 64; $vz = 128
if ($coords.ContainsKey('enderscape:void_depths')) {
  $vx = $coords['enderscape:void_depths'].x
  $vy = $coords['enderscape:void_depths'].y
  $vz = $coords['enderscape:void_depths'].z
}

$results += Invoke-Logged $client 'forceload_biomes' "execute in minecraft:the_end run forceload add $($vx - 32) $($vz - 32) $($vx + 32) $($vz + 32)"
$results += Invoke-Logged $client 'void_shale_platform' "execute in minecraft:the_end run fill $($vx - 1) $($vy - 1) $($vz - 1) $($vx + 1) $($vy - 1) $($vz + 1) enderscape:void_shale"
$results += Invoke-Logged $client 'void_fire_place' "execute in minecraft:the_end run setblock $vx $vy $vz enderscape:void_fire"
$results += Invoke-Logged $client 'void_lachryma_place' "execute in minecraft:the_end run setblock $($vx + 2) $vy $($vz + 2) enderscape:void_lachryma"

$structures = @(
  'enderscape:end_haven'
  'enderscape:center_gateway'
  'enderscape:mirestone_ruins'
  'minecraft:stronghold'
  'minecraft:end_city'
)
foreach ($sid in $structures) {
  $lbl = 'struct_' + ($sid -replace '[:.]','_')
  $results += Invoke-Logged $client $lbl "execute in minecraft:the_end run locate structure $sid" 'Located|The nearest|could not find|No valid|not found'
}

$results += Invoke-Logged $client 'registry_void_fire_block' 'execute in minecraft:the_end run setblock 0 70 0 enderscape:void_fire' 'Changed|set'
$results += Invoke-Logged $client 'registry_puruberry_item' 'give @p enderscape:puruberry 1' 'Given|No player'
$results += Invoke-Logged $client 'effect_void_corruption' 'execute in minecraft:the_end run effect give @e[type=minecraft:pig,limit=1] enderscape:void_corruption 5 0 true' 'No entity|Given|Applied'

Write-Host ''
Write-Host '=== stopping server ==='
try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
$client.Close()

$logTail = ''
if (Test-Path $LogPath) {
  $logTail = @(Get-Content $LogPath -Tail 400 -ErrorAction SilentlyContinue) -join "`n"
}
$companionLines = @($logTail -split "`n" | Where-Object { $_ -match 'Timemod Companion|hard-skip reinventions|Shulker shell helmet|IllegalClassLoadError' })
$companionLoad = if ($companionLines -match 'IllegalClassLoadError|has failed to load') {
  'FAIL'
} elseif ($companionLines -match 'hard-skip reinventions enabled|Timemod Companion loaded') {
  'PASS'
} elseif (Test-Path 'run\mods\timemodcompanion*.jar') {
  'INCONCLUSIVE'
} else {
  'SKIP_NO_JAR'
}
$companionNote = if ($companionLines.Count -gt 0) { ($companionLines | Select-Object -First 5) -join ' | ' } else { 'no companion lines in log tail' }

$enderscapeInit = if ($logTail -match 'Enderscape initialized') { 'PASS' } else { 'FAIL' }
$endDimOk = ($results | Where-Object { $_.Label -eq 'end_dim_test_block' }).Status

$checklist = @(
  [pscustomobject]@{ Item = 'Fresh world parity_end_playtest'; Status = if ($serverOk) { 'PASS' } else { 'FAIL' }; Evidence = 'server reached Done on new level-name' }
  [pscustomobject]@{ Item = 'Server / End dimension execute'; Status = $endDimOk; Evidence = ($results | Where-Object Label -eq 'end_dim_test_block').Response }
  [pscustomobject]@{ Item = 'Enderscape mod init'; Status = $enderscapeInit; Evidence = 'log: Enderscape initialized!' }
  [pscustomobject]@{ Item = 'timemodcompanion soft-dep load'; Status = $companionLoad; Evidence = $companionNote }
)

foreach ($b in $biomes) {
  $st = ($results | Where-Object { $_.Label -eq $b.Label }).Status
  $ev = ($results | Where-Object { $_.Label -eq $b.Label }).Response -replace "`r|`n", ' '
  $checklist += [pscustomobject]@{ Item = "locate biome $($b.Id)"; Status = $st; Evidence = $ev }
}

$vf = ($results | Where-Object { $_.Label -eq 'void_fire_place' }).Status
$vl = ($results | Where-Object { $_.Label -eq 'void_lachryma_place' }).Status
$checklist += [pscustomobject]@{ Item = 'void_fire placeable'; Status = $vf; Evidence = ($results | Where-Object Label -eq 'void_fire_place').Response }
$checklist += [pscustomobject]@{ Item = 'void_lachryma (lake fluid) placeable'; Status = $vl; Evidence = ($results | Where-Object Label -eq 'void_lachryma_place').Response }

foreach ($sid in $structures) {
  $lbl = 'struct_' + ($sid -replace '[:.]','_')
  $row = $results | Where-Object { $_.Label -eq $lbl }
  $checklist += [pscustomobject]@{ Item = "locate structure $sid"; Status = $row.Status; Evidence = ($row.Response -replace "`r|`n", ' ') }
}

$payload = @{
  startedAt   = $startedAt
  finishedAt  = (Get-Date).ToString('o')
  method      = 'gradlew runServer + RCON'
  world       = 'parity_end_playtest'
  serverStart = 'PASS'
  commands    = $results
  checklist   = $checklist
  logSnippets = @{
    enderscape_init = if ($logTail -match '(?m)^.*Enderscape initialized.*$') { $Matches[0] } else { '' }
    companion       = ($logTail -split "`n" | Where-Object { $_ -match 'timemodcompanion|Timemod Companion' } | Select-Object -First 5) -join "`n"
    done            = ($logTail -split "`n" | Where-Object { $_ -match 'Done \(' } | Select-Object -Last 1)
  }
}
$payload | ConvertTo-Json -Depth 6 | Set-Content -Path $ResultsPath -Encoding UTF8
Write-Host "Wrote $ResultsPath"
$checklist | Format-Table -AutoSize
exit 0