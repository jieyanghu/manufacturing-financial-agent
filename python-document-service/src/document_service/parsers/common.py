from __future__ import annotations

import re
import unicodedata
from datetime import date, datetime
from decimal import Decimal, InvalidOperation
from pathlib import Path
from typing import Any

from document_service.models import DocumentRole, ParsedRecord, SourceInfo

ALIASES = {
    "supplier_name": {"供应商", "供应商名称", "supplier", "suppliername"},
    "material_name": {"物料", "物料名称", "品名", "material", "materialname"},
    "specification": {"规格", "型号", "specification", "spec", "model"},
    "unit_price": {"单价", "含税单价", "报价单价", "unitprice", "price"},
    "quotation_date": {"报价日期", "生效日期", "quotationdate", "effectivedate"},
    "reconciliation_date": {"对账日期", "账单日期", "reconciliationdate", "statementdate"},
    "generic_date": {"日期", "date"},
}


def normalize_header(value: Any) -> str:
    text = unicodedata.normalize("NFKC", str(value or "")).strip().lower()
    return re.sub(r"[\s_\-]+", "", text)


def field_value(raw_fields: dict[str, Any], name: str) -> Any | None:
    aliases = ALIASES[name]
    for header, value in raw_fields.items():
        if normalize_header(header) in aliases:
            return value
    return None


def parse_date(value: Any | None) -> date | None:
    if value is None or str(value).strip() == "":
        return None
    if isinstance(value, datetime):
        return value.date()
    if isinstance(value, date):
        return value
    text = str(value).strip()
    for pattern in ("%Y-%m-%d", "%Y/%m/%d", "%Y.%m.%d", "%Y年%m月%d日"):
        try:
            return datetime.strptime(text, pattern).date()
        except ValueError:
            continue
    return None


def parse_decimal(value: Any) -> Decimal:
    text = str(value).strip().replace(",", "")
    text = re.sub(r"[￥¥$]", "", text)
    try:
        return Decimal(text)
    except InvalidOperation as error:
        raise ValueError(f"无法解析单价：{value}") from error


def build_record(
    raw_fields: dict[str, Any],
    role: DocumentRole,
    path: Path,
    *,
    page: int | None = None,
    sheet: str | None = None,
) -> ParsedRecord | None:
    supplier = field_value(raw_fields, "supplier_name")
    material = field_value(raw_fields, "material_name")
    specification = field_value(raw_fields, "specification")
    price = field_value(raw_fields, "unit_price")
    if any(value is None or str(value).strip() == "" for value in (supplier, material, specification, price)):
        return None

    role_date = field_value(raw_fields, f"{role}_date")
    document_date = parse_date(role_date if role_date is not None else field_value(raw_fields, "generic_date"))
    raw_strings = {str(key): "" if value is None else str(value) for key, value in raw_fields.items()}
    return ParsedRecord(
        supplier_name=str(supplier).strip(),
        material_name=str(material).strip(),
        specification=str(specification).strip(),
        unit_price=parse_decimal(price),
        document_date=document_date,
        source=SourceInfo(
            file_name=path.name,
            absolute_path=str(path.resolve()),
            page=page,
            sheet=sheet,
        ),
        raw_fields=raw_strings,
    )
