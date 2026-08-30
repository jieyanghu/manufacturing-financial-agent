from __future__ import annotations

from pathlib import Path

from pypdf import PdfReader

from document_service.models import DocumentRole, ParsedDocument
from document_service.parsers.text import TextParser


class PdfParser:
    def parse(self, path: Path, role: DocumentRole) -> ParsedDocument:
        resolved = path.resolve()
        records = []
        warnings = []
        reader = PdfReader(resolved)
        text_parser = TextParser()
        for page_number, page in enumerate(reader.pages, start=1):
            text = page.extract_text() or ""
            if not text.strip():
                warnings.append(f"第 {page_number} 页没有可提取文本，可能需要 OCR")
                continue
            page_result = text_parser.parse_content(
                text,
                resolved,
                role,
                page=page_number,
                document_type="pdf",
            )
            records.extend(page_result.records)
        return ParsedDocument(document_type="pdf", records=records, source=str(resolved), warnings=warnings)
