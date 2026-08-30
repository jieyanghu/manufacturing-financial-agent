package com.example.financeagent.domain;

public record RecordKey(
        String supplier,
        String material,
        String specification
) {
    public static RecordKey of(String supplier, String material, String specification) {
        return new RecordKey(
                FieldNormalizer.normalize(supplier),
                FieldNormalizer.normalize(material),
                FieldNormalizer.normalize(specification)
        );
    }
}
