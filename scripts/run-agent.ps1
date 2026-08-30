param(
    [Parameter(Mandatory = $true)]
    [string]$ReconciliationDir,
    [Parameter(Mandatory = $true)]
    [string]$QuotationDir,
    [Parameter(Mandatory = $true)]
    [string]$OutputDir
)

$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$pythonRoot = Join-Path $projectRoot "python-document-service"
$pythonExe = Join-Path $pythonRoot ".venv\Scripts\python.exe"
$javaSourceRoot = Join-Path $projectRoot "java-agent\src\main\java"
$javaBuild = Join-Path $projectRoot "java-agent\build\app"

if (-not (Test-Path $pythonExe)) {
    throw "未找到 Python 虚拟环境，请先按照 README.md 初始化：$pythonExe"
}
$reconciliationPath = (Resolve-Path -LiteralPath $ReconciliationDir).Path
$quotationPath = (Resolve-Path -LiteralPath $QuotationDir).Path
New-Item -ItemType Directory -Force $OutputDir, $javaBuild | Out-Null
$outputPath = (Resolve-Path -LiteralPath $OutputDir).Path
$serverOut = Join-Path $outputPath "document-service.out.log"
$serverErr = Join-Path $outputPath "document-service.err.log"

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
        throw "文档服务未在规定时间内启动，请检查：$serverErr"
    }

    $javaOutput = java -cp $javaBuild com.example.financeagent.cli.Main `
        --reconciliation-dir $reconciliationPath `
        --quotation-dir $quotationPath `
        --output-dir $outputPath `
        --document-service-url "http://127.0.0.1:$port" 2>&1
    $javaExitCode = $LASTEXITCODE
    if ($javaExitCode -ne 0) {
        $javaOutput | Write-Output
        exit $javaExitCode
    }
    Write-Output "核验完成，输出目录：$outputPath"
}
finally {
    if (-not $server.HasExited) {
        Stop-Process -Id $server.Id
    }
}