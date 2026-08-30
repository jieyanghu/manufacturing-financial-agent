# 财务报价单单价核验 Agent 实施计划

> **执行要求：**实施时必须使用 `superpowers:executing-plans`，按任务逐项完成。每个任务都必须有独立、可验证的测试闭环。

**目标：** 构建一个本地财务单价核验 Agent：读取用户提供的两个目录，解析格式和字段各不相同的对账单与报价单，按日期选择有效的最新报价，精确比较单价，并生成可追溯的 Excel 报告和审计记录。

**架构：** Java 21 负责任务编排、Agent Loop、确定性匹配、`BigDecimal` 单价比较、审计事件和报告组装。Python 3.12 FastAPI 服务负责文档解析、OCR 和可选的视觉模型抽取；两个服务通过带版本号的 HTTP/JSON 通信。第一版使用 Java 内部 `ToolRegistry`，暂不引入 MCP，但工具接口保持协议无关，便于后续扩展。

**技术栈：** Java 21、Python 3.12、FastAPI、Pydantic、openpyxl、python-docx、pypdf/pdfplumber、PaddleOCR 适配器、HTTP/JSON、SQLite（本地任务和审计存储）；必要时使用 Apache POI 生成 Java 侧报告。

**设计文档：** `docs/superpowers/specs/2026-08-30-finance-price-reconciliation-agent-design.md`

## 全局约束

- 原始输入文件只读，禁止修改、移动、重命名或删除。
- 只读取当前任务提供的两个目录下的文件。
- 禁止使用文件修改时间推断对账日期。
- 缺少对账日期时返回 `NEED_RECONCILIATION_DATE`，并暂停处理该记录。
- 匹配键由标准化后的供应商名称、物料名称和规格组成。
- 只选择报价日期不晚于对账日期的报价记录，并取其中日期最大的版本。
- 使用十进制定点运算、零容差比较单价，禁止使用二进制浮点数。
- LLM/视觉模型只能提供候选字段，不能决定最终价格结果。
- 保留文件名、绝对路径、页码、Sheet 名称、原始字段名和置信度。
- 第一版不依赖外部 MCP。
- 所有生产行为都采用测试驱动开发，必须先运行失败测试，再编写实现。

---

### 任务 1：建立项目目录结构和可执行测试框架

**文件：**
- 新增： `java-agent/README.md`
- 新增： `java-agent/src/main/java/com/example/financeagent/cli/Main.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/cli/MainSmokeTest.java`
- 新增： `python-document-service/pyproject.toml`
- 新增： `python-document-service/tests/test_health.py`
- 新增： `scripts/run-tests.ps1`

**接口：**
- `Main.main(String[] args)` 接收 `--reconciliation-dir`, `--quotation-dir`, 和 `--output-dir`。
- Python 提供 `GET /health` 返回 `{ "status": "ok", "service": "document-service", "version": "v1" }`。

- [ ] 步骤 1： 编写 `MainSmokeTest`，验证 CLI 在缺少必要目录时返回非零结果。
- [ ] 步骤 2： 运行 `javac`/测试命令，确认因 `Main` 不存在而失败。
- [ ] 步骤 3： 增加最小 Java CLI 骨架和 Python FastAPI 健康检查接口。
- [ ] 步骤 4： 运行 `scripts/run-tests.ps1`，确认两个冒烟测试通过。
- [ ] 步骤 5： 在 `java-agent/README.md` 中记录本地环境要求和运行命令。

### 任务 2：实现领域对象和字段标准化

**文件：**
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/SourceRef.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationRecord.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/QuotationRecord.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/RecordKey.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/FieldNormalizer.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/domain/FieldNormalizerTest.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/domain/RecordKeyTest.java`

**接口：**
- `FieldNormalizer.normalize(String)` 返回经过去首尾空白、全角转换、大小写折叠和连续空白合并后的值。
- `RecordKey.of(String supplier, String material, String specification)` 返回不可变的标准化匹配键。
- 记录保留原始值以及 `SourceRef(fileName, absolutePath, page, sheet, rawFields, confidence)`。

- [ ] 步骤 1： 编写 全角文本、空白、大小写以及 null/空值处理 测试。
- [ ] 步骤 2： 运行针对性测试，确认因类不存在而失败。
- [ ] 步骤 3： 只实现测试覆盖的不可变记录和标准化规则。
- [ ] 步骤 4： 运行针对性测试，确认全部通过。
- [ ] 步骤 5： 增加测试，证明原始字段值与匹配用标准化值分别保留。

### 任务 3：实现报价选择和单价精确比较

**文件：**
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationStatus.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/PriceComparison.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationMatcher.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/domain/ReconciliationMatcherTest.java`

