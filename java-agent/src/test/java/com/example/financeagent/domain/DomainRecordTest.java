package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public final class DomainRecordTest {
    public static void main(String[] args) {
        Map<String, String> rawFields = new HashMap<>();
        rawFields.put("供应商名称", " 供应商Ａ ");
        SourceRef source = new SourceRef(
                "对账单.xlsx",
                Path.of("fixtures", "对账单.xlsx").toAbsolutePath(),
                null,
                "Sheet1",
                rawFields,
                new BigDecimal("0.98")
        );
        ReconciliationRecord record = new ReconciliationRecord(
                " 供应商Ａ ",
                "Material 01",
                "10 × 20",
                new BigDecimal("12.3400"),
                LocalDate.of(2026, 8, 31),
                source
        );

        assertEquals(" 供应商Ａ ", record.supplierName(), "领域记录必须保留原始供应商名称");
        assertEquals("供应商a", record.key().supplier(), "匹配键必须使用标准化供应商名称");
        assertEquals("12.3400", record.unitPrice().toPlainString(), "单价必须保留十进制精度");
        assertEquals("Sheet1", record.source().sheet(), "来源必须保留 Sheet 名称");

        QuotationRecord quotation = new QuotationRecord(
                "供应商Ａ",
                "Material 01",
                "10 × 20",
                new BigDecimal("12.3400"),
                LocalDate.of(2026, 8, 30),
                source
        );
        assertEquals(LocalDate.of(2026, 8, 30), quotation.quotationDate(), "报价记录必须保留报价日期");
        assertEquals(record.key(), quotation.key(), "对账单和报价单必须生成同一类匹配键");

        rawFields.put("供应商名称", "被外部修改");
        assertEquals(" 供应商Ａ ", source.rawFields().get("供应商名称"), "来源字段必须防止外部修改");

        try {
            source.rawFields().put("单价", "1.00");
            throw new AssertionError("来源字段 Map 必须不可修改");
        } catch (UnsupportedOperationException expected) {
            // 预期行为
        }
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }
}

