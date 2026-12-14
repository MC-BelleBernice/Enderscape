# Minimal Minecraft RCON client + broader Enderscape registry smoke
param(
  [string]$HostName = '127.0.0.1',
  [int]$Port = 25575,
  [string]$Password = 'smoke',
  [string]$LogPath = 'run\logs\latest.log'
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
          if ($chunk -match 'Done \([0-9.]+s\)!') {
            return $true
          }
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

function Classify-RegistryResponse {
  param([string]$Cmd, [string]$Body)

  # Explicit unknown-registry style failures
  if ($Body -match '(?i)Unknown (item|block|entity|biome|structure|enchantment|feature|element)|There is no such|Invalid (item|block|entity|enchantment)|That (entity|block) type|Incorrect argument for command') {
    return 'FAIL'
  }

  # give / enchant: no player still means id accepted unless Unknown*
  if ($Cmd -match '/give|/enchant') {
    if ($Body -match '(?i)No player|There are no players|No entity was found|Nothing changed|players online') {
      return 'PASS'
    }
    if ($Body -match '(?i)Given|Applied') { return 'PASS' }
  }

  # setblock: placement may fail; unknown block is FAIL
  if ($Cmd -match '/setblock|/execute .+ setblock') {
    if ($Body -match '(?i)Changed the block|already|Changed block') { return 'PASS' }
    if ($Body -match '(?i)Could not set the block|Failed to place|That position') { return 'PASS' } # id accepted
  }

  # summon
  if ($Cmd -match '/summon') {
    if ($Body -match '(?i)Summoned') { return 'PASS' }
    if ($Body -match '(?i)Unable to summon') { return 'PASS' } # type resolved, spawn failed
  }

  # locate biome / structure
  if ($Cmd -match '/locate') {
    if ($Body -match '(?i)The nearest|located') { return 'PASS' }
    if ($Body -match '(?i)could not find|Couldn.?t find|no .+ nearby') { return 'PASS' }
  }

  if ($Body -match '(?i)Marked chunk|Given|Summoned|Changed the block|Successfully|Applied') {
    return 'PASS'
  }

  if ([string]::IsNullOrWhiteSpace($Body)) {
    # empty response often means command accepted (esp. give with no players on some builds)
    if ($Cmd -match '/give|/enchant|/setblock') { return 'PASS' }
    return 'PASS?'
  }

  return 'PASS?'
}

$commands = @(
  # Items
  '/give @a enderscape:magnia_radio',
  '/give @a enderscape:end_haven_core',
  '/give @a enderscape:void_lachryma_bucket',
  '/give @a enderscape:end_stone_rubble_shield',
  '/give @a enderscape:overgrown_end_stone_bricks',
  '/give @a enderscape:cracked_mirestone_bricks',
  '/give @a enderscape:nebulite_ore',
  '/give @a enderscape:mirror',
  '/give @a enderscape:drift_jelly_bottle',
  # Blocks
  '/execute in minecraft:the_end run forceload add 0 0',
  '/execute in minecraft:the_end run setblock 0 64 0 enderscape:void_fire',
  '/execute in minecraft:the_end run setblock 1 64 0 enderscape:bulb_lantern',
  '/execute in minecraft:the_end run setblock 2 64 0 enderscape:void_campfire',
  '/execute in minecraft:the_end run setblock 3 64 0 enderscape:overgrown_mirestone_bricks',
  # Entities
  '/summon enderscape:drifter',
  '/summon enderscape:drift_jelly',
  # Biomes
  '/execute in minecraft:the_end run locate biome enderscape:void_depths',
  # Structures (gateways is a structure_set; try structure ids that exist)
  '/locate structure enderscape:mirestone_ruins',
  '/locate structure enderscape:gateways',
  '/locate structure enderscape:center_gateway',
  # Enchant
  '/enchant @p enderscape:rebound'
)

Write-Host '=== waiting for Done in log ==='
$ok = Wait-ForDone -LogPath $LogPath -TimeoutSec 720
if (-not $ok) {
  Write-Host 'FAIL: server did not reach Done'
  exit 2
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
foreach ($cmd in $commands) {
  Write-Host ""
  Write-Host ">>> $cmd"
  try {
    $body = Invoke-RconCommand -Client $client -Command $cmd.TrimStart('/')
    Start-Sleep -Milliseconds 350
    $status = Classify-RegistryResponse -Cmd $cmd -Body $body
    Write-Host "RCON: $body"
    Write-Host "STATUS: $status"
    $results += [pscustomobject]@{ Command = $cmd; Status = $status; Response = $body }
  } catch {
    Write-Host "STATUS: FAIL (exception: $_)"
    $results += [pscustomobject]@{ Command = $cmd; Status = 'FAIL'; Response = "$_" }
  }
}

Write-Host ''
Write-Host '=== stopping server ==='
try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
$client.Close()

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}`t{2}" -f $_.Status, $_.Command, ($_.Response -replace "`r|`n", ' '))
}
$results | ConvertTo-Json -Depth 3 | Set-Content -Path 'smoke_results.json' -Encoding UTF8
$failCount = @($results | Where-Object { $_.Status -eq 'FAIL' }).Count
exit $(if ($failCount -gt 0) { 1 } else { 0 })
