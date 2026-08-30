# Java Agent

Java 21 模块负责目录扫描、Agent 编排、确定性匹配、`BigDecimal` 单价比较、审计和 Excel 报告。

## CLI 参数

`Main` 接收以下参数：

- `--reconciliation-dir`：必填，对账单目录。
- `--quotation-dir`：必填，报价单目录。
- `--output-dir`：必填，报告输出目录。
- `--document-service-url`：可选，默认 `http://127.0.0.1:8000`。

建议从项目根目录使用统一脚本：

```powershell
.\scripts\run-agent.ps1 `
  -ReconciliationDir "E:\data\reconciliation" `
  -QuotationDir "E:\data\quotations" `
  -OutputDir "E:\data\output"
```

## 核心边界

- `DocumentServiceClient`：通过 HTTP/JSON 调用 Python 文档服务。
- `DocumentJsonDecoder`：将 Python 响应转换为 Java 领域记录。
- `FinanceReconciliationAgent`：执行扫描、解析、匹配和分类。
- `ReconciliationMatcher`：选择最新有效报价并精确比较单价。
- `ReconciliationReportWriter`：生成 `.xlsx` 报告和 `audit.jsonl`。
- `ToolRegistry`：第一版内部工具注册中心，后续可以增加 MCP adapter。

## 运行测试

从项目根目录执行：

```powershell
.\scripts\run-tests.ps1
```

当前环境不要求 Maven 或 Gradle，测试脚本直接使用 Java 21 的 `javac` 和 `java`。如果后续引入数据库驱动或更多第三方 Java 库，再迁移到 Maven。