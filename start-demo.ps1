$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$backend = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'
$jar = Join-Path $backend 'target\backend-0.0.1-SNAPSHOT.jar'
$localState = Join-Path $env:LOCALAPPDATA 'ShramShield'
$logs = Join-Path $localState 'logs'
$processFile = Join-Path $localState 'demo-processes.json'
$started = @()

function Get-ListeningProcess([int]$Port) {
    @(Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Get-JavaVersionOutput([string]$JavaPath) {
    $versionFile = Join-Path $env:TEMP ('shramshield-java-version-' + [guid]::NewGuid().ToString('N') + '.txt')
    try {
        $process = Start-Process -FilePath $JavaPath -ArgumentList '-version' -Wait -PassThru -RedirectStandardError $versionFile
        $output = Get-Content $versionFile -Raw
        if ($process.ExitCode -ne 0) { throw "Java version check failed for $JavaPath." }
        return $output
    } finally {
        Remove-Item $versionFile -Force -ErrorAction SilentlyContinue
    }
}

function Stop-StartedProcesses {
    foreach ($process in $started) {
        if (-not $process.HasExited) {
            Stop-Process -Id $process.Id -ErrorAction SilentlyContinue
        }
    }
}

try {
    if (-not (Test-Path (Join-Path $backend 'pom.xml')) -or -not (Test-Path (Join-Path $frontend 'package.json'))) {
        throw 'Run this script from the ShramShield repository root.'
    }

    foreach ($port in @(8081, 8082, 5173)) {
        $listeners = Get-ListeningProcess $port
        if ($listeners.Count -gt 0) {
            $owners = ($listeners | ForEach-Object { $_.OwningProcess } | Sort-Object -Unique) -join ', '
            throw "Port $port is already in use by PID(s) $owners. No existing process was stopped."
        }
    }

    $correttoCandidates = @()
    if ($env:LOCALAPPDATA) {
        $correttoCandidates += Get-ChildItem (Join-Path $env:LOCALAPPDATA 'ShramShield\Corretto21\extracted') -Filter java.exe -Recurse -ErrorAction SilentlyContinue |
            Where-Object { $_.Directory.Name -eq 'bin' -and $_.FullName -match 'jdk21' }
    }
    $correttoCandidates += Get-ChildItem 'C:\Program Files\Amazon Corretto' -Filter java.exe -Recurse -ErrorAction SilentlyContinue |
        Where-Object { $_.Directory.Name -eq 'bin' -and $_.FullName -match 'jdk-?21' }

    $javaExe = $null
    foreach ($candidate in $correttoCandidates) {
        $versionOutput = Get-JavaVersionOutput $candidate.FullName
        if ($versionOutput -match 'Corretto-21') {
            $javaExe = $candidate.FullName
            Write-Host "Using Amazon Corretto 21: $javaExe"
            break
        }
    }
    if (-not $javaExe) {
        $javaCommand = Get-Command java -ErrorAction SilentlyContinue
        if (-not $javaCommand) { throw 'Java 21 is required. Install a JDK 21 or Amazon Corretto 21.' }
        $versionOutput = Get-JavaVersionOutput $javaCommand.Source
        if ($versionOutput -notmatch 'version "21|version 21') {
            throw "Java 21 is required. Detected runtime: $versionOutput"
        }
        $javaExe = $javaCommand.Source
        Write-Host "Using Java 21: $javaExe (Amazon Corretto was not found)"
    }

    $node = Get-Command node -ErrorAction SilentlyContinue
    $npm = Get-Command npm.cmd -ErrorAction SilentlyContinue
    if (-not $node -or -not $npm) { throw 'Node.js and npm are required to run the frontend.' }
    Write-Host "Using Node.js $(& $node.Source --version)"

    $javaHome = Split-Path (Split-Path $javaExe -Parent) -Parent
    $previousJavaHome = $env:JAVA_HOME
    $previousPath = $env:PATH
    $env:JAVA_HOME = $javaHome
    $env:PATH = (Join-Path $javaHome 'bin') + ';' + $previousPath
    try {
        if (-not (Test-Path $jar) -or
            (Get-ChildItem (Join-Path $backend 'src') -Recurse -File | Where-Object { $_.LastWriteTimeUtc -gt (Get-Item $jar).LastWriteTimeUtc } | Select-Object -First 1)) {
            Write-Host 'Building the backend with the Maven Wrapper...'
            Push-Location $backend
            try {
                & .\mvnw.cmd package -DskipTests
                if ($LASTEXITCODE -ne 0) { throw "Backend build failed with exit code $LASTEXITCODE." }
            } finally {
                Pop-Location
            }
        }

        if (-not (Test-Path (Join-Path $frontend 'node_modules\vite\bin\vite.js'))) {
            Write-Host 'Installing frontend dependencies from package-lock.json...'
            Push-Location $frontend
            try {
                & $npm.Source ci
                if ($LASTEXITCODE -ne 0) { throw "npm ci failed with exit code $LASTEXITCODE." }
            } finally {
                Pop-Location
            }
        }
    } finally {
        $env:JAVA_HOME = $previousJavaHome
        $env:PATH = $previousPath
    }

    New-Item -ItemType Directory -Force -Path $logs, $localState | Out-Null
    $backendOut = Join-Path $logs 'backend.stdout.log'
    $backendErr = Join-Path $logs 'backend.stderr.log'
    $javaArguments = @(
        '-Xms128m', '-Xmx512m', '-jar', "`"$jar`"",
        '--spring.profiles.active=demo',
        '--shramshield.demo.shared=true',
        '--shramshield.demo.fresh=true'
    )
    $backendProcess = Start-Process -FilePath $javaExe -ArgumentList $javaArguments -WorkingDirectory $backend `
        -RedirectStandardOutput $backendOut -RedirectStandardError $backendErr -PassThru
    $started += $backendProcess

    $ready = $false
    $deadline = (Get-Date).AddSeconds(90)
    while ((Get-Date) -lt $deadline) {
        if ($backendProcess.HasExited) { throw "Backend exited early. See $backendOut and $backendErr." }
        try {
            $health = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/actuator/health' -TimeoutSec 3
            if ($health.status -eq 'UP') { $ready = $true; break }
        } catch { Start-Sleep -Seconds 2 }
    }
    if (-not $ready) { throw "Backend readiness timed out. See $backendOut and $backendErr." }

    $workerImpact = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/api/v1/me/impact?programId=P001&periodId=DEC2026' -TimeoutSec 10
    $reviewerQueue = Invoke-RestMethod -Uri 'http://127.0.0.1:8082/api/v1/reviewer/requests?periodId=DEC2026&limit=1' -TimeoutSec 10
    if ($workerImpact.estimatedLossPaise -ne 1200000 -or $reviewerQueue.items -eq $null) {
        throw 'Worker and coordinator demo API checks returned unexpected data.'
    }

    $nodeOut = Join-Path $logs 'frontend.stdout.log'
    $nodeErr = Join-Path $logs 'frontend.stderr.log'
    $vite = Join-Path $frontend 'node_modules\vite\bin\vite.js'
    $frontendProcess = Start-Process -FilePath $node.Source -ArgumentList @("`"$vite`"", '--host', '127.0.0.1') `
        -WorkingDirectory $frontend -RedirectStandardOutput $nodeOut -RedirectStandardError $nodeErr -PassThru
    $started += $frontendProcess

    $ready = $false
    $frontendCheckError = $null
    $deadline = (Get-Date).AddSeconds(45)
    while ((Get-Date) -lt $deadline) {
        if ($frontendProcess.HasExited) { throw "Frontend exited early. See $nodeOut and $nodeErr." }
        try {
            $page = Invoke-WebRequest -Uri 'http://127.0.0.1:5173/' -TimeoutSec 3 -UseBasicParsing
            if ($page.StatusCode -eq 200) { $ready = $true; break }
        } catch {
            $frontendCheckError = $_.Exception.Message
            Start-Sleep -Seconds 1
        }
    }
    if (-not $ready) { throw "Frontend readiness timed out ($frontendCheckError). See $nodeOut and $nodeErr." }

    $records = foreach ($process in $started) {
        [pscustomobject]@{
            processId = $process.Id
            startTimeUtcTicks = $process.StartTime.ToUniversalTime().Ticks
            executablePath = if ($process.Id -eq $backendProcess.Id) { $javaExe } else { $node.Source }
            expectedCommand = if ($process.Id -eq $backendProcess.Id) { [System.IO.Path]::GetFileName($jar) } else { 'vite\bin\vite.js' }
        }
    }
    @{ processes = @($records) } | ConvertTo-Json -Depth 4 | Set-Content -Path $processFile -Encoding UTF8

    Write-Host ''
    Write-Host 'ShramShield demo is ready.'
    Write-Host 'Worker and coordinator APIs: http://127.0.0.1:8081 and http://127.0.0.1:8082'
    Write-Host 'Frontend: http://127.0.0.1:5173'
    Write-Host "Logs: $logs"
    Start-Process 'http://127.0.0.1:5173'
} catch {
    Stop-StartedProcesses
    Write-Error $_
    foreach ($log in @('backend.stderr.log', 'frontend.stderr.log')) {
        $logPath = Join-Path $logs $log
        if (Test-Path $logPath) {
            Get-Content $logPath -Tail 30 -ErrorAction SilentlyContinue
        }
    }
    exit 1
}
