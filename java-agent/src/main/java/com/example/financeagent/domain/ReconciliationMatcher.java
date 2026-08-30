package com.example.financeagent.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ReconciliationMatcher {
    public PriceComparison match(
            ReconciliationRecord record,
            List<QuotationRecord> quotations
    ) {
        Objects.requireNonNull(record, "record");
        Objects.requireNonNull(quotations, "quotations");

        if (record.reconciliationDate() == null) {
            return result(record, ReconciliationStatus.NEED_RECONCILIATION_DATE, null, null,
                    "对账单缺少对账日期，需要人工补充");
        }

        if (quotations.isEmpty()) {
            return result(record, ReconciliationStatus.QUOTATION_NOT_FOUND, null, null,
                    "报价目录中没有报价记录");
        }

        List<QuotationRecord> sameKey = quotations.stream()
                .filter(quotation -> record.key().equals(quotation.key()))
                .toList();
        if (sameKey.isEmpty()) {
            return result(record, ReconciliationStatus.KEY_NOT_MATCHED, null, null,
                    "没有供应商、物料名称和规格同时匹配的报价记录");
        }

        List<QuotationRecord> eligible = sameKey.stream()
                .filter(quotation -> quotation.quotationDate() != null)
                .filter(quotation -> !quotation.quotationDate().isAfter(record.reconciliationDate()))
                .toList();
        if (eligible.isEmpty()) {
            return result(record, ReconciliationStatus.QUOTATION_NOT_FOUND, null, null,
                    "没有报价日期不晚于对账日期的有效报价");
        }

        LocalDate latestDate = eligible.stream()
                .map(QuotationRecord::quotationDate)
                .max(Comparator.naturalOrder())
                .orElseThrow();
        List<QuotationRecord> latest = eligible.stream()
                .filter(quotation -> latestDate.equals(quotation.quotationDate()))
                .toList();
        if (latest.size() > 1) {
            return result(record, ReconciliationStatus.DUPLICATE_QUOTATION_VERSION, null, null,
                    "最新报价日期存在多个报价版本，需要人工审核");
        }

        QuotationRecord selected = latest.getFirst();
        BigDecimal difference = record.unitPrice().subtract(selected.unitPrice());
        if (record.unitPrice().compareTo(selected.unitPrice()) == 0) {
            return result(record, ReconciliationStatus.MATCHED, selected, difference, "单价一致");
        }

        return result(record, ReconciliationStatus.PRICE_MISMATCH, selected, difference, "单价不一致");
    }

    private static PriceComparison result(
            ReconciliationRecord record,
            ReconciliationStatus status,
            QuotationRecord selectedQuotation,
            BigDecimal difference,
            String reason
    ) {
        return new PriceComparison(record, status, selectedQuotation, difference, reason);
    }
}
