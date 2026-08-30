[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new()
$OutputEncoding = [System.Text.UTF8Encoding]::new()
$ErrorActionPreference = "Stop"
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$pythonRoot = Join-Path $projectRoot "python-document-service"
$pythonExe = Join-Path $pythonRoot ".venv\Scripts\python.exe"
$javaSourceRoot = Join-Path $projectRoot "java-agent\src\main\java"
$javaBuild = Join-Path $projectRoot "java-agent\build\e2e"
$reconciliationDir = Join-Path $projectRoot "sample-data\reconciliation"
$quotationDir = Join-Path $projectRoot "sample-data\quotations"
$outputDir = Join-Path $projectRoot ("java-agent\build\e2e-output-" + $PID)
$serverOut = Join-Path $outputDir "document-service.out.log"
$serverErr = Join-Path $outputDir "document-service.err.log"

if (-not (Test-Path $pythonExe)) {
    throw "未找到 Python 虚拟环境：$pythonExe"
}
New-Item -ItemType Directory -Force $javaBuild, $outputDir | Out-Null
$javaSources = Get-ChildItem -Recurse $javaSourceRoot -Filter "*.java" | ForEach-Object FullName
javac -encoding UTF-8 -d $javaBuild $javaSources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
$listener.Start()
$port = ([System.Net.IPEndPoint]$listener.LocalEndpoint).Port
$listener.Stop()

$server = Start-Process -FilePath $pythonExe `
    -ArgumentList @("-m", "uvicorn", "document_service.api:app", "--host", "127.0.0.1", "--port", "$port") `
    -WorkingDirectory $pythonRoot `
    -WindowStyle Hidden `
    -RedirectStandardOutput $serverOut `
    -RedirectStandardError $serverErr `
    -PassThru
try {
    $healthy = $false
    for ($attempt = 0; $attempt -lt 50; $attempt++) {
        if ($server.HasExited) {
            throw "文档服务提前退出，请检查：$serverErr"
        }
        try {
            $health = Invoke-RestMethod -Uri "http://127.0.0.1:$port/health" -TimeoutSec 1
            if ($health.status -eq "ok") {
                $healthy = $true
                break
            }
        } catch {
            Start-Sleep -Milliseconds 200
        }
    }
    if (-not $healthy) {
        throw "文档服务未在规定时间内启动"
    }

    $javaOutput = java -cp $javaBuild com.example.financeagent.cli.Main `
        --reconciliation-dir $reconciliationDir `
        --quotation-dir $quotationDir `
        --output-dir $outputDir `
        --document-service-url "http://127.0.0.1:$port" 2>&1
    $javaExitCode = $LASTEXITCODE
    if ($javaExitCode -ne 0) {
        $javaOutput | Write-Output
        exit $javaExitCode
    }

    foreach ($file in @("reconciliation-report.xlsx", "review-required.xlsx", "audit.jsonl")) {
        $path = Join-Path $outputDir $file
        if (-not (Test-Path $path)) {
            throw "端到端测试缺少输出文件：$path"
        }
    }
    & $pythonExe (Join-Path $PSScriptRoot "verify_outputs.py") $outputDir
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

    $auditLines = Get-Content (Join-Path $outputDir "audit.jsonl")
    if ($auditLines.Count -lt 1) {
        throw "端到端测试没有生成审计事件"
    }
    Write-Output "E2E passed: $outputDir"
}
finally {
    if (-not $server.HasExited) {
        Stop-Process -Id $server.Id
    }
}
