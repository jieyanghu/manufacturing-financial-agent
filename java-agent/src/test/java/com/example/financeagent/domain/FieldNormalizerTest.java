package com.example.financeagent.domain;

public final class FieldNormalizerTest {
    public static void main(String[] args) {
        assertEquals("abc 123", FieldNormalizer.normalize("  ＡＢＣ　１２３  "), "全角字符和空白应被标准化");
        assertEquals("material name", FieldNormalizer.normalize("Material   Name"), "大小写和连续空格应被标准化");
        assertEquals("", FieldNormalizer.normalize(null), "null 应被标准化为空字符串");
        assertEquals("", FieldNormalizer.normalize("   "), "纯空白应被标准化为空字符串");
    }

    private static void assertEquals(String expected, String actual, String message) {
        if (!expected.equals(actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }
}
