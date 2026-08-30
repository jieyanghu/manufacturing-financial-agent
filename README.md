# 制造业财务单价核验 Agent

这是一个本地运行的财务对账 MVP，用于比较对账单与报价单中的物料单价。系统读取两个文件夹，不修改原始文件，并生成可追溯的 Excel 报告和审计日志。

## 当前能力

- 支持 `Excel (.xlsx)`、`Word (.docx)`、文本 (`.txt`) 和文本型 `PDF (.pdf)`。
- 按“供应商名称 + 物料名称 + 规格”生成标准化匹配键。
- 只选择报价日期不晚于对账日期的报价，并取日期最新版本。
- 使用 Java `BigDecimal` 做零容差单价比较。
- 对账日期缺失时返回 `NEED_RECONCILIATION_DATE`，等待人工补充。
- 输出 `reconciliation-report.xlsx`、`review-required.xlsx` 和 `audit.jsonl`。
- 图片型 PDF 已提供 OCR 适配边界、来源位置模型和冲突处理；实际 PaddleOCR 后端需要按运行环境配置。

## 系统分工

- `java-agent/`：任务编排、目录隔离、字段标准化、报价选择、单价判断、报告和审计。
- `python-document-service/`：文档解析、PDF 文本提取、OCR/视觉抽取边界。
- `sample-data/`：不包含真实业务信息的端到端样例。
- `tests/e2e/`：Java 与 Python 联合验证。

## 快速开始

首次运行先初始化 Python 环境：

```powershell
cd python-document-service
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -e ".[test]"
cd ..
```

使用自己的两个目录运行：

```powershell
.\scripts\run-agent.ps1 `
  -ReconciliationDir "E:\data\reconciliation" `
  -QuotationDir "E:\data\quotations" `
  -OutputDir "E:\data\output"
```

完整说明参见 [本地运行手册](docs/operations/local-run.md) 和 [OCR 人工审核手册](docs/operations/ocr-review.md)。

## 安全边界

- 原始文件只读，不移动、不重命名、不删除。
- 只扫描用户本次指定的两个输入目录。
- 不根据文件修改时间猜测业务日期。
- LLM/OCR 不能决定最终核验结果。
- 第一版不连接 ERP/OA，不自动审批、付款、开票或发送外部通知。
- 第一版不依赖 MCP；`AgentTool` 和 `ToolRegistry` 保留后续 MCP 适配空间。
