package com.example.financeagent.cli;

import java.util.Set;

public final class Main {
    private static final Set<String> REQUIRED_OPTIONS = Set.of(
            "--reconciliation-dir",
            "--quotation-dir",
            "--output-dir"
    );

    private Main() {
    }

    public static void main(String[] args) {
        int exitCode = run(args);
        if (exitCode != 0) {
            System.err.println("缺少必填参数：--reconciliation-dir、--quotation-dir、--output-dir");
        }
        System.exit(exitCode);
    }

    public static int run(String[] args) {
        Set<String> providedOptions = java.util.Arrays.stream(args)
                .filter(REQUIRED_OPTIONS::contains)
                .collect(java.util.stream.Collectors.toSet());

        if (!providedOptions.containsAll(REQUIRED_OPTIONS)) {
            return 2;
        }

        return 0;
    }
}
