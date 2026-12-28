#requires -Version 5.1
# Synthetic receipts, process metadata and log snippets. No game, network, or CIM required.
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Watch-Exilecraft.ps1')
function Assert-Test([bool]$Pass, [string]$Label) {
    if (!$Pass) { throw ("Failed test " + $Label) }
}
$dir = 'C:\Users\A Player\Games\exilecraft\Exilecraft-123456789abc\.minecraft'
Assert-Test (Test-GameDirectory ('javaw --gameDir "' + $dir + '" --extra') $dir) 'directory with spaces'
Assert-Test (Test-GameDirectory ('javaw --gameDir="' + $dir + '\"') $dir) 'equals form with trailing slash'
Assert-Test (Test-GameDirectory 'java --gameDir D:/Games/.minecraft' 'D:\Games\.minecraft') 'slash direction'
Assert-Test (!(Test-GameDirectory 'java --gameDir D:\Games\.minecraft-2' 'D:\Games\.minecraft')) 'different version'
Assert-Test (!(Test-GameDirectory ('java -Dcache="' + $dir + '"') $dir)) 'unrelated process'

$limits = Read-LaunchFlags 'java -Xmx6G "-Xmx4096M" -Dexilecraft.compact=false -Dexilecraft.compact=true'
Assert-Test ($limits.HeapLimitMiB -eq 4096 -and $limits.CompactRequested) 'last repeated limit and compact flag'
$limits = Read-LaunchFlags 'java -Darg=-Xmx2G -Dother=-Dexilecraft.compact=true'
Assert-Test ($null -eq $limits.HeapLimitMiB -and !$limits.CompactRequested) 'ignore substrings'
$temp = Join-Path ([IO.Path]::GetTempPath()) ('game-memory-' + [guid]::NewGuid().ToString('N'))
try {
    $null = New-Item -ItemType Directory -Path $temp
    $testIndex = Join-Path $temp 'index'
    [IO.File]::WriteAllText($testIndex, '{}')
    $digest = (Get-FileHash -LiteralPath $testIndex -Algorithm SHA256).Hash.ToLowerInvariant()
    $mark = Join-Path $temp '.exilecraft-active'
    [IO.File]::WriteAllText($mark, $digest)
    $root = Join-Path $temp ('Exilecraft-' + $digest.Substring(0,12))
    $logs = Join-Path $root '.minecraft/logs'
    $null = New-Item -ItemType Directory -Path $logs -Force
    $receipt = Join-Path $root '.exilecraft-release.json'
    [IO.File]::WriteAllText($receipt, (@{ sha256=$digest } | ConvertTo-Json))
    $manifest = Join-Path $root '.content.json'
    Copy-Item -LiteralPath $testIndex -Destination $manifest
    $build = Read-ManagedGame $temp
    Assert-Test ($build.Build -ceq $digest) 'matching receipt and content hash'
    $state = @{ Phase='loading'; Offset=0L; Attempts=0; Entries=0; ErrorSeen=$false; Player=$false; InGame=$false }
    $since = [datetime]::UtcNow.AddSeconds(-60)
    $join = @(
        '[t] [ConnectScreen/]: Connecting to example.invalid, 1234'
        '[t] Received client damage model attachment sync, holderType=net.minecraft.client.player.LocalPlayer'
        '[t] [ModernFix/]: Time from main menu to in-game was 24 seconds'
        '[t] [ModernFix/]: Time from main menu to in-game was 24 seconds'
        '[t] Graphics: compact multiplayer on TEST_GPU (TEST_VENDOR), 4 threads, heap 4096 MB, RAM 8192 MB, 1639680 px'
    )
    [IO.File]::WriteAllLines($build.Log, $join)
    Read-Events $state $build.Log ([datetime]::UtcNow.AddMinutes(1))
    Assert-Test ($state.Entries -eq 0) 'skip stale logs'
    Read-Events $state $build.Log $since
    Read-Events $state $build.Log $since
    Assert-Test ($state.Entries -eq 1 -and $state.Phase -eq 'world') 'no repeated entry'
    [IO.File]::AppendAllLines($build.Log, [string[]]@('[t] Client on ClientOnly mode disconnect'))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Phase -eq 'menu') 'disconnect'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($join[0],$join[2]))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Attempts -eq 2 -and $state.Entries -eq 1 -and $state.Phase -eq 'unverified') 'no entry without player sync'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($join[1]))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Entries -eq 2 -and !$state.ErrorSeen) 'reconnect'
    $udp = '[27Dec2026 23:59:59.553] [Netty Client IO #1/INFO] [dev.ryanhcode.sable.Sable/]: Client UDP channel inactive'
    $net = '[27Dec2026 23:59:59.556] [Render thread/INFO] [DragonLib Networking System/]: Shutting down network threads. Please wait...'
    $stop = '[28Dec2026 00:00:00.001] [Render thread/INFO] [ChunkBuilder/]: Stopping worker threads'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($udp,$stop,$net,$stop.Replace('00:00:00','00:00:10')))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Phase -eq 'world') 'standalone UDP, reload and stale teardown'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($udp,$net))
    Read-Events $state $build.Log $since
    [IO.File]::AppendAllLines($build.Log, [string[]]@($stop))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Phase -eq 'menu') 'title after a death, across midnight'
    [IO.File]::WriteAllLines($build.Log, [string[]]@('Packet too large'))
    Read-Events $state $build.Log $since
    Assert-Test $state.ErrorSeen 'rotation and failure marker'
    [IO.File]::AppendAllText($build.Log, $join[0])
    $attempts = $state.Attempts
    Read-Events $state $build.Log $since
    Assert-Test ($state.Attempts -eq $attempts) 'wait while a line is still being written'
    [IO.File]::AppendAllText($build.Log, [Environment]::NewLine)
    Read-Events $state $build.Log $since
    Assert-Test ($state.Attempts -eq ($attempts+1)) 'finish a partial line'

    [IO.File]::AppendAllLines($build.Log, [string[]]@(
        '[t] [System] [CHAT] Client disconnected with reason'
        '[t] [CHAT] [ConnectScreen/]: Connecting to play.mc.iancaltabiano.com'
        '[t] [CHAT] Received client damage model attachment sync, holderType=net.minecraft.client.player.LocalPlayer'
        '[t] [CHAT] [ModernFix/]: Time from main menu to in-game was 1 second'
    ))
    Read-Events $state $build.Log $since
    Assert-Test (!$state.Public -and $state.Attempts -eq ($attempts+1) -and $state.Phase -eq 'connecting') 'ignore chat'
    [IO.File]::AppendAllLines($build.Log, [string[]]@('[t] [Auth Me/]: Adding auth button to the multiplayer screen'))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Phase -eq 'menu') 'cancelled attempt'
    [IO.File]::AppendAllLines($build.Log, [string[]]@('[t] [ConnectScreen/]: Connecting to play.mc.iancaltabiano.com.invalid, 1234'))
    Read-Events $state $build.Log $since
    Assert-Test (!$state.Public) 'similar name is not the public server'
    [IO.File]::AppendAllLines($build.Log, [string[]]@('[t] [ConnectScreen/]: Connecting to play.mc.iancaltabiano.com, 1234'))
    Read-Events $state $build.Log $since
    Assert-Test $state.Public 'public server marker'

    # New Compact marker is independent of graphics Auto, fixed tier and command line.
    $fresh = @{Phase='loading'; CompactObserved=$false; Offset=0L; Attempts=0; Entries=0}
    $runtime = '[28Dec2026 08:11:21.829] [Render thread/INFO] [com.cybersicilian.exile_core.ExileCore/]: Compact runtime 4 threads, heap 4096 MiB, 1639680 px'
    [IO.File]::WriteAllLines($build.Log, [string[]]@(
        '[t] Graphics: Auto picked medium for TEST_GPU (TEST_VENDOR), 4 threads, heap 4096 MB, RAM 8192 MB, 1639680 px'
        ('[CHAT] ' + $runtime)
        $runtime.Replace('ExileCore/', 'Other/')
        $runtime.Replace('4096 MiB', 'unknown')
    ))
    Read-Events $fresh $build.Log $since
    Assert-Test (!$fresh.CompactObserved) 'no false positives from tier, chat, another logger or malformed marker'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($runtime))
    Read-Events $fresh $build.Log $since
    Assert-Test ($fresh.CompactObserved -and $fresh.Heap -eq 4096 -and $fresh.JavaThreads -eq 4 -and $fresh.Pixels -eq 1639680) 'Compact runtime independently observed'

    # Run one sampling cycle without accessing processes or platform counters.
    $stamp = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
    $prefix = '[t] [Exile-FrameWatch/INFO] [com.cybersicilian.exile_core.ExileCore/]: Adaptive v1'
    $watch = "$prefix 12345 1 $stamp WATCH 1800 15 0 0 0 0 0 0 -1"
    $tight = "$prefix 12345 2 $stamp TIGHT 800 12 1000 2000 3000 4 0 0 43"
    [IO.File]::WriteAllLines($build.Log, [string[]]($join + @(
        ('[CHAT] ' + $tight), $tight.Replace('12345 ', '12346 '), $tight.Replace('ExileCore/', 'Other/'),
        $tight.Replace('TIGHT','SECRET_FOR_TEST'), $tight.Replace("2 $stamp", '2 1000000000000'),
        $watch, $watch, $tight
    )))
    $Instances = $temp
    $OutputDirectory = $temp
    $fakeOS = $env:OS
    $fake = [pscustomobject]@{
        Id=12345; HasExited=$false; StartTime=$since; WorkingSet64=4GB
        PeakWorkingSet64=5GB; PrivateMemorySize64=4608MB
    }
    $fake | Add-Member -MemberType ScriptMethod -Name Refresh -Value { }
    function Get-CimInstance($ClassName, $Filter, $Property) {
        switch ($ClassName) {
            'Win32_Process' {
                [pscustomobject]@{ProcessId=12345; CommandLine=('java -Xmx4G -Dexilecraft.compact=true --gameDir "' + $build.Game + '" --accessToken SECRET_FOR_TEST')}
            }
            'Win32_OperatingSystem' { [pscustomobject]@{ TotalVisibleMemorySize=8388608 } }
            'Win32_PerfFormattedData_PerfOS_Memory' {
                [pscustomobject]@{AvailableMBytes=901; PagesInputPersec=10; CommittedBytes=10GB; CommitLimit=18GB}
            }
            'Win32_PerfFormattedData_GPUPerformanceCounters_GPUProcessMemory' {
                [pscustomobject]@{Name='pid_12345_luid_1'; DedicatedUsage=2GB; SharedUsage=128MB}
                [pscustomobject]@{Name='pid_123456_luid_1'; DedicatedUsage=1GB; SharedUsage=64MB}
            }
            default { throw 'Unexpected performance provider' }
        }
    }
    function Get-Process($Id, $ErrorAction) {
        Assert-Test ($Id -eq 12345) 'correct process'
        return $fake
    }
    function Start-Sleep($Seconds) {
        [IO.File]::AppendAllLines($build.Log, [string[]]@('[t] Packet of size beyond maximum 2097151'))
        [IO.File]::AppendAllLines($build.Log, [string[]]@("$prefix 12345 3 $stamp CRITICAL 300 11 0 7 10 1 5 4 -1"))
        $fake.HasExited = $true
    }
    try {
        $env:OS = 'Windows_NT'
        $Summary = $true
        $printed = Watch-Client | ConvertFrom-Json
        Assert-Test ($printed.ErrorSeen -and $printed.ProcessPeakWorkingSetBytes -eq 5GB -and $null -eq $printed.Within6GB) 'automatic summary of failed visit'
        $file = (Get-ChildItem -LiteralPath $temp -Filter '*.csv').FullName
        $rows = @(Import-Csv -LiteralPath $file)
        $row = $rows[0]
        Assert-Test ($rows.Count -eq 2 -and $row.Session -ceq $rows[1].Session) 'one session and one closing marker'
        Assert-Test ($rows[1].Phase -eq 'end' -and !$rows[1].WorkingSetMiB) 'no fake sample on exit'
        Assert-Test ($row.GamePid -eq '12345' -and [long]$row.UnixMillis -gt 0) 'frame recording alignment'
        Assert-Test ([long]$row.WorkingSetBytes -eq 4GB -and [long]$row.PeakWorkingSetBytes -eq 5GB) 'exact working set bytes'
        Assert-Test (!$rows[1].WorkingSetBytes -and !$rows[1].PeakWorkingSetBytes) 'no byte sample on exit'
        Assert-Test ($row.ErrorSeen -eq 'False' -and $rows[1].ErrorSeen -eq 'True') 'late packet error'
        Assert-Test ($row.CompactRequested -eq 'True' -and $row.CompactObserved -eq 'True' -and $row.HeapLimitMiB -eq 4096) 'requested and observed mode'
        Assert-Test ($row.ObservedHeapMiB -eq 4096 -and $row.ObservedProcessors -eq 4 -and $row.InitialPixels -eq 1639680) 'numeric runtime evidence'
        Assert-Test ($rows[1].ObservedHeapMiB -eq 4096) 'retained through end marker'
        Assert-Test ($row.SystemMiB -eq '8192' -and $row.WorkingSetMiB -eq '4096') 'working set and RAM'
        Assert-Test ($row.PeakWorkingSetMiB -eq '5120' -and $row.PrivateCommitMiB -eq '4608') 'peak and commit'
        Assert-Test ($row.GpuDedicatedMiB -eq '2048' -and $row.GpuSharedMiB -eq '128') 'GPU isolation'
        Assert-Test ($row.WorldEntries -eq '1' -and $row.Phase -eq 'world') 'world markers'
        Assert-Test ((Get-Content -LiteralPath $file -Raw) -notmatch 'SECRET_FOR_TEST|TEST_GPU|TEST_VENDOR|example.invalid|accessToken|javaw? ') 'no sensitive fields'
        $report = & (Join-Path $PSScriptRoot 'Measure-Exilecraft.ps1') -Path $file -AsObject
        $adaptiveSummary = $report.Adaptive
        Assert-Test ($adaptiveSummary.Samples -eq 3 -and $adaptiveSummary.MissingSequences -eq 0 -and $adaptiveSummary.MinFreeMiB -eq 300) 'unique matching samples with final flush'
        Assert-Test ($adaptiveSummary.LayerClosedBytes -eq 1000 -and $adaptiveSummary.SpareDeletedBytes -eq 2007 -and $adaptiveSummary.MeshPayloadReductionBytes -eq 3010) 'separate resource counters'
        Assert-Test ($adaptiveSummary.ResourceActionSamples -eq 2 -and $adaptiveSummary.UploadLimits -eq 5 -and $adaptiveSummary.ParticleLimits -eq 5 -and $adaptiveSummary.ViewCapSamples -eq 1) 'actual actions vs pressure'
        Assert-Test ($adaptiveSummary.FrameWindows -eq 1 -and $adaptiveSummary.WorstWindowP99Ms -eq 43 -and $adaptiveSummary.MaxGcMs -eq 15) 'frame and GC windows'
        Assert-Test ($report.Intervals[0].Adaptive.Samples -eq 2 -and $report.PressureTransitions[2].PollPhase -eq 'end') 'no end-only events assigned to world'
        $timeline = (& (Join-Path $PSScriptRoot 'Measure-Exilecraft.ps1') -Path $file -AsObject -Timeline).AdaptiveTimeline
        Assert-Test ($timeline.Count -eq 3 -and $timeline[1].SpareDeletedBytes -eq 2000 -and $timeline[1].WorkingSetMiB -eq 4096 -and
            $timeline[1].GpuSharedMiB -eq 128 -and $null -eq $timeline[2].WorkingSetMiB) 'actions and OS readings with no stale final sample'
        Assert-Test ($report.ErrorSeen -and $report.HasEndMarker -and $report.Intervals.Count -eq 1) 'actual watcher export'
        Assert-Test ($report.Intervals[0].WorkingSetMedianMiB -eq 4096 -and !$report.PublicVisitsWith60s) 'sample survives analysis'
        Write-Host 'PASS simulated Windows memory and GPU counters, matching process and local-only CSV'
    } finally {
        $env:OS = $fakeOS
    }
    [IO.File]::WriteAllText($manifest, 'different')
    $refused = $false
    try { $null = Read-ManagedGame $temp } catch { $refused = $_.Exception.Message.Contains('pack index') }
    Assert-Test $refused 'refuse wrong hash'
    [IO.File]::WriteAllText($receipt, '{"sha256":"other"}')
    $refused = $false
    try { $null = Read-ManagedGame $temp } catch { $refused = $_.Exception.Message.Contains('receipt') }
    Assert-Test $refused 'refuse wrong receipt'
    Write-Host 'PASS managed build, exact game directory, stale logs, two world entries, rotation and failures'
} finally {
    if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Recurse -Force }
}
