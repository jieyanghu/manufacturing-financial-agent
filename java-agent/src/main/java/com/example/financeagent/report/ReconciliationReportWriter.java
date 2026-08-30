package com.example.financeagent.report;

import com.example.financeagent.application.TaskSummary;
import com.example.financeagent.audit.AuditEvent;
import com.example.financeagent.audit.AuditLog;
import com.example.financeagent.domain.PriceComparison;
import com.example.financeagent.domain.QuotationRecord;
import com.example.financeagent.domain.ReconciliationStatus;
import com.example.financeagent.domain.SourceRef;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class ReconciliationReportWriter {
    private static final List<String> HEADERS = List.of(
            "供应商名称", "物料名称", "规格", "对账日期", "对账单价",
            "报价日期", "报价单价", "差额", "核验结果", "原因",
            "对账来源文件", "对账来源完整路径", "对账来源页码", "对账来源Sheet",
            "报价来源文件", "报价来源完整路径", "报价来源页码", "报价来源Sheet",
            "报价原始字段", "报价抽取置信度"
    );

    public void write(TaskSummary summary, Path outputDir) throws IOException {
        Path output = outputDir.toAbsolutePath().normalize();
        Files.createDirectories(output);
        List<PriceComparison> all = summary.comparisons().stream()
                .sorted(java.util.Comparator.comparing(
                        comparison -> comparison.reconciliationRecord().source().absolutePath().toString()
                ))
                .toList();
        List<PriceComparison> review = all.stream()
                .filter(comparison -> comparison.status() != ReconciliationStatus.MATCHED)
                .toList();

        writeWorkbook(output.resolve("reconciliation-report.xlsx"), all);
        writeWorkbook(output.resolve("review-required.xlsx"), review);
        appendAudit(output.resolve("audit.jsonl"), summary.auditEvents());
    }

    private static void writeWorkbook(Path path, List<PriceComparison> comparisons) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
            add(zip, "[Content_Types].xml", contentTypes());
            add(zip, "_rels/.rels", rootRelationships());
            add(zip, "xl/workbook.xml", workbook());
            add(zip, "xl/_rels/workbook.xml.rels", workbookRelationships());
            add(zip, "xl/worksheets/sheet1.xml", worksheet(comparisons));
        }
    }

    private static String worksheet(List<PriceComparison> comparisons) {
        StringBuilder xml = new StringBuilder(
                "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                        + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                        + "<sheetData>"
        );
        appendRow(xml, 1, HEADERS);
        int rowNumber = 2;
        for (PriceComparison comparison : comparisons) {
            appendRow(xml, rowNumber++, values(comparison));
        }
        return xml.append("</sheetData></worksheet>").toString();
    }

    private static List<String> values(PriceComparison comparison) {
        var reconciliation = comparison.reconciliationRecord();
        QuotationRecord quotation = comparison.selectedQuotation();
        SourceRef reconciliationSource = reconciliation.source();
        SourceRef quotationSource = quotation == null ? null : quotation.source();
        List<String> values = new ArrayList<>();
        values.add(reconciliation.supplierName());
        values.add(reconciliation.materialName());
        values.add(reconciliation.specification());
        values.add(text(reconciliation.reconciliationDate()));
        values.add(reconciliation.unitPrice().toPlainString());
        values.add(quotation == null ? "" : text(quotation.quotationDate()));
        values.add(quotation == null ? "" : quotation.unitPrice().toPlainString());
        values.add(text(comparison.difference()));
        values.add(comparison.status().name());
        values.add(comparison.reason());
        addSource(values, reconciliationSource);
        addSource(values, quotationSource);
        values.add(quotationSource == null ? "" : rawFields(quotationSource.rawFields()));
        values.add(quotationSource == null ? "" : quotationSource.confidence().toPlainString());
        return values;
    }

    private static void addSource(List<String> values, SourceRef source) {
        values.add(source == null ? "" : source.fileName());
        values.add(source == null ? "" : source.absolutePath().toString());
        values.add(source == null ? "" : text(source.page()));
        values.add(source == null ? "" : text(source.sheet()));
    }

    private static String rawFields(Map<String, String> fields) {
        return new TreeMap<>(fields).entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(java.util.stream.Collectors.joining("; "));
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private static void appendRow(StringBuilder xml, int rowNumber, List<String> values) {
        xml.append("<row r=\"").append(rowNumber).append("\">");
        for (int index = 0; index < values.size(); index++) {
            String reference = columnName(index + 1) + rowNumber;
            xml.append("<c r=\"").append(reference).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                    .append(escapeXml(values.get(index)))
                    .append("</t></is></c>");
        }
        xml.append("</row>");
    }

    private static String columnName(int index) {
        StringBuilder name = new StringBuilder();
        int value = index;
        while (value > 0) {
            value--;
            name.append((char) ('A' + value % 26));
            value /= 26;
        }
        return name.reverse().toString();
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static void appendAudit(Path path, List<AuditEvent> events) throws IOException {
        for (AuditEvent event : events) {
            Files.writeString(
                    path,
                    AuditLog.toJson(event) + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        }
    }

    private static void add(ZipOutputStream zip, String name, String content) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        entry.setTime(0L);
        zip.putNextEntry(entry);
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String contentTypes() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>"
                + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
                + "</Types>";
    }

    private static String rootRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String workbook() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                + "<sheets><sheet name=\"单价核验结果\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>";
    }

    private static String workbookRelationships() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "</Relationships>";
    }
}
