package com.example.financeagent.application;

import com.example.financeagent.domain.SourceRef;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public record ParsedDocumentRecord(
        String supplierName,
        String materialName,
        String specification,
        BigDecimal unitPrice,
        LocalDate documentDate,
        SourceRef source
) {
    public ParsedDocumentRecord {
        supplierName = Objects.requireNonNull(supplierName, "supplierName");
        materialName = Objects.requireNonNull(materialName, "materialName");
        specification = Objects.requireNonNull(specification, "specification");
        unitPrice = Objects.requireNonNull(unitPrice, "unitPrice");
        source = Objects.requireNonNull(source, "source");
    }
}
