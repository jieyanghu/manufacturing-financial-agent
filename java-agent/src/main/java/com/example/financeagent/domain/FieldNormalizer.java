package com.example.financeagent.domain;

import java.text.Normalizer;
import java.util.Locale;

public final class FieldNormalizer {
    private FieldNormalizer() {
    }

    public static String normalize(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC);
        return normalized
                .strip()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }
}
