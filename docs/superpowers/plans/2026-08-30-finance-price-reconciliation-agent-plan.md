# 财务报价单单价核验 Agent Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Each task ends with an independently verifiable test cycle.

**Goal:** Build a local finance price-reconciliation agent that reads two user-provided directories, extracts heterogeneous quotation and reconciliation documents, selects the latest valid quotation by date, compares unit prices exactly, and produces traceable Excel/audit outputs.

**Architecture:** Java 21 owns task orchestration, the Agent Loop, deterministic matching, `BigDecimal` price comparison, audit events, and report assembly. A Python 3.12 FastAPI service owns document parsing, OCR, and optional vision-model extraction; the services communicate through versioned JSON over HTTP. The first release uses an internal Java `ToolRegistry`; MCP is deferred but tool schemas remain protocol-neutral.

**Tech Stack:** Java 21, Python 3.12, FastAPI, Pydantic, openpyxl, python-docx, pypdf/pdfplumber, PaddleOCR adapter, HTTP/JSON, SQLite for local task/audit storage, Apache POI for Java-side report writing if required.

**Spec:** `docs/superpowers/specs/2026-08-30-finance-price-reconciliation-agent-design.md`

## Global Constraints

- Original input files are read-only; never modify, move, rename, or delete them.
- Read only files under the two directories supplied for the current task.
- Never infer reconciliation date from file modification time.
- Missing reconciliation date produces `NEED_RECONCILIATION_DATE` and pauses that record.
- Match key is normalized supplier name + material name + specification.
- Select quotation records with quotation date <= reconciliation date, choosing the greatest quotation date.
- Compare prices using decimal arithmetic with zero tolerance; never use binary floating point.
- LLM/vision extraction cannot make the final price decision.
- Preserve file name, absolute path, page number, Sheet name, raw field name, and confidence.
- No external MCP dependency in the first release.
- Every production behavior is developed test-first; run the failing test before implementation.

---

### Task 1: Create repository layout and executable test harness

**Files:**
- Create: `java-agent/README.md`
- Create: `java-agent/src/main/java/com/example/financeagent/cli/Main.java`
- Create: `java-agent/src/test/java/com/example/financeagent/cli/MainSmokeTest.java`
- Create: `python-document-service/pyproject.toml`
- Create: `python-document-service/tests/test_health.py`
- Create: `scripts/run-tests.ps1`

**Interfaces:**
- `Main.main(String[] args)` accepts `--reconciliation-dir`, `--quotation-dir`, and `--output-dir`.
- Python exposes `GET /health` returning `{ "status": "ok", "service": "document-service", "version": "v1" }`.

- [ ] Step 1: Write `MainSmokeTest` asserting the CLI rejects missing required directories with a non-zero result.
- [ ] Step 2: Run `javac`/test command and verify the test fails because `Main` is missing.
- [ ] Step 3: Add the minimum Java CLI skeleton and Python FastAPI health endpoint.
- [ ] Step 4: Run `scripts/run-tests.ps1` and verify both smoke tests pass.
- [ ] Step 5: Document local prerequisites and commands in `java-agent/README.md`.

### Task 2: Implement domain records and normalization

**Files:**
- Create: `java-agent/src/main/java/com/example/financeagent/domain/SourceRef.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationRecord.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/QuotationRecord.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/RecordKey.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/FieldNormalizer.java`
- Create: `java-agent/src/test/java/com/example/financeagent/domain/FieldNormalizerTest.java`
- Create: `java-agent/src/test/java/com/example/financeagent/domain/RecordKeyTest.java`

**Interfaces:**
- `FieldNormalizer.normalize(String)` returns a trimmed, full-width-normalized, case-folded, whitespace-collapsed value.
- `RecordKey.of(String supplier, String material, String specification)` returns an immutable normalized key.
- Records retain original values and `SourceRef(fileName, absolutePath, page, sheet, rawFields, confidence)`.

