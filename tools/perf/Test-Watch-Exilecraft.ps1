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
        '[t] Graphics: compact multiplayer on test'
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
    Assert-Test ($state.Attempts -eq 2 -and $state.Entries -eq 1) 'no entry without player sync'
    [IO.File]::AppendAllLines($build.Log, [string[]]@($join[1]))
    Read-Events $state $build.Log $since
    Assert-Test ($state.Entries -eq 2 -and !$state.ErrorSeen) 'reconnect'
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

    # Run one sampling cycle without accessing processes or platform counters.
    [IO.File]::WriteAllLines($build.Log, $join)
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
    function Start-Sleep($Seconds) { $fake.HasExited = $true }
    try {
        $env:OS = 'Windows_NT'
        Watch-Client
        $file = (Get-ChildItem -LiteralPath $temp -Filter '*.csv').FullName
        $row = Import-Csv -LiteralPath $file
        Assert-Test ($row.CompactRequested -eq 'True' -and $row.CompactObserved -eq 'True' -and $row.HeapLimitMiB -eq 4096) 'requested and observed mode'
        Assert-Test ($row.SystemMiB -eq '8192' -and $row.WorkingSetMiB -eq '4096') 'working set and RAM'
        Assert-Test ($row.PeakWorkingSetMiB -eq '5120' -and $row.PrivateCommitMiB -eq '4608') 'peak and commit'
        Assert-Test ($row.GpuDedicatedMiB -eq '2048' -and $row.GpuSharedMiB -eq '128') 'GPU isolation'
        Assert-Test ($row.WorldEntries -eq '1' -and $row.Phase -eq 'world') 'world markers'
        Assert-Test ((Get-Content -LiteralPath $file -Raw) -notmatch 'SECRET_FOR_TEST|example.invalid|accessToken|javaw? ') 'no sensitive fields'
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
