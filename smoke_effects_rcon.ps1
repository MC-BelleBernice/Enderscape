# RCON smoke: Enderscape mob effects, damage types, particle, playsound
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

function Classify-Response {
  param([string]$Cmd, [string]$Body, [string]$Kind)

  if ($Body -match "(?i)Unknown (item|block|entity|biome|structure|enchantment|effect|sound|particle|damage type)|Can't find element|There is no such|Invalid (item|block|entity|enchantment|effect|sound|particle)|That (entity|block) type|Incorrect argument for command|No sound|Unable to find") {
    return 'FAIL'
  }

  switch ($Kind) {
    'effect' {
      if ($Body -match '(?i)No player|There are no players|No entity was found|Nothing changed|players online') { return 'PASS' }
      if ($Body -match '(?i)Gave|Applied|Given|Granted') { return 'PASS' }
      if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS' }
    }
    'damage' {
      # "No entity" after a fresh summon means selector miss — do not treat as ID proof
      if ($Body -match '(?i)No entity was found') { return 'FAIL' }
      if ($Body -match '(?i)invulnerable to the given damage type') { return 'PASS' } # type resolved
      if ($Body -match '(?i)No player|There are no players|Nothing changed|players online|Unable to apply') { return 'PASS' }
      if ($Body -match '(?i)Applied|Dealt|damaged') { return 'PASS' }
      if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS' }
    }
    'particle' {
      if ($Body -match '(?i)Displaying|particle') { return 'PASS' }
      if ($Body -match '(?i)No player|There are no players|No entity was found') { return 'PASS' }
      if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS' }
    }
    'sound' {
      if ($Body -match '(?i)Played|Playing') { return 'PASS' }
      if ($Body -match '(?i)No player|There are no players|No entity was found') { return 'PASS' }
      if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS' }
    }
    'setup' {
      if ($Body -match '(?i)Unknown|Incorrect argument') { return 'FAIL' }
      return 'PASS'
    }
  }

  if ($Body -match '(?i)Marked chunk|Given|Summoned|Changed|Successfully|Applied|Played|Displaying') { return 'PASS' }
  if ([string]::IsNullOrWhiteSpace($Body)) { return 'PASS?' }
  return 'PASS?'
}

$commands = @(
  [pscustomobject]@{ Kind = 'setup';   Id = 'forceload'; Cmd = '/forceload add 0 0' },
  [pscustomobject]@{ Kind = 'setup';   Id = 'summon_target'; Cmd = '/summon minecraft:pig 0 80 0 {Tags:["es_smoke"],NoAI:1b,PersistenceRequired:1b,Health:200f,Attributes:[{Name:"minecraft:generic.max_health",Base:200d}]}' },
  # effect probe: voided is NOT a mob effect (voided health is attachment); expect ABSENT_OK
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:voided'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:voided' },
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:stunned'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:stunned 5' },
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:low_gravity'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:low_gravity 5' },
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:void_resistance'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:void_resistance 5' },
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:void_purification'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:void_purification 5' },
  [pscustomobject]@{ Kind = 'effect';  Id = 'enderscape:void_corruption'; Cmd = '/effect give @e[tag=es_smoke,limit=1] enderscape:void_corruption 5' },
  # tiny damage so target survives; proves damage-type registry id
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:void'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:void' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:void_attack'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:void_attack' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:in_void_fire'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:in_void_fire' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:void_campfire'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:void_campfire' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:void_lachryma'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:void_lachryma' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:void_purification'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:void_purification' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:outer_void'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:outer_void' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:stun_attack'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:stun_attack' },
  [pscustomobject]@{ Kind = 'damage';  Id = 'enderscape:stomp'; Cmd = '/damage @e[tag=es_smoke,limit=1] 0.001 enderscape:stomp' },
  [pscustomobject]@{ Kind = 'particle'; Id = 'enderscape:void_stars'; Cmd = '/particle enderscape:void_stars 0 80 0 0 0 0 0 1 force' },
  [pscustomobject]@{ Kind = 'sound';    Id = 'enderscape:ui.rubble_shield.cooldown_over'; Cmd = '/playsound enderscape:ui.rubble_shield.cooldown_over master @a 0 80 0 1 1' }
)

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
foreach ($row in $commands) {
  $cmd = $row.Cmd
  Write-Host ""
  Write-Host ">>> $cmd"
  try {
    $body = Invoke-RconCommand -Client $client -Command $cmd.TrimStart('/')
    Start-Sleep -Milliseconds 250
    $status = Classify-Response -Cmd $cmd -Body $body -Kind $row.Kind
    # Expected-absent id: voided is not a registered mob effect (voided health is attachment)
    if ($row.Id -eq 'enderscape:voided' -and $status -eq 'FAIL') {
      $status = 'ABSENT_OK'
    }
    Write-Host "RCON: $body"
    Write-Host "STATUS: $status"
    $results += [pscustomobject]@{ Id = $row.Id; Kind = $row.Kind; Command = $cmd; Status = $status; Response = $body }
  } catch {
    Write-Host "STATUS: FAIL (exception: $_)"
    $results += [pscustomobject]@{ Id = $row.Id; Kind = $row.Kind; Command = $cmd; Status = 'FAIL'; Response = "$_" }
  }
}

if (-not $NoStop) {
  Write-Host ''
  Write-Host '=== stopping server ==='
  try { Invoke-RconCommand -Client $client -Command 'stop' | Out-Null } catch {}
}
$client.Close()

Write-Host ''
Write-Host '=== SUMMARY ==='
$results | ForEach-Object {
  Write-Host ("{0}`t{1}`t{2}`t{3}" -f $_.Status, $_.Kind, $_.Id, ($_.Response -replace "`r|`n", ' '))
}
$results | ConvertTo-Json -Depth 3 | Set-Content -Path 'smoke_effects_results.json' -Encoding UTF8
$failCount = @($results | Where-Object { $_.Status -eq 'FAIL' }).Count
exit $(if ($failCount -gt 0) { 1 } else { 0 })