- [ ] Step 1: Write tests for full-width text, whitespace, case, and null/blank handling.
- [ ] Step 2: Run the focused tests and verify they fail for missing classes.
- [ ] Step 3: Implement immutable records and normalization only for the tested rules.
- [ ] Step 4: Run the focused tests and verify all pass.
- [ ] Step 5: Add tests proving original source values are retained separately from normalized matching values.

### Task 3: Implement quotation selection and exact price comparison

**Files:**
- Create: `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationStatus.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/PriceComparison.java`
- Create: `java-agent/src/main/java/com/example/financeagent/domain/ReconciliationMatcher.java`
- Create: `java-agent/src/test/java/com/example/financeagent/domain/ReconciliationMatcherTest.java`

**Interfaces:**
- `ReconciliationMatcher.match(ReconciliationRecord record, List<QuotationRecord> quotations)` returns a result containing status, selected quotation, `BigDecimal` difference, and reason.
- Status values include `MATCHED`, `PRICE_MISMATCH`, `QUOTATION_NOT_FOUND`, `NEED_RECONCILIATION_DATE`, `DUPLICATE_QUOTATION_VERSION`, and `KEY_NOT_MATCHED`.

- [ ] Step 1: Write tests for latest eligible quotation, future quotation exclusion, exact equality, mismatch, missing date, missing quotation, and same-date duplicates.
- [ ] Step 2: Run tests and verify the matcher fails before implementation.
- [ ] Step 3: Implement candidate filtering by normalized key and quotation date.
- [ ] Step 4: Implement `BigDecimal.compareTo` with zero tolerance and preserve selected source evidence.
- [ ] Step 5: Run the full Java test set and verify all matcher tests pass.

### Task 4: Build Python structured-document parsers

**Files:**
- Create: `python-document-service/src/document_service/models.py`
- Create: `python-document-service/src/document_service/parsers/excel.py`
- Create: `python-document-service/src/document_service/parsers/text.py`
- Create: `python-document-service/src/document_service/parsers/word.py`
- Create: `python-document-service/src/document_service/parsers/pdf.py`
- Create: `python-document-service/src/document_service/api.py`
- Create: `python-document-service/tests/test_parsers.py`
- Create: `python-document-service/tests/fixtures/quotation.xlsx`
- Create: `python-document-service/tests/fixtures/reconciliation.docx`

**Interfaces:**
- `POST /api/v1/parse` accepts `{ "path": "...", "document_role": "quotation|reconciliation" }`.
- Response contains `documentType`, `records`, `source`, `rawFields`, `confidence`, and `warnings`.
- Parsers return candidates only; they do not compare prices or choose quotation versions.

- [ ] Step 1: Write parser tests for one Excel quotation and one Word reconciliation fixture, including Sheet/source metadata.
- [ ] Step 2: Run pytest and verify failures for missing parser implementations.
- [ ] Step 3: Implement minimal Excel, Word, text, and text-PDF adapters with a common response model.
- [ ] Step 4: Validate requested paths are files under an allowed task directory supplied by the caller.
- [ ] Step 5: Run pytest and verify all parser tests pass.

### Task 5: Add image-PDF OCR and extraction conflict handling

**Files:**
- Create: `python-document-service/src/document_service/parsers/image_pdf.py`
- Create: `python-document-service/src/document_service/extraction/vision.py`
- Create: `python-document-service/src/document_service/extraction/reconcile.py`
- Create: `python-document-service/tests/test_image_pdf.py`
- Create: `python-document-service/tests/fixtures/ocr_sample.json`

**Interfaces:**
- `ImagePdfParser.parse(path)` returns OCR tokens with page, bounding box, text, and confidence.
- `VisionExtractor.extract(tokens, document_role)` returns structured field candidates and source positions.
- `ExtractionReconciler.reconcile(ocr, vision)` returns accepted fields or `PARSE_CONFLICT`/`LOW_CONFIDENCE` warnings.

