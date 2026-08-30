from __future__ import annotations

import re
from pathlib import Path

from document_service.models import DocumentRole, ParsedDocument
from document_service.parsers.common import build_record


class TextParser:
    def parse(self, path: Path, role: DocumentRole) -> ParsedDocument:
        resolved = path.resolve()
        content = resolved.read_text(encoding="utf-8-sig")
        return self.parse_content(content, resolved, role)

    def parse_content(
        self,
        content: str,
        path: Path,
        role: DocumentRole,
        *,
        page: int | None = None,
        document_type: str = "text",
    ) -> ParsedDocument:
        raw_fields: dict[str, str] = {}
        for line in content.splitlines():
            parts = re.split(r"\s*[:：]\s*", line.strip(), maxsplit=1)
            if len(parts) == 2 and parts[0]:
                raw_fields[parts[0]] = parts[1]
        record = build_record(raw_fields, role, path, page=page)
        records = [] if record is None else [record]
        return ParsedDocument(document_type=document_type, records=records, source=str(path.resolve()))
