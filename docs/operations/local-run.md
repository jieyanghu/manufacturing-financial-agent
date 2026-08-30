# 本地运行手册

## 1. 环境要求

- Windows 10/11
- Java 21，命令 `java` 和 `javac` 可用
- Python 3.12
- PowerShell 5.1 或 PowerShell 7

## 2. 初始化 Python 文档服务

在项目根目录执行：

```powershell
cd python-document-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -e ".[test]"
cd ..
```

`.venv/` 已被 `.gitignore` 排除，不会提交到仓库。

## 3. 准备业务目录

分别准备两个目录：

- 对账单目录：只放本次需要核验的对账单。
- 报价单目录：放相关供应商的历史报价单，可以是一对多。

当前支持扩展名：`.xlsx`、`.docx`、`.txt`、`.pdf`。

不要把输出目录放在两个输入目录内部，避免后续任务误读输出文件。

## 4. 一键运行

```powershell
.\scripts\run-agent.ps1 `
  -ReconciliationDir "E:\data\reconciliation" `
  -QuotationDir "E:\data\quotations" `
  -OutputDir "E:\data\output"
```

脚本会完成以下操作：

1. 检查目录与本地 Python 环境。
2. 编译 Java 源码。
3. 在随机本地端口启动 FastAPI 文档服务。
4. 运行 Java Agent。
5. 生成报告后关闭本次启动的文档服务。

## 5. 输出文件

- `reconciliation-report.xlsx`：全部核验记录。
- `review-required.xlsx`：除 `MATCHED` 外的待审核记录。
- `audit.jsonl`：按顺序追加的任务、文件解析和结果分类事件。
- `document-service.out.log`：Python 服务标准输出。
- `document-service.err.log`：Python 服务错误输出。

报告中包含对账单价、报价单价、差额、状态、原因、报价来源文件名、完整路径、页码或 Sheet、原始字段和置信度。

## 6. 运行测试

```powershell
.\scripts\run-tests.ps1
& (Resolve-Path '.\tests\e2e\test_price_reconciliation.ps1').Path
```

第一条命令运行 Java 和 Python 测试；第二条命令使用 `sample-data/` 启动真实的 Java/Python 端到端流程。

## 7. 常见状态

- `MATCHED`：单价数值完全一致。
- `PRICE_MISMATCH`：单价不一致。
- `NEED_RECONCILIATION_DATE`：缺少对账日期，需要人工补充。
- `QUOTATION_NOT_FOUND`：没有有效报价。
- `KEY_NOT_MATCHED`：供应商、物料名称和规格无法同时匹配。
- `DUPLICATE_QUOTATION_VERSION`：最新日期存在多个报价版本，需要人工确认。

## 8. 使用真实数据前

先复制少量脱敏文件到临时目录验证。确认字段提取、日期含义、税率口径和价格单位正确后，再逐步扩大供应商范围。原文件目录建议只授予读取权限。