- [ ] Step 1: Write tests for OCR tokens, page preservation, matching OCR/vision values, conflicting unit prices, and low confidence.
- [ ] Step 2: Run pytest and verify the tests fail before implementation.
- [ ] Step 3: Implement a PaddleOCR adapter boundary and a deterministic fixture adapter for offline tests.
- [ ] Step 4: Implement conflict rules that never silently choose a disputed price.
- [ ] Step 5: Run pytest and verify image-PDF tests pass without requiring an external model key.

### Task 6: Implement Java task orchestration, tools, and audit events

**Files:**
- Create: `java-agent/src/main/java/com/example/financeagent/application/AgentTool.java`
- Create: `java-agent/src/main/java/com/example/financeagent/application/ToolRegistry.java`
- Create: `java-agent/src/main/java/com/example/financeagent/application/FinanceReconciliationAgent.java`
- Create: `java-agent/src/main/java/com/example/financeagent/application/DocumentServiceClient.java`
- Create: `java-agent/src/main/java/com/example/financeagent/audit/AuditEvent.java`
- Create: `java-agent/src/main/java/com/example/financeagent/audit/AuditLog.java`
- Create: `java-agent/src/test/java/com/example/financeagent/application/FinanceReconciliationAgentTest.java`

**Interfaces:**
- `AgentTool<I,O>` exposes `name()` and `execute(I input)`.
- `ToolRegistry.register(AgentTool<?,?>)` and `ToolRegistry.execute(String, Object)` provide internal tool calls.
- `FinanceReconciliationAgent.run(Path reconciliationDir, Path quotationDir, Path outputDir)` returns a task summary and writes append-only audit events.

- [ ] Step 1: Write tests for tool registration, directory isolation, missing-date pause, and audit event ordering.
- [ ] Step 2: Run tests and verify failure before implementation.
- [ ] Step 3: Implement the tool registry and HTTP client with timeouts and structured errors.
- [ ] Step 4: Implement the orchestration loop: scan → parse → normalize → match → classify.
- [ ] Step 5: Run Java tests and verify the agent pauses unsafe records rather than inventing values.

### Task 7: Generate traceable Excel reports and end-to-end verification

**Files:**
- Create: `java-agent/src/main/java/com/example/financeagent/report/ReconciliationReportWriter.java`
- Create: `java-agent/src/test/java/com/example/financeagent/report/ReconciliationReportWriterTest.java`
- Create: `sample-data/reconciliation/README.md`
- Create: `sample-data/quotations/README.md`
- Create: `tests/e2e/test_price_reconciliation.ps1`

**Interfaces:**
- `ReconciliationReportWriter.write(TaskSummary summary, Path outputDir)` creates `reconciliation-report.xlsx`, `review-required.xlsx`, and `audit.jsonl`.
- Report columns include both prices, difference, result, quotation file name, full path, page/Sheet, raw field names, confidence, and reason.

- [ ] Step 1: Write report tests asserting required headers and one matched/one mismatched/one review row.
- [ ] Step 2: Run tests and verify failure before implementation.
- [ ] Step 3: Implement report writing with deterministic row ordering and UTF-8 audit JSONL.
- [ ] Step 4: Add sanitized fixture directories covering latest quotation, future quotation, missing date, duplicate version, and mismatch.
- [ ] Step 5: Run the full Java/Python suite and the end-to-end PowerShell test; record exit codes and output paths.

### Task 8: Write operations documentation and prepare next extension points

**Files:**
- Create: `README.md`
- Create: `docs/operations/local-run.md`
- Create: `docs/operations/ocr-review.md`
- Modify: `java-agent/README.md`

**Interfaces:**
- Document the local command, directory permissions, output files, review statuses, and Python service startup.
- Document the future MCP adapter boundary without adding an MCP dependency.

- [ ] Step 1: Write documentation tests as a command checklist in `scripts/run-tests.ps1`.
- [ ] Step 2: Run the documented commands against sanitized fixtures.
- [ ] Step 3: Fix documentation commands until they reproduce the verified end-to-end run.
- [ ] Step 4: Review the final file list to confirm DSH source, ZIP files, caches, and installed skills remain ignored.
- [ ] Step 5: Run final verification and commit the implementation in focused commits.
