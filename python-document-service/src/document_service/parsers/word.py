from __future__ import annotations

from pathlib import Path

from docx import Document

from document_service.models import DocumentRole, ParsedDocument
from document_service.parsers.common import build_record


class WordParser:
    def parse(self, path: Path, role: DocumentRole) -> ParsedDocument:
        resolved = path.resolve()
        document = Document(resolved)
        records = []
        for table in document.tables:
            if not table.rows:
                continue
            headers = [cell.text.strip() for cell in table.rows[0].cells]
            for row in table.rows[1:]:
                raw_fields = {
                    header: cell.text.strip()
                    for header, cell in zip(headers, row.cells, strict=False)
                    if header
                }
                record = build_record(raw_fields, role, resolved)
                if record is not None:
                    records.append(record)
        return ParsedDocument(document_type="word", records=records, source=str(resolved))