**接口：**
- `ReconciliationMatcher.match(ReconciliationRecord record, List<QuotationRecord> quotations)` 返回包含状态、选中报价、`BigDecimal` 差额和原因的结果。
- 状态值包括 `MATCHED`、`PRICE_MISMATCH`、`QUOTATION_NOT_FOUND`、`NEED_RECONCILIATION_DATE`、`DUPLICATE_QUOTATION_VERSION` 和 `KEY_NOT_MATCHED`。

- [ ] 步骤 1： 编写 最新有效报价、排除未来报价、价格相等、价格不一致、缺少日期、找不到报价和同日重复报价 测试。
- [ ] 步骤 2： 运行测试，确认匹配器在实现前会失败。
- [ ] 步骤 3： 按照标准化匹配键和报价日期筛选候选报价。
- [ ] 步骤 4： 使用 `BigDecimal.compareTo` 实现零容差比较，并保留选中报价的来源证据。
- [ ] 步骤 5： 运行完整 Java 测试集，确认所有匹配测试通过。

### 任务 4：构建 Python 结构化文档解析器

**文件：**
- 新增： `python-document-service/src/document_service/models.py`
- 新增： `python-document-service/src/document_service/parsers/excel.py`
- 新增： `python-document-service/src/document_service/parsers/text.py`
- 新增： `python-document-service/src/document_service/parsers/word.py`
- 新增： `python-document-service/src/document_service/parsers/pdf.py`
- 新增： `python-document-service/src/document_service/api.py`
- 新增： `python-document-service/tests/test_parsers.py`
- 新增： `python-document-service/tests/fixtures/quotation.xlsx`
- 新增： `python-document-service/tests/fixtures/reconciliation.docx`

**接口：**
- `POST /api/v1/parse` 接收 `{ "path": "...", "document_role": "quotation|reconciliation" }`.
- 响应包含 `documentType`、`records`、`source`、`rawFields`、`confidence` 和 `warnings`。
- 解析器只返回候选记录，不比较价格，也不选择报价版本。

- [ ] 步骤 1： 为一个 Excel 报价单和一个 Word 对账单样例编写解析测试，包含 Sheet/来源元数据。
- [ ] 步骤 2： 运行 pytest，确认因解析器尚未实现而失败。
- [ ] 步骤 3： 实现最小 Excel、Word、文本和文本型 PDF 适配器，并统一返回模型。
- [ ] 步骤 4： 校验请求路径必须位于调用方提供的任务目录之下。
- [ ] 步骤 5： 运行 pytest，确认所有解析测试通过。

### 任务 5：增加图片 PDF 的 OCR 和抽取冲突处理

**文件：**
- 新增： `python-document-service/src/document_service/parsers/image_pdf.py`
- 新增： `python-document-service/src/document_service/extraction/vision.py`
- 新增： `python-document-service/src/document_service/extraction/reconcile.py`
- 新增： `python-document-service/tests/test_image_pdf.py`
- 新增： `python-document-service/tests/fixtures/ocr_sample.json`

**接口：**
- `ImagePdfParser.parse(path)` 返回 包含页码、边界框、文本和置信度的 OCR tokens。
- `VisionExtractor.extract(tokens, document_role)` 返回 结构化字段候选值及其来源位置。
- `ExtractionReconciler.reconcile(ocr, vision)` 返回 已接受字段，或 `PARSE_CONFLICT`/`LOW_CONFIDENCE` 警告。

