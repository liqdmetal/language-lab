param([string]$Root = "$HOME\.lorca\fleet", [IO.FileInfo[]]$Files)
$ErrorActionPreference = "Stop"
$lanes = (Get-Content -LiteralPath "$Root\lane-routing.json" -Raw -Encoding UTF8 | ConvertFrom-Json).lanes
$patterns = @($lanes | ForEach-Object {
    '\b(?:' + (($_.match | ForEach-Object { [regex]::Escape($_).Replace('\ ',' ') }) -join '|') + ')\b'
})
$terms = @($lanes.match | Sort-Object Length -Descending)
$mask = [regex]::new('\b(?:' + (($terms | ForEach-Object { [regex]::Escape($_) }) -join '|') + ')\b', 'IgnoreCase,CultureInvariant')
function Protect-Field([string]$Value) {
    $buf = [Text.StringBuilder]::new(($Value -replace '\w','x' -replace '[^x]',' '))
    foreach($hit in $mask.Matches($Value)) {
        if($hit.Value -cmatch '^[a-zA-Z0-9 -]+$') {
            [void]$buf.Remove($hit.Index,$hit.Length).Insert($hit.Index,$hit.Value)
        }
    }
    $buf.ToString()
}
@{patterns=$patterns} | ConvertTo-Json -Compress
$i = 0
if (!$PSBoundParameters.ContainsKey("Files")) { $Files = Get-ChildItem -LiteralPath "$Root\inbox\chef\cur" -Filter '*.json' -File | Sort-Object Name }
foreach($file in $Files) {
    $mail = Get-Content -LiteralPath $file.FullName -Raw -Encoding UTF8 | ConvertFrom-Json
    $original = "$($mail.task_id) $($mail.body)"
    $lane = 0
    foreach($p in $patterns) {
        if ($original -match $p) { break }
        $lane++
    }
    $i++
    @{expected=$lane; item=@{id="m$i"; task_id=(Protect-Field $mail.task_id); body=(Protect-Field $mail.body)}} | ConvertTo-Json -Compress
}
