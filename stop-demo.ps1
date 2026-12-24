$ErrorActionPreference = 'Stop'
$processFile = Join-Path $env:LOCALAPPDATA 'ShramShield\demo-processes.json'

if (-not (Test-Path $processFile)) {
    Write-Host 'No ShramShield demo process record was found; no processes were stopped.'
    exit 0
}

$state = Get-Content $processFile -Raw | ConvertFrom-Json
$records = @($state.processes)
foreach ($record in $records) {
    $process = Get-CimInstance Win32_Process -Filter "ProcessId = $($record.processId)" -ErrorAction SilentlyContinue
    if (-not $process) {
        Write-Host "PID $($record.processId) is no longer running."
        continue
    }

    $start = Get-Process -Id $record.processId -ErrorAction SilentlyContinue
    $matchesIdentity = $start -and
        $start.StartTime.ToUniversalTime().Ticks -eq [long]$record.startTimeUtcTicks -and
        $process.ExecutablePath -eq $record.executablePath -and
        $process.CommandLine.Contains([string]$record.expectedCommand)
    if ($matchesIdentity) {
        Stop-Process -Id $record.processId
        Write-Host "Stopped ShramShield demo process PID $($record.processId)."
    } else {
        Write-Warning "PID $($record.processId) no longer matches the recorded demo process; it was not stopped."
    }
}

Remove-Item $processFile -Force
