param([string]$Root="$HOME\.lorca\fleet", [int]$Minutes=120, [int]$Interval=30,
      [string]$Log, [string]$Rig='3090', [string]$Remote)
$ErrorActionPreference='Stop'
if (!$Log -or $Remote -notmatch '^/[a-zA-Z0-9_/-]+$') { throw 'Supply Log and Remote' }
[Diagnostics.Process]::GetCurrentProcess().PriorityClass='Idle'
$start=[datetime]::UtcNow
$seen=@{}
$initial=$true
do {
    $tick=[ordered]@{utc=[datetime]::UtcNow.ToString('o'); scanned=0; errors=0}
    try {
        $files=@(Get-ChildItem -LiteralPath "$Root\inbox\chef\new" -File -Filter '*.json')
        if (!$initial) {
            $files+=@(Get-ChildItem -LiteralPath "$Root\inbox\chef\cur" -File -Filter '*.json' |
                Where-Object { $_.CreationTimeUtc -ge $start -or $_.LastWriteTimeUtc -ge $start })
        }
        $fresh=@($files | Sort-Object Name -Unique | Where-Object { !$seen.ContainsKey($_.Name) })
        $tick.scanned=$fresh.Count
        if ($fresh.Count) {
            $rows=@(& "$PSScriptRoot\export.ps1" -Root $Root -Files $fresh)
            if ($rows.Count -ne $fresh.Count+1) {throw 'Export incomplete'}
            $result=$rows | ssh -T -o BatchMode=yes -o ConnectTimeout=8 $Rig "cd $Remote && ERL_CRASH_DUMP=/dev/null timeout 20 taskset -c 2-3 ../otp/bin/erl +S 2:2 -noshell -pa ebin -s shadow start"
            if ($LASTEXITCODE -ne 0) {throw 'Shadow failed'}
            $summary=$result | ConvertFrom-Json
            if ($summary.count -ne $fresh.Count) {throw 'Incomplete response'}
            $tick.result=$summary
            foreach($f in $fresh){$seen[$f.Name]=$true}
        }
    } catch { $tick.errors=1; $tick.line=$_.InvocationInfo.ScriptLineNumber }
    $tick.unique=$seen.Count
    ($tick | ConvertTo-Json -Depth 4 -Compress) | Add-Content -LiteralPath $Log -Encoding ascii
    $initial=$false
    if ([datetime]::UtcNow.AddSeconds($Interval) -gt $start.AddMinutes($Minutes)) {break}
    Start-Sleep -Seconds $Interval
} while ([datetime]::UtcNow -lt $start.AddMinutes($Minutes))
