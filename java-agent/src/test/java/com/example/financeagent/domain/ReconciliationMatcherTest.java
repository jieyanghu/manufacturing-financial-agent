package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ReconciliationMatcherTest {
    private static final SourceRef SOURCE = new SourceRef(
            "source.xlsx",
            Path.of("source.xlsx").toAbsolutePath(),
            null,
            "Sheet1",
            Map.of(),
            BigDecimal.ONE
    );

    public static void main(String[] args) {
        selectsLatestEligibleQuotationAndMatchesScaleIndependently();
        excludesFutureQuotationAndReportsMismatch();
        requestsDateWhenReconciliationDateIsMissing();
        reportsMissingAndUnmatchedQuotation();
        reportsDuplicateLatestQuotationVersion();
    }

    private static void selectsLatestEligibleQuotationAndMatchesScaleIndependently() {
        ReconciliationRecord reconciliation = reconciliation("12.3400", LocalDate.of(2026, 8, 20));
        QuotationRecord older = quotation("11.00", LocalDate.of(2026, 7, 1));
        QuotationRecord latest = quotation("12.34", LocalDate.of(2026, 8, 15));

        PriceComparison result = new ReconciliationMatcher().match(reconciliation, List.of(older, latest));

        assertEquals(ReconciliationStatus.MATCHED, result.status(), "应选择日期最新且不晚于对账日期的报价");
        assertEquals(latest, result.selectedQuotation(), "必须返回被选中的报价来源");
        assertDecimalEquals("0", result.difference(), "数值相等但精度位数不同仍应视为一致");
    }

    private static void excludesFutureQuotationAndReportsMismatch() {
        ReconciliationRecord reconciliation = reconciliation("12.50", LocalDate.of(2026, 8, 20));
        QuotationRecord eligible = quotation("12.00", LocalDate.of(2026, 8, 15));
        QuotationRecord future = quotation("12.50", LocalDate.of(2026, 8, 21));

        PriceComparison result = new ReconciliationMatcher().match(reconciliation, List.of(eligible, future));

        assertEquals(ReconciliationStatus.PRICE_MISMATCH, result.status(), "未来报价不得参与本次对账");
        assertEquals(eligible, result.selectedQuotation(), "必须选择有效日期范围内的报价");
        assertDecimalEquals("0.50", result.difference(), "差额应为对账单价减报价单价");
    }

    private static void requestsDateWhenReconciliationDateIsMissing() {
        PriceComparison result = new ReconciliationMatcher().match(reconciliation("12.50", null), List.of());

        assertEquals(ReconciliationStatus.NEED_RECONCILIATION_DATE, result.status(), "缺少对账日期时必须暂停并要求人工补充");
    }

    private static void reportsMissingAndUnmatchedQuotation() {
        ReconciliationRecord reconciliation = reconciliation("12.50", LocalDate.of(2026, 8, 20));
        PriceComparison empty = new ReconciliationMatcher().match(reconciliation, List.of());
        assertEquals(ReconciliationStatus.QUOTATION_NOT_FOUND, empty.status(), "没有报价记录时应报告未找到报价");

        QuotationRecord otherMaterial = new QuotationRecord(
                "供应商A", "其他物料", "10x20", new BigDecimal("12.50"),
                LocalDate.of(2026, 8, 10), SOURCE
        );
        PriceComparison unmatched = new ReconciliationMatcher().match(reconciliation, List.of(otherMaterial));
        assertEquals(ReconciliationStatus.KEY_NOT_MATCHED, unmatched.status(), "存在报价但匹配键不同时应单独报告");
    }

    private static void reportsDuplicateLatestQuotationVersion() {
        ReconciliationRecord reconciliation = reconciliation("12.50", LocalDate.of(2026, 8, 20));
        QuotationRecord first = quotation("12.50", LocalDate.of(2026, 8, 15));
        QuotationRecord second = quotation("12.60", LocalDate.of(2026, 8, 15));

        PriceComparison result = new ReconciliationMatcher().match(reconciliation, List.of(first, second));

        assertEquals(ReconciliationStatus.DUPLICATE_QUOTATION_VERSION, result.status(), "同一最新日期存在多个报价时必须转人工审核");
    }

    private static ReconciliationRecord reconciliation(String price, LocalDate date) {
        return new ReconciliationRecord(
                "供应商Ａ", "Material 01", "10x20", new BigDecimal(price), date, SOURCE
        );
    }

    private static QuotationRecord quotation(String price, LocalDate date) {
        return new QuotationRecord(
                "供应商a", "material 01", "10x20", new BigDecimal(price), date, SOURCE
        );
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }

    private static void assertDecimalEquals(String expected, BigDecimal actual, String message) {
        if (actual == null || new BigDecimal(expected).compareTo(actual) != 0) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }
}
