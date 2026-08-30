package com.example.financeagent.application;

import com.example.financeagent.audit.AuditEvent;
import com.example.financeagent.audit.AuditLog;
import com.example.financeagent.domain.PriceComparison;
import com.example.financeagent.domain.ReconciliationStatus;
import com.example.financeagent.domain.SourceRef;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class FinanceReconciliationAgentTest {
    public static void main(String[] args) throws Exception {
        registersAndExecutesInternalTools();
        scansOnlyFilesInsideAuthorizedDirectories();
        pausesRecordWhenReconciliationDateIsMissing();
        appendsAuditEventsInSequenceOrder();
        persistsAuditEventsAsAppendOnlyJsonLines();
    }

    private static void registersAndExecutesInternalTools() {
        ToolRegistry registry = new ToolRegistry();
        registry.register(new AgentTool<String, String>() {
            public String name() { return "echo"; }
            public String execute(String input) { return "received:" + input; }
        });

        assertEquals("received:value", registry.execute("echo", "value"), "工具注册后必须可按名称调用");
        assertThrows(IllegalArgumentException.class, () -> registry.register(new AgentTool<String, String>() {
            public String name() { return "echo"; }
            public String execute(String input) { return input; }
        }), "重复工具名必须被拒绝");
    }

    private static void scansOnlyFilesInsideAuthorizedDirectories() throws Exception {
        Path root = Files.createTempDirectory("finance-agent-directories");
        Path reconciliationDir = Files.createDirectory(root.resolve("reconciliation"));
        Path quotationDir = Files.createDirectory(root.resolve("quotation"));
        Path outputDir = Files.createDirectory(root.resolve("output"));
        Path reconciliationFile = Files.writeString(reconciliationDir.resolve("r.txt"), "test");
        Path quotationFile = Files.writeString(quotationDir.resolve("q.txt"), "test");
        Path outsideFile = Files.writeString(root.resolve("outside.txt"), "test");
        List<Path> parsedPaths = new ArrayList<>();
        DocumentParser parser = (path, role, allowedRoot) -> {
            parsedPaths.add(path);
            if (!path.toAbsolutePath().normalize().startsWith(allowedRoot.toAbsolutePath().normalize())) {
                throw new AssertionError("解析器收到授权目录外文件");
            }
            return List.of(record(role, LocalDate.of(2026, 8, 30), path));
        };

        TaskSummary summary = new FinanceReconciliationAgent(parser, new AuditLog())
                .run(reconciliationDir, quotationDir, outputDir);

        assertEquals(2, summary.filesProcessed(), "只应处理两个输入目录中的文件");
        assertTrue(parsedPaths.contains(reconciliationFile), "必须解析对账单目录中的文件");
        assertTrue(parsedPaths.contains(quotationFile), "必须解析报价单目录中的文件");
        assertTrue(!parsedPaths.contains(outsideFile), "禁止扫描任务目录外文件");
    }

    private static void pausesRecordWhenReconciliationDateIsMissing() throws Exception {
        Path root = Files.createTempDirectory("finance-agent-missing-date");
        Path reconciliationDir = Files.createDirectory(root.resolve("reconciliation"));
        Path quotationDir = Files.createDirectory(root.resolve("quotation"));
        Path outputDir = Files.createDirectory(root.resolve("output"));
        Files.writeString(reconciliationDir.resolve("r.txt"), "test");
        Files.writeString(quotationDir.resolve("q.txt"), "test");
        DocumentParser parser = (path, role, allowedRoot) -> List.of(record(
                role,
                role == DocumentRole.RECONCILIATION ? null : LocalDate.of(2026, 8, 30),
                path
        ));

        TaskSummary summary = new FinanceReconciliationAgent(parser, new AuditLog())
                .run(reconciliationDir, quotationDir, outputDir);

        PriceComparison comparison = summary.comparisons().getFirst();
        assertEquals(ReconciliationStatus.NEED_RECONCILIATION_DATE, comparison.status(),
                "缺少对账日期时 Agent 必须暂停记录");
    }

    private static void appendsAuditEventsInSequenceOrder() throws Exception {
        Path root = Files.createTempDirectory("finance-agent-audit");
        Path reconciliationDir = Files.createDirectory(root.resolve("reconciliation"));
        Path quotationDir = Files.createDirectory(root.resolve("quotation"));
        Path outputDir = Files.createDirectory(root.resolve("output"));
        Files.writeString(reconciliationDir.resolve("r.txt"), "test");
        Files.writeString(quotationDir.resolve("q.txt"), "test");
        AuditLog auditLog = new AuditLog();
        DocumentParser parser = (path, role, allowedRoot) -> List.of(record(
                role, LocalDate.of(2026, 8, 30), path
        ));

        new FinanceReconciliationAgent(parser, auditLog).run(reconciliationDir, quotationDir, outputDir);

        List<AuditEvent> events = auditLog.events();
        assertEquals("TASK_STARTED", events.getFirst().type(), "首个事件必须是任务开始");
        assertEquals("TASK_COMPLETED", events.getLast().type(), "末个事件必须是任务完成");
        for (int index = 0; index < events.size(); index++) {
            assertEquals((long) index + 1, events.get(index).sequence(), "审计序号必须连续递增");
        }
    }

    private static void persistsAuditEventsAsAppendOnlyJsonLines() throws Exception {
        Path root = Files.createTempDirectory("finance-agent-audit-file");
        Path auditFile = root.resolve("audit.jsonl");
        AuditLog auditLog = new AuditLog(auditFile);

        auditLog.append("FIRST", Map.of("value", "一"));
        auditLog.append("SECOND", Map.of("value", "二"));

        List<String> lines = Files.readAllLines(auditFile);
        assertEquals(2, lines.size(), "每个审计事件必须追加为独立 JSONL 行");
        assertTrue(lines.get(0).contains("\"sequence\":1"), "第一行必须保留序号 1");
        assertTrue(lines.get(1).contains("\"sequence\":2"), "第二行必须保留序号 2");
    }
    private static ParsedDocumentRecord record(DocumentRole role, LocalDate date, Path path) {
        SourceRef source = new SourceRef(
                path.getFileName().toString(), path.toAbsolutePath(), null, null,
                Map.of(), BigDecimal.ONE
        );
        return new ParsedDocumentRecord(
                "供应商A", "M-01", "10x20", new BigDecimal("12.50"), date, source
        );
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

    private static void assertThrows(Class<? extends Throwable> type, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable error) {
            if (type.isInstance(error)) {
                return;
            }
            throw new AssertionError(message + "，异常类型=" + error.getClass().getName(), error);
        }
        throw new AssertionError(message + "，但没有抛出异常");
    }
}