package com.example.financeagent.report;

import com.example.financeagent.application.TaskSummary;
import com.example.financeagent.audit.AuditLog;
import com.example.financeagent.domain.PriceComparison;
import com.example.financeagent.domain.QuotationRecord;
import com.example.financeagent.domain.ReconciliationMatcher;
import com.example.financeagent.domain.ReconciliationRecord;
import com.example.financeagent.domain.SourceRef;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipFile;

public final class ReconciliationReportWriterTest {
    public static void main(String[] args) throws Exception {
        writesTraceableReportReviewWorkbookAndAuditLog();
    }

    private static void writesTraceableReportReviewWorkbookAndAuditLog() throws Exception {
        Path output = Files.createTempDirectory("reconciliation-report");
        ReconciliationMatcher matcher = new ReconciliationMatcher();
        PriceComparison matched = matcher.match(
                reconciliation("12.50", LocalDate.of(2026, 8, 31), "matched-reconciliation.xlsx"),
                List.of(quotation("12.50", LocalDate.of(2026, 8, 30), "matched-quotation.xlsx"))
        );
        PriceComparison mismatched = matcher.match(
                reconciliation("13.00", LocalDate.of(2026, 8, 31), "mismatch-reconciliation.xlsx"),
                List.of(quotation("12.50", LocalDate.of(2026, 8, 30), "mismatch-quotation.xlsx"))
        );
        PriceComparison needsDate = matcher.match(
                reconciliation("9.00", null, "missing-date.xlsx"),
                List.of()
        );
        AuditLog auditLog = new AuditLog();
        auditLog.append("TASK_STARTED", Map.of("task", "report-test"));
        auditLog.append("TASK_COMPLETED", Map.of("recordsCompared", "3"));
        TaskSummary summary = new TaskSummary(
                output.resolve("reconciliation"),
                output.resolve("quotation"),
                output,
                5,
                List.of(matched, mismatched, needsDate),
                auditLog.events()
        );

        new ReconciliationReportWriter().write(summary, output);

        Path report = output.resolve("reconciliation-report.xlsx");
        Path review = output.resolve("review-required.xlsx");
        Path audit = output.resolve("audit.jsonl");
        assertTrue(Files.isRegularFile(report), "必须生成完整核验报告");
        assertTrue(Files.isRegularFile(review), "必须生成待审核报告");
        assertTrue(Files.isRegularFile(audit), "必须生成审计日志");

        String reportXml = worksheetXml(report);
        assertTrue(reportXml.contains("对账单价"), "报告必须包含对账单价表头");
        assertTrue(reportXml.contains("报价来源完整路径"), "报告必须包含报价来源完整路径表头");
        assertTrue(reportXml.contains("matched-quotation.xlsx"), "匹配行必须包含报价来源文件名");
        assertTrue(reportXml.contains("mismatch-quotation.xlsx"), "不一致行必须包含报价来源文件名");
        assertEquals(4, count(reportXml, "<row"), "完整报告应包含表头和三条结果");

        String reviewXml = worksheetXml(review);
        assertEquals(3, count(reviewXml, "<row"), "待审核报告应包含表头和两条非匹配结果");
        assertTrue(!reviewXml.contains("matched-quotation.xlsx"), "价格一致记录不得进入待审核报告");

        List<String> auditLines = Files.readAllLines(audit, StandardCharsets.UTF_8);
        assertEquals(2, auditLines.size(), "审计日志必须写入全部事件");
        assertTrue(auditLines.getFirst().contains("TASK_STARTED"), "审计日志必须保留事件类型");
    }

    private static ReconciliationRecord reconciliation(String price, LocalDate date, String fileName) {
        return new ReconciliationRecord(
                "供应商A", "M-01", "10x20", new BigDecimal(price), date, source(fileName)
        );
    }

    private static QuotationRecord quotation(String price, LocalDate date, String fileName) {
        return new QuotationRecord(
                "供应商A", "M-01", "10x20", new BigDecimal(price), date, source(fileName)
        );
    }

    private static SourceRef source(String fileName) {
        return new SourceRef(
                fileName,
                Path.of("fixtures", fileName).toAbsolutePath(),
                fileName.endsWith(".pdf") ? 1 : null,
                fileName.endsWith(".xlsx") ? "Sheet1" : null,
                Map.of("单价", "12.50"),
                new BigDecimal("0.99")
        );
    }

    private static String worksheetXml(Path workbook) throws Exception {
        try (ZipFile zip = new ZipFile(workbook.toFile())) {
            return new String(
                    zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml")).readAllBytes(),
                    StandardCharsets.UTF_8
            );
        }
    }

    private static int count(String value, String fragment) {
        return (value.length() - value.replace(fragment, "").length()) / fragment.length();
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }
}