#requires -Version 5.1
<#
.SYNOPSIS
Summarize one local Watch-Exilecraft CSV. No access to the game or the network.
.DESCRIPTION
Reports sampled working set, private commit, system headroom and GPU counters
for each phase of one client session. A long sample gap disqualifies an interval
from the timed counts. A counted visit still requires on-screen confirmation.
CSV files from an older watcher have no session, end or public-server markers.
#>
[CmdletBinding()]
param(
    [Parameter(Mandatory,Position=0)][string]$Path,
    [ValidateRange(1,120)][int]$MaxGapSeconds = 10,
    [switch]$AsObject,
    [switch]$Timeline
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Read-Number([string]$Text) {
    # Export-Csv in a different locale can use a decimal comma in a quoted cell.
    if ($Text -cnotmatch '^[0-9]{1,16}([,.][0-9]{1,14})?$') { throw 'Missing or invalid counter.' }
    return [double]::Parse($Text.Replace(',','.'), [cultureinfo]::InvariantCulture)
}

function Read-Bool([string]$Text) {
    if ($Text -notin 'True','False') { throw 'Missing or invalid flag.' }
    return ($Text -eq 'True')
}

function Get-Middle([double[]]$Values) {
    [array]::Sort($Values)
    $n = $Values.Length
    return ($Values[($n -shr 1)] + $Values[(($n-1) -shr 1)]) / 2
}

function Read-PositiveInteger([string]$Text) {
    if ($Text -cnotmatch '^[1-9][0-9]{0,15}$') { throw 'Invalid byte counter or process ID.' }
    return [long]$Text
}

function Read-Adaptive($Row) {
    if (!$Row.AdaptiveV1) { return }
    if (!$exact) { throw 'Missing adaptive process identity.' }
    foreach ($packet in ($Row.AdaptiveV1 -split '\|')) {
        if ($packet -cnotmatch '^([1-9][0-9]{0,9}) ([0-9]{13}) (NORMAL|WATCH|TIGHT|CRITICAL) (-1|[0-9]{1,9})(?: [0-9]{1,15}){6} (0|4) (-1|[0-9]{1,3})$') {
            throw 'Invalid adaptive sample.'
        }
        $v = $packet.Split(' ')
        $seq = [long]$v[0]
        $at = [long]$v[1]
        if ($seq -le $tracking.Sequence -or $at -lt $tracking.Time -or $at -gt [long]$Row.UnixMillis -or [int]$v[11] -gt 250) {
            throw 'Invalid adaptive sequence, time or frame reading.'
        }
        $gap = $seq - $tracking.Sequence - 1
        $tracking.Sequence = $seq
        $tracking.Time = $at
        [pscustomobject]@{
            Sequence=$seq; UnixMillis=$at; Level=$v[2]; Missed=$gap
            FreeMiB=if ($v[3] -ne '-1') { [long]$v[3] }
            GcMs=[long]$v[4]; LayerClosedBytes=[long]$v[5]; SpareDeletedBytes=[long]$v[6]
            MeshPayloadReductionBytes=[long]$v[7]; UploadLimits=[long]$v[8]; ParticleLimits=[long]$v[9]
            ViewCap=[int]$v[10]; P99Ms=if ($v[11] -ne '-1') { [int]$v[11] }
            PollLagMs=([long]$Row.UnixMillis - $at)
            PollPhase=$Row.Phase; PollUnixMillis=[long]$Row.UnixMillis
            WorkingSetMiB=if ($Row.Phase -ne 'end') { Read-Number $Row.WorkingSetMiB }
            AvailableMiB=if ($Row.Phase -ne 'end') { Read-Number $Row.AvailableMiB }
            PagesInputPerSec=if ($Row.Phase -ne 'end') { Read-Number $Row.PagesInputPerSec }
            GpuDedicatedMiB=if ($Row.Phase -ne 'end' -and $Row.GpuDedicatedMiB) { Read-Number $Row.GpuDedicatedMiB }
            GpuSharedMiB=if ($Row.Phase -ne 'end' -and $Row.GpuSharedMiB) { Read-Number $Row.GpuSharedMiB }
        }
    }
}

function Measure-Adaptive($Events) {
    if (!$Events.Count) { return }
    $frames = @($Events | Where-Object { $null -ne $_.P99Ms })
    $free = @($Events | Where-Object { $null -ne $_.FreeMiB })
    $pressure = @($Events | Where-Object Level -ne NORMAL)
    $actions = @($Events | Where-Object { $_.LayerClosedBytes -or $_.SpareDeletedBytes -or $_.MeshPayloadReductionBytes })
    [pscustomobject]@{
        Samples=$Events.Count
        MissingSequences=($Events | Measure-Object Missed -Sum).Sum
        MaxPollLagMs=($Events | Measure-Object PollLagMs -Maximum).Maximum
        PressureSamples=$pressure.Count
        CriticalSamples=@($Events | Where-Object Level -eq CRITICAL).Count
        ResourceActionSamples=$actions.Count
        LayerClosedBytes=($Events | Measure-Object LayerClosedBytes -Sum).Sum
        SpareDeletedBytes=($Events | Measure-Object SpareDeletedBytes -Sum).Sum
        MeshPayloadReductionBytes=($Events | Measure-Object MeshPayloadReductionBytes -Sum).Sum
        UploadLimits=($Events | Measure-Object UploadLimits -Sum).Sum
        ParticleLimits=($Events | Measure-Object ParticleLimits -Sum).Sum
        ViewCapSamples=@($Events | Where-Object ViewCap -eq 4).Count
        MinFreeMiB=if ($free.Count) { ($free | Measure-Object FreeMiB -Minimum).Minimum }
        MaxGcMs=($Events | Measure-Object GcMs -Maximum).Maximum
        FrameWindows=$frames.Count
        WorstWindowP99Ms=if ($frames.Count) { ($frames | Measure-Object P99Ms -Maximum).Maximum }
    }
}

function Measure-Interval($Group) {
    $first = $Group[0]
    $span = [math]::Round($Group[-1].Time - $first.Time,3)
    $gap = 0.0
    for ($i=1; $i -lt $Group.Count; $i++) {
        $gap = [math]::Max($gap, ($Group[$i].Time - $Group[$i-1].Time))
    }
    $gap = [math]::Round($gap,3)
    $gpu = @($Group | Where-Object { $null -ne $_.Dedicated })
    [pscustomobject]@{
        Phase = $first.Phase
        Adaptive = Measure-Adaptive @($Group | ForEach-Object { $_.Adaptive })
        Attempt = $first.Attempt
        Visit = if ($first.Phase -eq 'world') { $first.Entries }
        PublicServer = $first.Public
        Samples = $Group.Count
        FirstSeconds = $first.Time
        SpanSeconds = $span
        LongestGapSeconds = $gap
        WorkingSetMedianBytes = if ($exact) { Get-Middle $Group.Bytes }
        WorkingSetMaxBytes = if ($exact) { ($Group.Bytes | Measure-Object -Maximum).Maximum }
        WorkingSetMedianMiB = Get-Middle $Group.Working
        WorkingSetMaxMiB = ($Group.Working | Measure-Object -Maximum).Maximum
        PrivateCommitMaxMiB = ($Group.Private | Measure-Object -Maximum).Maximum
        AvailableMinMiB = ($Group.Available | Measure-Object -Minimum).Minimum
        SystemCommitMaxMiB = ($Group.Commit | Measure-Object -Maximum).Maximum
        CommitHeadroomMinMiB = ($Group.Headroom | Measure-Object -Minimum).Minimum
        PagesInputPerSecMedian = Get-Middle $Group.PageIn
        PagesInputPerSecMax = ($Group.PageIn | Measure-Object -Maximum).Maximum
        GpuSamples = $gpu.Count
        GpuDedicatedMaxMiB = if ($gpu.Count) { ($gpu.Dedicated | Measure-Object -Maximum).Maximum }
        GpuSharedMaxMiB = if ($gpu.Count) { ($gpu.Shared | Measure-Object -Maximum).Maximum }
    }
}

$rows = @(Import-Csv -LiteralPath $Path)
if (!$rows.Count) { throw 'No measurements.' }
$first = $rows[0]
$names = $first.PSObject.Properties.Name
$tagged = $names -contains 'Session'
$exact = $names -contains 'WorkingSetBytes'
if ($exact -ne ($names -contains 'PeakWorkingSetBytes')) { throw 'Incomplete byte counters.' }
$peakBytes = $null
if ($exact) {
    if (!$tagged -or $names -notcontains 'GamePid') { throw 'Missing byte counter identity.' }
    $gameId = Read-PositiveInteger $first.GamePid
}
if ($tagged -ne ($names -contains 'PublicServer')) { throw 'Incomplete identity columns.' }
if ($first.BuildSHA256 -cnotmatch '^[a-f0-9]{64}$' -or ($tagged -and $first.Session -cnotmatch '^[a-f0-9]{32}$')) {
    throw 'Invalid build or session identity.'
}
$hardware = @('ObservedHeapMiB','ObservedProcessors','InitialPixels')
$present = @($hardware | Where-Object { $names -contains $_ })
if ($present.Count -and $present.Count -ne $hardware.Count) { throw 'Incomplete client counters.' }
$observed = @{}
$limit = if ($first.HeapLimitMiB) { Read-Number $first.HeapLimitMiB }
$requested = Read-Bool $first.CompactRequested
$total = Read-Number $first.SystemMiB
if ($total -le 0) { throw 'Missing Windows-visible RAM.' }
$samples = [Collections.Generic.List[object]]::new()
$intervals = [Collections.Generic.List[object]]::new()
$seen = $false
$errorSeen = $false
$ended = $false
$entries = $attempts = 0
$when = -1
$peak = 0.0
$previous = ''
$tracking = @{ Sequence=0L; Time=0L }
$events = [Collections.Generic.List[object]]::new()
$transitions = [Collections.Generic.List[object]]::new()
$previousLevel = ''
$lastWorldAttempt = $lastWorldEntry = 0
foreach ($row in $rows) {
    if ($ended -or ($tagged -and $row.Session -cne $first.Session) -or $row.BuildSHA256 -cne $first.BuildSHA256 -or
        $row.HeapLimitMiB -cne $first.HeapLimitMiB -or $row.SystemMiB -cne $first.SystemMiB -or
        (Read-Bool $row.CompactRequested) -ne $requested) { throw 'Mixed sessions, builds or settings.' }
    if ($row.Phase -cnotin 'loading','title','connecting','unverified','world','menu','stopping','end') { throw 'Unknown phase.' }
    $t = Read-Number $row.ElapsedSeconds
    $a = Read-Number $row.Attempts
    $e = Read-Number $row.WorldEntries
    if ($t -lt $when -or ($t -eq $when -and $row.Phase -ne 'end') -or $a -lt $attempts -or
        $e -lt $entries -or $a -lt $e -or $a % 1 -or $e % 1) { throw 'Invalid time or connection sequence.' }
    $public = if ($tagged -and $a -gt 0) { Read-Bool $row.PublicServer }
    if ($a -gt 0 -and $a -eq $attempts -and $public -ne $wasPublic) { throw 'Server changed within one attempt.' }
    $wasPublic = $public
    $when = $t
    $entries = $e
    $attempts = $a
    $seen = (Read-Bool $row.CompactObserved) -or $seen
    $errorSeen = (Read-Bool $row.ErrorSeen) -or $errorSeen
    foreach ($key in $present) {
        if (!$row.$key) {
            if ($observed.ContainsKey($key)) { throw 'Missing client counter.' }
            continue
        }
        $counter = Read-Number $row.$key
        if (!$seen -or $counter % 1 -or ($observed.ContainsKey($key) -and $observed[$key] -ne $counter)) {
            throw 'Changed client counter.'
        }
        $observed[$key] = $counter
    }
    if ($observed.Count -and $observed.Count -ne $hardware.Count) { throw 'Incomplete client counters.' }
    $bytes = $null
    if ($exact) {
        if ((Read-PositiveInteger $row.GamePid) -ne $gameId) { throw 'Process changed within one session.' }
        if ($row.Phase -eq 'end') {
            if ($row.WorkingSetBytes -or $row.PeakWorkingSetBytes) { throw 'Unexpected final byte counters.' }
        } else {
            $bytes = Read-PositiveInteger $row.WorkingSetBytes
            $high = Read-PositiveInteger $row.PeakWorkingSetBytes
            if ($bytes -gt $high -or $high -lt $peakBytes) { throw 'Invalid working set peak.' }
            if ([math]::Round($bytes / 1MB) -ne (Read-Number $row.WorkingSetMiB) -or
                [math]::Round($high / 1MB) -ne (Read-Number $row.PeakWorkingSetMiB)) {
                throw 'Byte counters disagree with MiB.'
            }
            $peakBytes = $high
        }
    }
    $batch = @(if ($names -contains 'AdaptiveV1') { Read-Adaptive $row })
    foreach ($event in $batch) {
        $events.Add($event)
        if ($event.Level -ne $previousLevel) {
            $transitions.Add([pscustomobject]@{
                UnixMillis=$event.UnixMillis; Level=$event.Level; FreeMiB=$event.FreeMiB; GcMs=$event.GcMs
                PollPhase=$row.Phase; PollLagMs=$event.PollLagMs
                WorkingSetMiB=$event.WorkingSetMiB; PagesInputPerSec=$event.PagesInputPerSec
            })
            $previousLevel = $event.Level
        }
    }
    if ($row.Phase -eq 'end') {
        if (!$tagged -or $row.WorkingSetMiB) { throw 'Unexpected end marker.' }
        $ended = $true
        continue
    }
    $key = "$($row.Phase)-$a-$e"
    if ($key -ne $previous) {
        if ($samples.Count) { $intervals.Add((Measure-Interval $samples)); $samples.Clear() }
        if ($row.Phase -eq 'world') {
            if ($e -le $lastWorldEntry -or $a -le $lastWorldAttempt) { throw 'Invalid world sequence.' }
            $lastWorldEntry = $e
            $lastWorldAttempt = $a
        }
        $previous = $key
    }
    $commit = Read-Number $row.SystemCommitMiB
    $peak = [math]::Max($peak, (Read-Number $row.PeakWorkingSetMiB))
    if ([bool]$row.GpuDedicatedMiB -ne [bool]$row.GpuSharedMiB) { throw 'Incomplete GPU counters.' }
    $samples.Add([pscustomobject]@{
        Phase=$row.Phase; Attempt=$a; Entries=$e; Public=$public; Time=$t
        Bytes=$bytes
        Adaptive=$batch
        Working=Read-Number $row.WorkingSetMiB
        Private=Read-Number $row.PrivateCommitMiB
        Available=Read-Number $row.AvailableMiB
        Commit=$commit
        Headroom=(Read-Number $row.SystemCommitLimitMiB) - $commit
        PageIn=Read-Number $row.PagesInputPerSec
        Dedicated=if ($row.GpuDedicatedMiB) { Read-Number $row.GpuDedicatedMiB }
        Shared=if ($row.GpuSharedMiB) { Read-Number $row.GpuSharedMiB }
    })
}
if (!$samples.Count) { throw 'No usable measurements.' }
$intervals.Add((Measure-Interval $samples))
$measured = @($intervals | Where-Object {
    $_.Phase -eq 'world' -and $_.PublicServer -and $_.SpanSeconds -ge 60 -and $_.LongestGapSeconds -le $MaxGapSeconds
})
$report = [pscustomobject]@{
    BuildSHA256 = $first.BuildSHA256
    HasSessionMarker = $tagged
    HasEndMarker = $ended
    SystemMiB = $total
    HeapLimitMiB = $limit
    ObservedHeapMiB = $observed['ObservedHeapMiB']
    ObservedProcessors = $observed['ObservedProcessors']
    InitialPixels = $observed['InitialPixels']
    HeapMatchesRequest = if ($limit -and $observed['ObservedHeapMiB']) { $limit -eq $observed['ObservedHeapMiB'] }
    CompactRequested = $requested
    CompactObserved = $seen
    ErrorSeen = $errorSeen
    Attempts = $attempts
    WorldEntries = $entries
    MaxGapSeconds = $MaxGapSeconds
    PublicVisitsWith60s = $measured.Count
    PublicRevisitsWith300s = @($measured | Select-Object -Skip 1 | Where-Object { $_.SpanSeconds -ge 300 }).Count
    ProcessPeakWorkingSetMiB = $peak
    ProcessPeakWorkingSetBytes = $peakBytes
    # Only a clean, complete observation can be within budget. Keep overruns visible even on failure.
    ObservedOver6GBBytes = if ($exact) { [math]::Max([long]0, ($peakBytes - 6000000000L)) }
    Within6GB = if ($exact -and $ended -and !$errorSeen) { $peakBytes -le 6000000000L }
    Within6GiB = if ($exact -and $ended -and !$errorSeen) { $peakBytes -le 6GB }
    Adaptive = Measure-Adaptive $events
    PressureTransitions = $transitions.ToArray()
    Intervals = $intervals.ToArray()
}
if ($Timeline) { $report | Add-Member -NotePropertyName AdaptiveTimeline -NotePropertyValue ($events.ToArray()) }
if ($AsObject) { $report } else { $report | ConvertTo-Json -Depth 4 }
