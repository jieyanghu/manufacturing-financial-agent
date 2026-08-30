package com.example.financeagent.cli;

import java.net.URI;
import java.nio.file.Path;

@FunctionalInterface
public interface CliApplication {
    void execute(
            Path reconciliationDirectory,
            Path quotationDirectory,
            Path outputDirectory,
            URI documentServiceUri
    ) throws Exception;
}
