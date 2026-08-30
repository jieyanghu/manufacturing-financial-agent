package com.example.financeagent.cli;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

public final class MainSmokeTest {
    public static void main(String[] args) throws Exception {
        rejectsMissingRequiredDirectories();
        forwardsValidatedArgumentsToApplication();
    }

    private static void rejectsMissingRequiredDirectories() {
        int exitCode = Main.run(new String[0]);
        if (exitCode == 0) {
            throw new AssertionError("缺少必填目录参数时，CLI 必须返回非零退出码");
        }
    }

    private static void forwardsValidatedArgumentsToApplication() throws Exception {
        Path root = Files.createTempDirectory("finance-cli");
        Path reconciliation = Files.createDirectory(root.resolve("reconciliation"));
        Path quotation = Files.createDirectory(root.resolve("quotation"));
        Path output = root.resolve("output");
        AtomicReference<URI> serviceUri = new AtomicReference<>();

        int exitCode = Main.run(new String[] {
                "--reconciliation-dir", reconciliation.toString(),
                "--quotation-dir", quotation.toString(),
                "--output-dir", output.toString(),
                "--document-service-url", "http://127.0.0.1:9000"
        }, (reconciliationDir, quotationDir, outputDir, documentServiceUri) -> {
            assertEquals(reconciliation.toAbsolutePath(), reconciliationDir, "必须传递对账单目录");
            assertEquals(quotation.toAbsolutePath(), quotationDir, "必须传递报价单目录");
            assertEquals(output.toAbsolutePath(), outputDir, "必须传递输出目录");
            serviceUri.set(documentServiceUri);
        });

        assertEquals(0, exitCode, "应用层执行成功时 CLI 必须返回 0");
        assertEquals(URI.create("http://127.0.0.1:9000"), serviceUri.get(), "必须传递文档服务地址");
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        if (!java.util.Objects.equals(expected, actual)) {
            throw new AssertionError(message + "，期望=" + expected + "，实际=" + actual);
        }
    }
}