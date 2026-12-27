#requires -Version 5.1
<#
.SYNOPSIS
Observe a local Exilecraft multiplayer test. Does not launch, stop or modify the game.
.DESCRIPTION
Start before using Play in Exilecraft. The default root is the official Windows launcher's
managed instances directory. For Prism, specify that launcher's instances folder.
Only measurements, timings, build hashes, and counters go to a new local CSV.
The process command line is matched in memory only. Game log lines are never copied.
#>
[CmdletBinding()]
param(
    [string]$Instances,
    [string]$OutputDirectory = (Get-Location).Path,
    [ValidateRange(1, 120)][int]$Minutes = 25,
    [ValidateRange(1, 30)][int]$IntervalSeconds = 3
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Read-ManagedGame([string]$Root) {
    $mark = Join-Path $Root '.exilecraft-active'
    $digest = (Get-Content -LiteralPath $mark -Raw).Trim()
    if ($digest -cnotmatch '^[a-f0-9]{64}$') { throw 'Invalid active Exilecraft build.' }
    $folder = Join-Path $Root ('Exilecraft-' + $digest.Substring(0, 12))
    $release = Get-Content -LiteralPath (Join-Path $folder '.exilecraft-release.json') -Raw | ConvertFrom-Json
    if ($digest -cne $release.sha256) { throw 'The Exilecraft build and receipt disagree.' }
    $index = Join-Path $folder '.content.json'
    if ((Test-Path -LiteralPath $index) -and (Get-FileHash -LiteralPath $index -Algorithm SHA256).Hash -ne $digest) {
        throw 'The managed pack index does not match the selected version.'
    }
    $dir = (Get-Item -Force -LiteralPath (Join-Path $folder '.minecraft')).FullName
    [pscustomobject]@{ Build = $digest; Game = $dir; Log = Join-Path $dir 'logs/latest.log' }
}

function Test-GameDirectory([string]$Arguments, [string]$Game) {
    # Only match an exact --gameDir argument, including a path containing spaces.
    $path = [regex]::Escape($Game.Replace('/','\').TrimEnd('\'))
    return $Arguments.Replace('/','\') -match ('(?:^|\s)"?--gameDir"?(?:\s+|=)(?:"' + $path + '\\?"|' + $path + '\\?)(?=\s|$)')
}

function Read-LaunchFlags([string]$Arguments) {
    # Keep only the last unambiguous explicit cap and the requested preset. No raw arguments leave the matcher.
    $heap = $null
    $low = $false
    foreach ($flag in [regex]::Matches($Arguments, '(?:^|\s)"?-Xmx([0-9]{1,14})([gGmMkK]?)"?(?=\s|$)')) {
        $value = [double]$flag.Groups[1].Value
        $heap = switch ($flag.Groups[2].Value) {
            'G' { $value * 1024 }
            'M' { $value }
            'K' { $value / 1024 }
            default { $value / 1MB }
        }
    }
    foreach ($flag in [regex]::Matches($Arguments, '(?:^|\s)"?-Dexilecraft\.compact=([^"\s]+)"?(?=\s|$)')) {
        $low = ($flag.Groups[1].Value -eq 'true')
    }
    [pscustomobject]@{ HeapLimitMiB=$heap; CompactRequested=$low }
}

function Find-Client([string]$Game) {
    $clients = @(Get-CimInstance -ClassName Win32_Process -Filter "Name='javaw.exe' OR Name='java.exe'" -Property ProcessId,CommandLine |
        Where-Object { Test-GameDirectory $_.CommandLine $Game } | ForEach-Object {
            $proc = Get-Process -Id $_.ProcessId -ErrorAction SilentlyContinue
            if ($proc) { [pscustomobject]@{ Process=$proc; Flags=(Read-LaunchFlags $_.CommandLine) } }
        })
    if ($clients.Count -gt 1) { throw 'More than one Java process uses this Exilecraft installation.' }
    if ($clients.Count -eq 1) { return $clients[0] }
}

function Read-Events([hashtable]$State, [string]$Log, [datetime]$Started) {
    if (!(Test-Path -LiteralPath $Log -PathType Leaf)) { return }
    $item = Get-Item -LiteralPath $Log
    if ($item.LastWriteTimeUtc -lt $Started) { return }
    if ($item.Length -lt $State.Offset) { $State.Offset = 0 }
    if ($item.Length -eq $State.Offset) { return }
    $file = $null
    $reader = $null
    try {
        $file = [IO.File]::Open($Log, 'Open', 'Read', [IO.FileShare]::ReadWrite -bor [IO.FileShare]::Delete)
        # Wait for the current write to finish instead of losing a split marker at the end.
        if ($file.Length -eq 0) { return }
        $file.Position = $file.Length - 1
        if ($file.ReadByte() -ne 10) { return }
        $file.Position = $State.Offset
        $reader = [IO.StreamReader]::new($file)
        while ($null -ne ($line = $reader.ReadLine())) {
            if ($line -match 'OutOfMemoryError|Packet too large|This crash report has been saved to|Unable to get the slotType from slotReference') {
                $State.ErrorSeen = $true
            }
            if ($line -match 'Graphics: compact multiplayer on ') { $State.CompactObserved = $true }
            if ($line -match 'ModernFix/.*Game took .+ seconds to start') { $State.Phase = 'title' }
            if ($line -match 'ConnectScreen/.*Connecting to ') {
                $State.Phase = 'connecting'
                $State.Attempts++
                $State.Player = $false
                $State.InGame = $false
            }
            if ($line -match 'Client on ClientOnly mode disconnect|Client disconnected with reason') {
                $State.Phase = 'menu'
            }
            if ($State.Phase -eq 'connecting') {
                if ($line -match 'Received client damage model attachment sync, holderType=net.minecraft.client.player.LocalPlayer') {
                    $State.Player = $true
                }
                if ($line -match 'ModernFix/.*Time from main menu to in-game was ') { $State.InGame = $true }
                if ($State.Player -and $State.InGame) { $State.Phase = 'world'; $State.Entries++ }
            }
        }
        $State.Offset = $file.Position
    } catch [IO.IOException] {
        # The client can rotate its log between the check and the open.
    } finally {
        if ($null -ne $reader) { $reader.Dispose() }
        if ($null -ne $file) { $file.Dispose() }
    }
}

function Read-GpuMemory([int]$ProcessId) {
    # WDDM counters are optional, and are separate from the Java working set.
    try {
        $prefix = "pid_${ProcessId}_"
        $rows = @(Get-CimInstance -ClassName Win32_PerfFormattedData_GPUPerformanceCounters_GPUProcessMemory -Filter "Name LIKE '$prefix%'" |
            Where-Object { $_.Name.StartsWith($prefix) })
        if ($rows.Count -eq 0) { return }
        $dedicated = ($rows | Measure-Object -Property DedicatedUsage -Sum).Sum
        $shared = ($rows | Measure-Object -Property SharedUsage -Sum).Sum
        [pscustomobject]@{ Dedicated = [math]::Round($dedicated / 1MB); Shared = [math]::Round($shared / 1MB) }
    } catch { return }
}

function Watch-Client {
    if ($env:OS -ne 'Windows_NT') { throw 'This watcher requires Windows.' }
    $root = $Instances
    if (!$root) { $root = Join-Path $env:APPDATA '.minecraft\exilecraft' }
    $build = Read-ManagedGame $root
    $os = Get-CimInstance -ClassName Win32_OperatingSystem -Property TotalVisibleMemorySize
    $total = [math]::Round($os.TotalVisibleMemorySize / 1024)
    $file = Join-Path $OutputDirectory ('exilecraft-' + [guid]::NewGuid().ToString('N') + '.csv')
    $clock = [Diagnostics.Stopwatch]::StartNew()
    $client = $null
    Write-Host 'Waiting for the active game. Use Exilecraft to start it.'
    while (!$client -and $clock.Elapsed.TotalMinutes -lt 12) {
        $client = Find-Client $build.Game
        if ($client -and (Read-ManagedGame $root).Build -cne $build.Build) {
            throw 'The active Exilecraft installation changed. Restart the check.'
        }
        if (!$client) { Start-Sleep -Seconds 2 }
    }
    if (!$client) { throw 'No matching client appeared in 12 minutes.' }
    $flags = $client.Flags
    $client = $client.Process
    $clock.Restart()
    $state = @{ Phase='loading'; CompactObserved=$false; Offset=0L; Attempts=0; Entries=0; ErrorSeen=$false; Player=$false; InGame=$false }
    $since = $client.StartTime.ToUniversalTime()
    Write-Host "Recording local measurements in $file"
    while ($clock.Elapsed.TotalMinutes -lt $Minutes) {
        $client.Refresh()
        if ($client.HasExited) { break }
        Read-Events $state $build.Log $since
        $mem = Get-CimInstance -ClassName Win32_PerfFormattedData_PerfOS_Memory -Property AvailableMBytes,PagesInputPersec,CommittedBytes,CommitLimit
        $gpu = Read-GpuMemory $client.Id
        if ($client.HasExited) { break }
        [pscustomobject]@{
            BuildSHA256=$build.Build
            ElapsedSeconds=[math]::Round($clock.Elapsed.TotalSeconds,1)
            Phase=$state.Phase
            Attempts=$state.Attempts
            WorldEntries=$state.Entries
            ErrorSeen=$state.ErrorSeen
            HeapLimitMiB=$flags.HeapLimitMiB
            CompactRequested=$flags.CompactRequested
            CompactObserved=$state.CompactObserved
            SystemMiB=$total
            AvailableMiB=$mem.AvailableMBytes
            SystemCommitMiB=[math]::Round($mem.CommittedBytes / 1MB)
            SystemCommitLimitMiB=[math]::Round($mem.CommitLimit / 1MB)
            PagesInputPerSec=$mem.PagesInputPersec
            WorkingSetMiB=[math]::Round($client.WorkingSet64 / 1MB)
            PeakWorkingSetMiB=[math]::Round($client.PeakWorkingSet64 / 1MB)
            PrivateCommitMiB=[math]::Round($client.PrivateMemorySize64 / 1MB)
            GpuDedicatedMiB=if ($gpu) {$gpu.Dedicated}
            GpuSharedMiB=if ($gpu) {$gpu.Shared}
        } | Export-Csv -LiteralPath $file -Append -NoTypeInformation -Encoding UTF8
        Start-Sleep -Seconds $IntervalSeconds
    }
    Read-Events $state $build.Log $since
    Write-Host ('Observed {0} connection attempts, {1} world entries, error marker {2}.' -f $state.Attempts,$state.Entries,$state.ErrorSeen)
}

if ($MyInvocation.InvocationName -ne '.') { Watch-Client }
