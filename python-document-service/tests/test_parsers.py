from __future__ import annotations

import asyncio
from decimal import Decimal
from pathlib import Path

import httpx
from reportlab.pdfgen import canvas

from document_service.api import app
from document_service.parsers.excel import ExcelParser
from document_service.parsers.pdf import PdfParser
from document_service.parsers.text import TextParser
from document_service.parsers.word import WordParser

FIXTURES = Path(__file__).parent / "fixtures"


def test_excel_parser_extracts_quotation_with_sheet_source() -> None:
    path = FIXTURES / "quotation.xlsx"

    result = ExcelParser().parse(path, "quotation")

    assert result.document_type == "excel"
    assert len(result.records) == 1
    record = result.records[0]
    assert record.supplier_name == "供应商A"
    assert record.material_name == "M-01"
    assert record.specification == "10x20"
    assert record.unit_price == Decimal("12.3400")
    assert record.document_date.isoformat() == "2026-08-30"
    assert record.source.file_name == "quotation.xlsx"
    assert record.source.sheet == "报价明细"
    assert record.source.page is None
    assert record.raw_fields["单价"] == "12.3400"


def test_word_parser_extracts_reconciliation_table() -> None:
    path = FIXTURES / "reconciliation.docx"

    result = WordParser().parse(path, "reconciliation")

    record = result.records[0]
    assert result.document_type == "word"
    assert record.supplier_name == "供应商B"
    assert record.unit_price == Decimal("8.50")
    assert record.document_date.isoformat() == "2026-08-31"
    assert record.source.file_name == "reconciliation.docx"


def test_text_and_pdf_parsers_extract_key_value_fields(tmp_path: Path) -> None:
    text_path = tmp_path / "quotation.txt"
    text_path.write_text(
        "供应商名称: 供应商C\n物料名称: M-03\n规格: S\n单价: 6.25\n报价日期: 2026-08-29",
        encoding="utf-8",
    )
    text_result = TextParser().parse(text_path, "quotation")
    assert text_result.records[0].unit_price == Decimal("6.25")

    pdf_path = tmp_path / "quotation.pdf"
    pdf = canvas.Canvas(str(pdf_path))
    for index, line in enumerate([
        "Supplier: Supplier D",
        "Material: M-04",
        "Specification: L",
        "Unit Price: 7.75",
        "Quotation Date: 2026-08-28",
    ]):
        pdf.drawString(72, 760 - index * 20, line)
    pdf.save()

    pdf_result = PdfParser().parse(pdf_path, "quotation")
    assert pdf_result.records[0].supplier_name == "Supplier D"
    assert pdf_result.records[0].unit_price == Decimal("7.75")
    assert pdf_result.records[0].source.page == 1


def test_parse_api_rejects_file_outside_allowed_root(tmp_path: Path) -> None:
    allowed_root = tmp_path / "allowed"
    allowed_root.mkdir()
    outside = tmp_path / "outside.txt"
    outside.write_text("单价: 1.00", encoding="utf-8")

    async def request() -> httpx.Response:
        transport = httpx.ASGITransport(app=app)
        async with httpx.AsyncClient(transport=transport, base_url="http://test") as client:
            return await client.post(
                "/api/v1/parse",
                json={
                    "path": str(outside),
                    "allowed_root": str(allowed_root),
                    "document_role": "quotation",
                },
            )

    response = asyncio.run(request())
    assert response.status_code == 403


def test_parse_api_returns_structured_document_for_allowed_file(tmp_path: Path) -> None:
    allowed_root = tmp_path / "allowed"
    allowed_root.mkdir()
    quotation = allowed_root / "quotation.txt"
    quotation.write_text(
        "供应商名称: 供应商E\n物料名称: M-05\n规格: XL\n单价: 9.90\n报价日期: 2026-08-27",
        encoding="utf-8",
    )

    async def request() -> httpx.Response:
        transport = httpx.ASGITransport(app=app)
        async with httpx.AsyncClient(transport=transport, base_url="http://test") as client:
            return await client.post(
                "/api/v1/parse",
                json={
                    "path": str(quotation),
                    "allowed_root": str(allowed_root),
                    "document_role": "quotation",
                },
            )

    response = asyncio.run(request())
    assert response.status_code == 200
    payload = response.json()
    assert payload["document_type"] == "text"
    assert payload["records"][0]["unit_price"] == "9.90"