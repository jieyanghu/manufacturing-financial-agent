package com.example.financeagent.application;

import java.util.List;

@FunctionalInterface
public interface DocumentResponseDecoder {
    List<ParsedDocumentRecord> decode(String json, DocumentRole role) throws Exception;
}
