$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$javaBuild = Join-Path $projectRoot "java-agent\build\test"
$javaSourceRoot = Join-Path $projectRoot "java-agent\src"
$pythonRoot = Join-Path $projectRoot "python-document-service"
$pythonExe = Join-Path $pythonRoot ".venv\Scripts\python.exe"

$javaSources = Get-ChildItem -Recurse $javaSourceRoot -Filter "*.java" | ForEach-Object FullName
$javaTests = @(
    "com.example.financeagent.cli.MainSmokeTest",
    "com.example.financeagent.domain.FieldNormalizerTest",
    "com.example.financeagent.domain.RecordKeyTest",
    "com.example.financeagent.domain.DomainRecordTest",
    "com.example.financeagent.domain.ReconciliationMatcherTest",
    "com.example.financeagent.application.FinanceReconciliationAgentTest",
    "com.example.financeagent.application.DocumentServiceClientTest",
    "com.example.financeagent.application.DocumentJsonDecoderTest",
    "com.example.financeagent.report.ReconciliationReportWriterTest"
)

New-Item -ItemType Directory -Force $javaBuild | Out-Null
javac --add-modules jdk.httpserver -encoding UTF-8 -d $javaBuild $javaSources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

foreach ($testClass in $javaTests) {
    java --add-modules jdk.httpserver -cp $javaBuild $testClass
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

if (-not (Test-Path $pythonExe)) {
    throw "未找到 Python 虚拟环境，请先在 python-document-service 下创建 .venv 并安装测试依赖。"
}

Push-Location $pythonRoot
try {
    & $pythonExe -m pytest -q
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
finally {
    Pop-Location
}
