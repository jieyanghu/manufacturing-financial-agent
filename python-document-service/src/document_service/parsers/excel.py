from __future__ import annotations

from pathlib import Path

from openpyxl import load_workbook

from document_service.models import DocumentRole, ParsedDocument
from document_service.parsers.common import build_record


class ExcelParser:
    def parse(self, path: Path, role: DocumentRole) -> ParsedDocument:
        resolved = path.resolve()
        workbook = load_workbook(resolved, read_only=True, data_only=True)
        records = []
        try:
            for sheet in workbook.worksheets:
                rows = sheet.iter_rows(values_only=True)
                headers = next(rows, None)
                if not headers:
                    continue
                for values in rows:
                    raw_fields = {
                        str(header): value
                        for header, value in zip(headers, values, strict=False)
                        if header is not None
                    }
                    record = build_record(raw_fields, role, resolved, sheet=sheet.title)
                    if record is not None:
                        records.append(record)
        finally:
            workbook.close()
        return ParsedDocument(document_type="excel", records=records, source=str(resolved))
