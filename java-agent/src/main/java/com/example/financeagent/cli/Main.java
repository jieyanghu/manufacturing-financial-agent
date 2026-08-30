package com.example.financeagent.cli;

import com.example.financeagent.application.DocumentJsonDecoder;
import com.example.financeagent.application.DocumentServiceClient;
import com.example.financeagent.application.FinanceReconciliationAgent;
import com.example.financeagent.application.TaskSummary;
import com.example.financeagent.audit.AuditLog;
import com.example.financeagent.report.ReconciliationReportWriter;

import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public final class Main {
    private static final Set<String> REQUIRED_OPTIONS = Set.of(
            "--reconciliation-dir",
            "--quotation-dir",
            "--output-dir"
    );
    private static final URI DEFAULT_DOCUMENT_SERVICE = URI.create("http://127.0.0.1:8000");

    private Main() {
    }

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode == 2) {
            System.err.println("缺少必填参数：--reconciliation-dir、--quotation-dir、--output-dir");
        }
        System.exit(exitCode);
    }

    public static int run(String[] args) {
        return run(args, Main::executeApplication);
    }

    public static int run(String[] args, CliApplication application) {
        Map<String, String> options;
        try {
            options = parseOptions(args);
        } catch (IllegalArgumentException error) {
            return 2;
        }
        if (!options.keySet().containsAll(REQUIRED_OPTIONS)) {
            return 2;
        }

        try {
            application.execute(
                    Path.of(options.get("--reconciliation-dir")).toAbsolutePath().normalize(),
                    Path.of(options.get("--quotation-dir")).toAbsolutePath().normalize(),
                    Path.of(options.get("--output-dir")).toAbsolutePath().normalize(),
                    URI.create(options.getOrDefault("--document-service-url", DEFAULT_DOCUMENT_SERVICE.toString()))
            );
            return 0;
        } catch (Exception error) {
            System.err.println("核验任务执行失败：" + error.getMessage());
            return 1;
        }
    }

    private static void executeApplication(
            Path reconciliationDirectory,
            Path quotationDirectory,
            Path outputDirectory,
            URI documentServiceUri
    ) throws Exception {
        DocumentServiceClient client = new DocumentServiceClient(
                documentServiceUri,
                Duration.ofSeconds(30),
                new DocumentJsonDecoder()
        );
        AuditLog auditLog = new AuditLog();
        TaskSummary summary = new FinanceReconciliationAgent(client, auditLog)
                .run(reconciliationDirectory, quotationDirectory, outputDirectory);
        new ReconciliationReportWriter().write(summary, outputDirectory);
        System.out.println("核验完成：文件=" + summary.filesProcessed()
                + "，记录=" + summary.comparisons().size()
                + "，报告目录=" + outputDirectory);
    }

    private static Map<String, String> parseOptions(String[] args) {
        if (args.length % 2 != 0) {
            throw new IllegalArgumentException("命令行参数必须按名称和值成对提供");
        }
        Map<String, String> options = new LinkedHashMap<>();
        for (int index = 0; index < args.length; index += 2) {
            String name = args[index];
            String value = args[index + 1];
            if (!name.startsWith("--") || value.isBlank()) {
                throw new IllegalArgumentException("命令行参数无效");
            }
            options.put(name, value);
        }
        return options;
    }
}
