package com.example.financeagent.domain;

public final class RecordKeyTest {
    public static void main(String[] args) {
        RecordKey first = RecordKey.of(" 供应商Ａ ", "Material 01", " 10 × 20 ");
        RecordKey second = RecordKey.of("供应商a", "material 01", "10 × 20");

        if (!first.equals(second)) {
            throw new AssertionError("内容等价的供应商、物料和规格必须生成相同匹配键");
        }

        if (first.equals(RecordKey.of("其他供应商", "material 01", "10 × 20"))) {
            throw new AssertionError("供应商不同的记录不能生成相同匹配键");
        }
    }
}
