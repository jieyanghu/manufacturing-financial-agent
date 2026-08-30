package com.example.financeagent.cli;

public final class MainSmokeTest {
    public static void main(String[] args) {
        int exitCode = Main.run(new String[0]);

        if (exitCode == 0) {
            throw new AssertionError("缺少必填目录参数时，CLI 必须返回非零退出码");
        }
    }
}
