#requires -Version 5.1
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$measure = Join-Path $PSScriptRoot 'Measure-Exilecraft.ps1'
$file = Join-Path ([IO.Path]::GetTempPath()) ('test-' + [guid]::NewGuid().ToString('N') + '.csv')
function Assert-Test([bool]$Condition,[string]$Name) {
    if (!$Condition) { throw "Failed $Name" }
}
function New-Sample($Time,$Phase,$Attempts,$Entries,$Work,$Free) {
    [pscustomobject]@{
        Session=('a'*32); BuildSHA256=('1'*64); Phase=$Phase; ElapsedSeconds=$Time
        PublicServer=($Attempts -gt 0); Attempts=$Attempts; WorldEntries=$Entries
        ErrorSeen=$false; HeapLimitMiB=4096; CompactRequested=$true; CompactObserved=($Time -gt 0)
        SystemMiB=8075; AvailableMiB=$Free; SystemCommitMiB=(9000-$Free); SystemCommitLimitMiB=14500
        PagesInputPerSec=12; WorkingSetMiB=$Work; PeakWorkingSetMiB=6490; PrivateCommitMiB=6100
        GpuDedicatedMiB=$null; GpuSharedMiB=$null
    }
}
function Invoke-Test($Data) {
    $Data | Export-Csv -LiteralPath $file -NoTypeInformation -Encoding UTF8
    & $measure -Path $file -AsObject
}
function Assert-Refused($Data,$Reason) {
    $refused = $false
    try { $null = Invoke-Test $Data } catch {
        if ($_.Exception.Message -notmatch $Reason) { throw }
        $refused = $true
    }
    Assert-Test $refused $Reason
}
try {
    $run = @(
        New-Sample 0 loading 0 0 4100 2230
        New-Sample 3 title 0 0 5200 1500
        New-Sample 6 connecting 1 0 5400 1310
        New-Sample 9 menu 1 0 5300 1420
        New-Sample 12 connecting 2 0 6225 702
        for ($i=0; $i -lt 22; $i++) { New-Sample (15+3*$i) world 2 1 (5500+$i) (950-$i) }
        New-Sample 81 menu 2 1 5210 1265
        New-Sample 84 connecting 3 1 6490 637
        for ($i=0; $i -lt 101; $i++) { New-Sample (87+3*$i) world 3 2 (5850+$i) (1030-$i) }
        New-Sample 390 end 3 2 $null $null
    )
    $run[0].ElapsedSeconds = '0,125'
    $run[5].GpuDedicatedMiB=2048; $run[5].GpuSharedMiB=512
    $run[6].GpuDedicatedMiB=3072; $run[6].GpuSharedMiB=0
    $run[7].PagesInputPerSec=970
    $run[8].SystemCommitLimitMiB=11200
    $report = Invoke-Test $run
    Assert-Test ($report.Intervals.Count -eq 9 -and $report.PublicVisitsWith60s -eq 2) 'separate intervals'
    Assert-Test ($report.Attempts -eq 3 -and $report.WorldEntries -eq 2 -and $report.PublicRevisitsWith300s -eq 1) 'retry and revisit'
    Assert-Test ($report.HasSessionMarker -and $report.HasEndMarker -and !$report.ErrorSeen) 'complete capture'
    Assert-Test ($report.CompactRequested -and $report.CompactObserved -and $report.HeapLimitMiB -eq 4096 -and $report.SystemMiB -eq 8075) 'mode'
    Assert-Test ($report.Intervals[0].FirstSeconds -eq 0.125) 'decimal comma'
    $first = $report.Intervals[5]
    $last = $report.Intervals[-1]
    Assert-Test ($first.WorkingSetMedianMiB -eq 5510.5 -and $last.WorkingSetMedianMiB -eq 5900) 'even and odd medians'
    Assert-Test ($first.WorkingSetMaxMiB -eq 5521 -and $first.PrivateCommitMaxMiB -eq 6100 -and $report.ProcessPeakWorkingSetMiB -eq 6490) 'sampled vs lifetime peaks'
    Assert-Test ($first.AvailableMinMiB -eq 929 -and $first.CommitHeadroomMinMiB -eq 3147 -and $first.SystemCommitMaxMiB -eq 8071) 'same-sample commit and RAM'
    Assert-Test ($first.PagesInputPerSecMedian -eq 12 -and $first.PagesInputPerSecMax -eq 970) 'page input'
    Assert-Test ($first.GpuSamples -eq 2 -and $first.GpuDedicatedMaxMiB -eq 3072 -and $first.GpuSharedMaxMiB -eq 512) 'GPU usage'
    Assert-Test ($last.Samples -eq 101 -and $last.SpanSeconds -eq 300 -and $null -eq $last.GpuSharedMaxMiB) 'end excluded and GPU unavailable'
    $json = & $measure -Path $file
    Assert-Test ($json -notmatch 'test-|\.csv|aaaaaaa' -and ($json | ConvertFrom-Json).Intervals.Count -eq 9) 'private JSON'
    Assert-Test ($null -eq $report.ObservedHeapMiB -and $null -eq $report.HeapMatchesRequest) 'no inferred heap'
    $actual = $run | Select-Object *,@{N='ObservedHeapMiB';E={if ($_.WorldEntries -gt 0) { 4096 }}},
        @{N='ObservedProcessors';E={if ($_.WorldEntries -gt 0) { 4 }}},
        @{N='InitialPixels';E={if ($_.WorldEntries -gt 0) { 1639680 }}}
    $cap = Invoke-Test $actual
    Assert-Test ($cap.ObservedHeapMiB -eq 4096 -and $cap.HeapMatchesRequest -and $cap.InitialPixels -eq 1639680 -and $cap.ObservedProcessors -eq 4) 'actual hardware'
    Assert-Test ($null -eq $cap.Within6GB -and $null -eq $cap.ProcessPeakWorkingSetBytes) 'no inference from rounded values'
    # A one-byte excess is invisible in rounded MiB. The process lifetime peak can precede sampling.
    $exactRun = $actual | Select-Object *,@{N='GamePid';E={'456'}},@{N='WorkingSetBytes';E={if ($_.Phase -ne 'end') {5800000000L}}},
        @{N='PeakWorkingSetBytes';E={if ($_.Phase -ne 'end') {6000000000L}}}
    $exactRun | Where-Object Phase -ne end | ForEach-Object {
        $_.WorkingSetMiB = [math]::Round($_.WorkingSetBytes / 1MB)
        $_.PeakWorkingSetMiB = [math]::Round($_.PeakWorkingSetBytes / 1MB)
    }
    $exactReport = Invoke-Test $exactRun
    Assert-Test ($null -eq $exactReport.Adaptive) 'older clients have no adaptive evidence'
    $adaptive = $exactRun | Select-Object *,@{N='AdaptiveV1';E={''}},@{N='UnixMillis';E={2000000000000L}}
    $adaptive[1].AdaptiveV1='1 1999999999970 TIGHT -1 186 0 0 0 1 0 0 -1'
    $adaptive[2].AdaptiveV1='3 1999999999999 NORMAL -1 0 0 0 0 0 0 0 -1'
    $observedRun = Invoke-Test $adaptive
    Assert-Test ($observedRun.Adaptive.MissingSequences -eq 1 -and $observedRun.Adaptive.ResourceActionSamples -eq 0) 'missing interval and no false release credit'
    Assert-Test ($null -eq $observedRun.Adaptive.MinFreeMiB -and $null -eq $observedRun.Adaptive.WorstWindowP99Ms) 'unknown free RAM and frames'
    $adaptive[2].AdaptiveV1=$adaptive[1].AdaptiveV1
    Assert-Refused $adaptive 'Invalid adaptive sequence'
    $adaptive[2].AdaptiveV1='broken'
    Assert-Refused $adaptive 'Invalid adaptive sample'
    Assert-Test ($exactReport.Within6GB -and $exactReport.Within6GiB -and $exactReport.ObservedOver6GBBytes -eq 0) 'inclusive decimal threshold'
    Assert-Test ($exactReport.Intervals[-1].WorkingSetMaxBytes -eq 5800000000L -and $exactReport.Intervals[0].WorkingSetMedianBytes -eq 5800000000L) 'sampled bytes'
    $exactRun[-2].PeakWorkingSetBytes = 6000000001L
    $over = Invoke-Test $exactRun
    Assert-Test ($false -eq $over.Within6GB -and $over.Within6GiB -and $over.ObservedOver6GBBytes -eq 1) 'one byte over decimal budget'
    $exactRun[-2].PeakWorkingSetBytes = 6GB + 1
    $exactRun[-2].PeakWorkingSetMiB = 6144
    $over = Invoke-Test $exactRun
    Assert-Test ($false -eq $over.Within6GiB -and $over.ProcessPeakWorkingSetBytes -eq (6GB+1)) 'one byte over binary budget'
    $truncated = Invoke-Test $exactRun[0..25]
    Assert-Test ($null -eq $truncated.Within6GB) 'no threshold verdict on truncation'
    $exactRun[-1].GamePid = '888'
    Assert-Refused $exactRun 'Process changed'
    $exactRun[-1].GamePid = '456'
    $exactRun[10].PeakWorkingSetBytes = 5999999999L
    Assert-Refused $exactRun 'Invalid working set peak'
    $exactRun[10].PeakWorkingSetBytes = 6000000000L
    $exactRun[10].WorkingSetMiB = 100
    Assert-Refused $exactRun 'disagree with MiB'
    $actual[12].ObservedHeapMiB = 6144
    Assert-Refused $actual 'Changed client counter'
    $actual[12].ObservedHeapMiB = 4096
    $actual | ForEach-Object { $_.HeapLimitMiB = 6144 }
    $cap = Invoke-Test $actual
    Assert-Test ($false -eq $cap.HeapMatchesRequest -and $cap.ObservedHeapMiB -eq 4096) 'requested and effective cap differ'
    $actual[0..($actual.Count - 2)] | ForEach-Object {
        $_.ObservedHeapMiB=$null; $_.ObservedProcessors=$null; $_.InitialPixels=$null
    }
    Assert-Test ((Invoke-Test $actual).ObservedHeapMiB -eq 4096) 'end-only marker'
    $actual[-1].InitialPixels = $null
    Assert-Refused $actual 'Incomplete client counters'
    $unverified = $run | Select-Object *
    $unverified | Where-Object { $_.WorldEntries -eq 2 } | ForEach-Object {
        $_.WorldEntries=1
        if ($_.Phase -eq 'world') { $_.Phase='unverified' }
    }
    $limited = Invoke-Test $unverified
    Assert-Test ($limited.PublicVisitsWith60s -eq 1 -and !$limited.PublicRevisitsWith300s -and $limited.Intervals[-1].Phase -eq 'unverified') 'missing player marker'
    $partial = Invoke-Test $run[0..30]
    Assert-Test (!$partial.HasEndMarker -and $partial.PublicVisitsWith60s -eq 1) 'partial second visit'
    $spaced = Invoke-Test ($run[0..5] + $run[26..($run.Length-1)])
    Assert-Test ($spaced.PublicVisitsWith60s -eq 1 -and $spaced.Intervals[5].LongestGapSeconds -eq 63) 'sparse coverage'
    $run[-1].ErrorSeen = $true
    Assert-Test (Invoke-Test $run).ErrorSeen 'marker on exit'
    $run[-1].ErrorSeen = $false
    $legacy = Invoke-Test ($run[0..($run.Length-2)] | Select-Object * -ExcludeProperty Session,PublicServer)
    Assert-Test (!$legacy.HasSessionMarker -and !$legacy.HasEndMarker -and !$legacy.PublicVisitsWith60s -and $legacy.WorldEntries -eq 2) 'legacy coverage unknown'
    $run[4..27] | ForEach-Object { $_.PublicServer = $false }
    $foreign = Invoke-Test $run
    Assert-Test ($foreign.PublicVisitsWith60s -eq 1 -and !$foreign.PublicRevisitsWith300s) 'foreign visit excluded'
    foreach ($pair in @(
        @('Session',('b'*32),'Mixed sessions'), @('BuildSHA256',('c'*64),'Mixed sessions'),
        @('ElapsedSeconds','NaN','invalid counter'), @('ElapsedSeconds',600,'Invalid time'),
        @('Phase','unknown','Unknown phase'), @('WorkingSetMiB','','invalid counter'),
        @('GpuSharedMiB','12','Incomplete GPU'), @('CompactRequested','False','settings'),
        @('PublicServer','True','Server changed'), @('ErrorSeen','0','invalid flag')
    )) {
        $field = $pair[0]
        $saved = $run[12].$field
        $run[12].$field = $pair[1]
        Assert-Refused $run $pair[2]
        $run[12].$field = $saved
    }
    Write-Host 'PASS per-visit counters, paging, coverage, retries, partial captures, final error, legacy format and identity checks'
} finally {
    if (Test-Path -LiteralPath $file) { Remove-Item -LiteralPath $file -Force }
}
