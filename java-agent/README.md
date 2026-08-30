# Java Agent

## 环境要求

- Java 21
- Python 3.12
- PowerShell 7 或 Windows PowerShell 5.1

## 初始化 Python 环境

```powershell
cd python-document-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -e ".[test]"
cd ..
```

## 运行全部测试

```powershell
.\scripts\run-tests.ps1
```

## CLI 参数

`Main` 接收以下必填参数：

- `--reconciliation-dir`
- `--quotation-dir`
- `--output-dir`

当前任务只建立可执行骨架；目录扫描与核验流程将在后续任务实现。
