from __future__ import annotations

import re
from typing import Iterable

from document_service.models import DocumentRole
from document_service.parsers.common import ALIASES, normalize_header
from document_service.parsers.image_pdf import FieldCandidate, OcrToken


class VisionExtractor:
    """将 OCR token 转换为带来源位置的字段候选值。"""

    def extract(
        self,
        tokens: Iterable[OcrToken],
        document_role: DocumentRole,
    ) -> dict[str, FieldCandidate]:
        fields: dict[str, FieldCandidate] = {}
        for token in tokens:
            parts = re.split(r"\s*[:：]\s*", token.text.strip(), maxsplit=1)
            if len(parts) != 2:
                continue
            field_name = self._field_name(parts[0], document_role)
            if field_name is None:
                continue
            fields[field_name] = FieldCandidate(
                value=parts[1].strip(),
                page=token.page,
                bbox=token.bbox,
                confidence=token.confidence,
                origin="vision",
            )
        return fields

    @staticmethod
    def _field_name(raw_name: str, document_role: DocumentRole) -> str | None:
        normalized = normalize_header(raw_name)
        names = ("supplier_name", "material_name", "specification", "unit_price")
        for name in names:
            if normalized in ALIASES[name]:
                return name
        date_name = f"{document_role}_date"
        if normalized in ALIASES[date_name] or normalized in ALIASES["generic_date"]:
            return "document_date"
        return None
