package com.example.financeagent.application;

import com.example.financeagent.audit.AuditLog;
import com.example.financeagent.domain.PriceComparison;
import com.example.financeagent.domain.QuotationRecord;
import com.example.financeagent.domain.ReconciliationMatcher;
import com.example.financeagent.domain.ReconciliationRecord;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FinanceReconciliationAgent {
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of(".xlsx", ".docx", ".txt", ".pdf");

    private final DocumentParser parser;
    private final AuditLog auditLog;
    private final ReconciliationMatcher matcher;

    public FinanceReconciliationAgent(DocumentParser parser, AuditLog auditLog) {
        this.parser = java.util.Objects.requireNonNull(parser, "parser");
        this.auditLog = java.util.Objects.requireNonNull(auditLog, "auditLog");
        this.matcher = new ReconciliationMatcher();
    }

    public TaskSummary run(Path reconciliationDir, Path quotationDir, Path outputDir) throws Exception {
        Path reconciliationsRoot = requireInputDirectory(reconciliationDir, "reconciliationDir");
        Path quotationsRoot = requireInputDirectory(quotationDir, "quotationDir");
        Path outputRoot = outputDir.toAbsolutePath().normalize();
        Files.createDirectories(outputRoot);

        auditLog.append("TASK_STARTED", Map.of(
                "reconciliationDir", reconciliationsRoot.toString(),
                "quotationDir", quotationsRoot.toString(),
                "outputDir", outputRoot.toString()
        ));

        List<Path> reconciliationFiles = scan(reconciliationsRoot);
        List<Path> quotationFiles = scan(quotationsRoot);
        List<ReconciliationRecord> reconciliations = new ArrayList<>();
        List<QuotationRecord> quotations = new ArrayList<>();

        for (Path file : reconciliationFiles) {
            for (ParsedDocumentRecord parsed : parser.parse(file, DocumentRole.RECONCILIATION, reconciliationsRoot)) {
                reconciliations.add(new ReconciliationRecord(
                        parsed.supplierName(), parsed.materialName(), parsed.specification(),
                        parsed.unitPrice(), parsed.documentDate(), parsed.source()
                ));
            }
            auditLog.append("FILE_PARSED", Map.of("role", "reconciliation", "path", file.toString()));
        }
        for (Path file : quotationFiles) {
            for (ParsedDocumentRecord parsed : parser.parse(file, DocumentRole.QUOTATION, quotationsRoot)) {
                quotations.add(new QuotationRecord(
                        parsed.supplierName(), parsed.materialName(), parsed.specification(),
                        parsed.unitPrice(), parsed.documentDate(), parsed.source()
                ));
            }
            auditLog.append("FILE_PARSED", Map.of("role", "quotation", "path", file.toString()));
        }

        List<PriceComparison> comparisons = new ArrayList<>();
        for (ReconciliationRecord reconciliation : reconciliations) {
            PriceComparison comparison = matcher.match(reconciliation, quotations);
            comparisons.add(comparison);
            auditLog.append("RECORD_CLASSIFIED", Map.of(
                    "source", reconciliation.source().absolutePath().toString(),
                    "status", comparison.status().name()
            ));
        }

        int filesProcessed = reconciliationFiles.size() + quotationFiles.size();
        auditLog.append("TASK_COMPLETED", Map.of(
                "filesProcessed", Integer.toString(filesProcessed),
                "recordsCompared", Integer.toString(comparisons.size())
        ));
        return new TaskSummary(
                reconciliationsRoot, quotationsRoot, outputRoot, filesProcessed, comparisons, auditLog.events()
        );
    }

    private static Path requireInputDirectory(Path directory, String name) {
        Path normalized = java.util.Objects.requireNonNull(directory, name).toAbsolutePath().normalize();
        if (!Files.isDirectory(normalized)) {
            throw new IllegalArgumentException(name + " 必须是已存在的目录");
        }
        return normalized;
    }

    private static List<Path> scan(Path root) throws java.io.IOException {
        try (var paths = Files.walk(root)) {
            return paths
                    .filter(Files::isRegularFile)
                    .filter(FinanceReconciliationAgent::isSupported)
                    .map(path -> path.toAbsolutePath().normalize())
                    .filter(path -> path.startsWith(root))
                    .sorted(Comparator.comparing(Path::toString))
                    .toList();
        }
    }

    private static boolean isSupported(Path path) {
        String name = path.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return SUPPORTED_EXTENSIONS.stream().anyMatch(name::endsWith);
    }
}