- [ ] 步骤 1： 编写 OCR tokens、页码保留、OCR/视觉值一致、单价冲突和低置信度 测试。
- [ ] 步骤 2： 运行 pytest，确认实现前测试失败。
- [ ] 步骤 3： 实现 PaddleOCR 适配边界和用于离线测试的确定性样例适配器。
- [ ] 步骤 4： 实现冲突规则，禁止静默选择存在争议的价格。
- [ ] 步骤 5： 运行 pytest，确认图片 PDF 测试不依赖外部模型密钥即可通过。

### 任务 6：实现 Java 任务编排、工具调用和审计事件

**文件：**
- 新增： `java-agent/src/main/java/com/example/financeagent/application/AgentTool.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/application/ToolRegistry.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/application/FinanceReconciliationAgent.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/application/DocumentServiceClient.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/audit/AuditEvent.java`
- 新增： `java-agent/src/main/java/com/example/financeagent/audit/AuditLog.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/application/FinanceReconciliationAgentTest.java`

**接口：**
- `AgentTool<I,O>` 提供 `name()` 和 `execute(I input)`。
- `ToolRegistry.register(AgentTool<?,?>)` 和 `ToolRegistry.execute(String, Object)` 提供内部工具调用。
- `FinanceReconciliationAgent.run(Path reconciliationDir, Path quotationDir, Path outputDir)` 返回任务摘要并写入追加式审计事件。

- [ ] 步骤 1： 编写 工具注册、目录隔离、缺少日期暂停和审计事件顺序 测试。
- [ ] 步骤 2： 运行测试，确认实现前失败。
- [ ] 步骤 3： 实现带超时和结构化错误的工具注册表及 HTTP 客户端。
- [ ] 步骤 4： 实现编排循环：扫描 → 解析 → 标准化 → 匹配 → 分类。
- [ ] 步骤 5： 运行 Java 测试，确认 Agent 会暂停不安全记录，而不是编造值。

### 任务 7：生成可追溯 Excel 报告并进行端到端验证

**文件：**
- 新增： `java-agent/src/main/java/com/example/financeagent/report/ReconciliationReportWriter.java`
- 新增： `java-agent/src/test/java/com/example/financeagent/report/ReconciliationReportWriterTest.java`
- 新增： `sample-data/reconciliation/README.md`
- 新增： `sample-data/quotations/README.md`
- 新增： `tests/e2e/test_price_reconciliation.ps1`

**接口：**
- `ReconciliationReportWriter.write(TaskSummary summary, Path outputDir)` 生成 `reconciliation-report.xlsx`、`review-required.xlsx` 和 `audit.jsonl`。
- 报告列包括对账单价格、报价单价格、差额、结果、报价文件名、完整路径、页码/Sheet、原始字段名、置信度和原因。

- [ ] 步骤 1： 编写报告测试，验证必要表头以及一条匹配、一条不匹配、一条待审核记录。
- [ ] 步骤 2： 运行测试，确认实现前失败。
- [ ] 步骤 3： 实现按确定性行顺序写入报告和 UTF-8 审计 JSONL。
- [ ] 步骤 4： 增加脱敏样例目录，覆盖最新报价、未来报价、缺少日期、版本重复和价格不一致。
- [ ] 步骤 5： 运行完整 Java/Python 测试集和端到端 PowerShell 测试，记录退出码和输出路径。

### 任务 8：编写运行文档并准备后续扩展点

**文件：**
- 新增： `README.md`
- 新增： `docs/operations/local-run.md`
- 新增： `docs/operations/ocr-review.md`
- 修改： `java-agent/README.md`

**接口：**
- 记录本地运行命令、目录权限、输出文件、审核状态和 Python 服务启动方式。
- 说明未来 MCP 适配边界，但不增加 MCP 依赖。

- [ ] 步骤 1： 在 `scripts/run-tests.ps1` 中以命令清单形式加入文档测试。
- [ ] 步骤 2： 使用脱敏样例执行文档中的命令。
- [ ] 步骤 3： 修正文档命令，直到可以复现已验证的端到端运行结果。
- [ ] 步骤 4： 检查最终文件清单，确认 DSH 源码、ZIP 文件、缓存和已安装 skill 仍被忽略。
- [ ] 步骤 5： 执行最终验证，并按功能拆分提交实现代码。




