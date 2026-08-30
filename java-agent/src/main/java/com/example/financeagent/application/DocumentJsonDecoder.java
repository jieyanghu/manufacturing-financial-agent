package com.example.financeagent.application;

import com.example.financeagent.domain.SourceRef;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class DocumentJsonDecoder implements DocumentResponseDecoder {
    @Override
    public List<ParsedDocumentRecord> decode(String json, DocumentRole role) {
        Map<String, Object> root = object(new JsonParser(json).parse());
        List<ParsedDocumentRecord> decoded = new ArrayList<>();
        for (Object item : array(root.get("records"))) {
            Map<String, Object> record = object(item);
            Map<String, Object> source = object(record.get("source"));
            Map<String, String> rawFields = new LinkedHashMap<>();
            for (var entry : object(record.get("raw_fields")).entrySet()) {
                rawFields.put(entry.getKey(), text(entry.getValue()));
            }
            Object dateValue = record.get("document_date");
            Object pageValue = source.get("page");
            decoded.add(new ParsedDocumentRecord(
                    text(record.get("supplier_name")),
                    text(record.get("material_name")),
                    text(record.get("specification")),
                    new BigDecimal(text(record.get("unit_price"))),
                    dateValue == null ? null : LocalDate.parse(text(dateValue)),
                    new SourceRef(
                            text(source.get("file_name")),
                            Path.of(text(source.get("absolute_path"))),
                            pageValue == null ? null : Integer.valueOf(text(pageValue)),
                            source.get("sheet") == null ? null : text(source.get("sheet")),
                            rawFields,
                            new BigDecimal(text(record.getOrDefault("confidence", "1")))
                    )
            ));
        }
        return List.copyOf(decoded);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("JSON 值不是对象");
        }
        return (Map<String, Object>) value;
    }

    @SuppressWarnings("unchecked")
    private static List<Object> array(Object value) {
        if (!(value instanceof List<?>)) {
            throw new IllegalArgumentException("JSON 值不是数组");
        }
        return (List<Object>) value;
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private static final class JsonParser {
        private final String input;
        private int position;

        private JsonParser(String input) {
            this.input = java.util.Objects.requireNonNull(input, "input");
        }

        private Object parse() {
            Object value = parseValue();
            skipWhitespace();
            if (position != input.length()) {
                throw error("JSON 末尾存在多余内容");
            }
            return value;
        }

        private Object parseValue() {
            skipWhitespace();
            if (position >= input.length()) {
                throw error("JSON 意外结束");
            }
            return switch (input.charAt(position)) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> parseNumber();
            };
        }

        private Map<String, Object> parseObject() {
            expect('{');
            Map<String, Object> values = new LinkedHashMap<>();
            skipWhitespace();
            if (consume('}')) {
                return values;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                values.put(key, parseValue());
                skipWhitespace();
                if (consume('}')) {
                    return values;
                }
                expect(',');
            }
        }

        private List<Object> parseArray() {
            expect('[');
            List<Object> values = new ArrayList<>();
            skipWhitespace();
            if (consume(']')) {
                return values;
            }
            while (true) {
                values.add(parseValue());
                skipWhitespace();
                if (consume(']')) {
                    return values;
                }
                expect(',');
            }
        }

        private String parseString() {
            expect('"');
            StringBuilder value = new StringBuilder();
            while (position < input.length()) {
                char current = input.charAt(position++);
                if (current == '"') {
                    return value.toString();
                }
                if (current != '\\') {
                    value.append(current);
                    continue;
                }
                if (position >= input.length()) {
                    throw error("字符串转义不完整");
                }
                char escaped = input.charAt(position++);
                switch (escaped) {
                    case '"', '\\', '/' -> value.append(escaped);
                    case 'b' -> value.append('\b');
                    case 'f' -> value.append('\f');
                    case 'n' -> value.append('\n');
                    case 'r' -> value.append('\r');
                    case 't' -> value.append('\t');
                    case 'u' -> value.append(parseUnicode());
                    default -> throw error("不支持的字符串转义");
                }
            }
            throw error("字符串没有结束引号");
        }

        private char parseUnicode() {
            if (position + 4 > input.length()) {
                throw error("Unicode 转义不完整");
            }
            String hex = input.substring(position, position + 4);
            position += 4;
            try {
                return (char) Integer.parseInt(hex, 16);
            } catch (NumberFormatException error) {
                throw error("Unicode 转义无效");
            }
        }

        private Object parseNumber() {
            int start = position;
            while (position < input.length()
                    && "-+0123456789.eE".indexOf(input.charAt(position)) >= 0) {
                position++;
            }
            if (start == position) {
                throw error("无法识别 JSON 值");
            }
            return new BigDecimal(input.substring(start, position));
        }

        private Object parseLiteral(String literal, Object value) {
            if (!input.startsWith(literal, position)) {
                throw error("JSON 字面量无效");
            }
            position += literal.length();
            return value;
        }

        private boolean consume(char expected) {
            if (position < input.length() && input.charAt(position) == expected) {
                position++;
                return true;
            }
            return false;
        }

        private void expect(char expected) {
            if (!consume(expected)) {
                throw error("期望字符 " + expected);
            }
        }

        private void skipWhitespace() {
            while (position < input.length() && Character.isWhitespace(input.charAt(position))) {
                position++;
            }
        }

        private IllegalArgumentException error(String message) {
            return new IllegalArgumentException(message + "，位置=" + position);
        }
    }
}
