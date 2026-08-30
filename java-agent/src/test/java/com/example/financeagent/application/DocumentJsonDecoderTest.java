package com.example.financeagent.application;

import java.math.BigDecimal;
import java.util.List;

public final class DocumentJsonDecoderTest {
    public static void main(String[] args) throws Exception {
        String json = """
                {
                  "document_type": "excel",
                  "records": [{
                    "supplier_name": "供应商A",
                    "material_name": "M-01",
                    "specification": "10x20",
                    "unit_price": "12.3400",
                    "document_date": "2026-08-30",
                    "source": {
                      "file_name": "quotation.xlsx",
                      "absolute_path": "E:\\\\data\\\\quotation.xlsx",
                      "page": null,
                      "sheet": "报价明细"
                    },
                    "raw_fields": {"单价": "12.3400"},
                    "confidence": "0.98"
                  }],
                  "source": "E:\\\\data\\\\quotation.xlsx",
                  "warnings": []
                }
                """;

        List<ParsedDocumentRecord> records = new DocumentJsonDecoder().decode(json, DocumentRole.QUOTATION);

        assertEquals(1, records.size(), "必须解码一条记录");
        ParsedDocumentRecord record = records.getFirst();
        assertEquals("供应商A", record.supplierName(), "必须保留供应商名称");
        assertEquals(new BigDecimal("12.3400"), record.unitPrice(), "必须保留十进制单价");
        assertEquals("2026-08-30", record.documentDate().toString(), "必须解析文档日期");
        assertEquals("报价明细", record.source().sheet(), "必须保留 Sheet 来源");
        assertEquals("12.3400", record.source().rawFields().get("单价"), "必须保留原始字段");
        assertEquals(new BigDecimal("0.98"), record.source().confidence(), "必须保留置信度");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }
}