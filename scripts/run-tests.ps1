$ErrorActionPreference = "Stop"
$projectRoot = Split-Path -Parent $PSScriptRoot
$javaBuild = Join-Path $projectRoot "java-agent\build\test"
$javaMain = Join-Path $projectRoot "java-agent\src\main\java\com\example\financeagent\cli\Main.java"
$javaTest = Join-Path $projectRoot "java-agent\src\test\java\com\example\financeagent\cli\MainSmokeTest.java"
$pythonRoot = Join-Path $projectRoot "python-document-service"
$pythonExe = Join-Path $pythonRoot ".venv\Scripts\python.exe"

New-Item -ItemType Directory -Force $javaBuild | Out-Null
javac -encoding UTF-8 -d $javaBuild $javaMain $javaTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

java -cp $javaBuild com.example.financeagent.cli.MainSmokeTest
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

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
