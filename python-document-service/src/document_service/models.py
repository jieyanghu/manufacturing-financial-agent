from __future__ import annotations

from datetime import date
from decimal import Decimal
from typing import Literal

from pydantic import BaseModel, Field

DocumentRole = Literal["quotation", "reconciliation"]


class SourceInfo(BaseModel):
    file_name: str
    absolute_path: str
    page: int | None = None
    sheet: str | None = None


class ParsedRecord(BaseModel):
    supplier_name: str
    material_name: str
    specification: str
    unit_price: Decimal
    document_date: date | None
    source: SourceInfo
    raw_fields: dict[str, str]
    confidence: Decimal = Decimal("1")


class ParsedDocument(BaseModel):
    document_type: str
    records: list[ParsedRecord]
    source: str
    warnings: list[str] = Field(default_factory=list)


class ParseRequest(BaseModel):
    path: str
    allowed_root: str
    document_role: DocumentRole
