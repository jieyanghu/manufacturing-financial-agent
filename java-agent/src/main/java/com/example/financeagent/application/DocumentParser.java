package com.example.financeagent.application;

import java.nio.file.Path;
import java.util.List;

@FunctionalInterface
public interface DocumentParser {
    List<ParsedDocumentRecord> parse(Path path, DocumentRole role, Path allowedRoot) throws Exception;
}
