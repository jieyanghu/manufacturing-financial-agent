from decimal import Decimal
from pathlib import Path

from document_service.extraction.reconcile import ExtractionReconciler
from document_service.extraction.vision import VisionExtractor
from document_service.parsers.image_pdf import (
    FieldCandidate,
    FixtureOcrAdapter,
    ImagePdfParser,
)

FIXTURES = Path(__file__).parent / "fixtures"


def test_image_pdf_parser_preserves_page_bbox_and_confidence() -> None:
    parser = ImagePdfParser(FixtureOcrAdapter(FIXTURES / "ocr_sample.json"))

    result = parser.parse(Path("scanned-quotation.pdf"))

    assert len(result.tokens) == 5
    price_token = result.tokens[3]
    assert price_token.page == 2
    assert price_token.bbox == (10.0, 10.0, 120.0, 30.0)
    assert price_token.text == "单价: 12.50"
    assert price_token.confidence == Decimal("0.96")


def test_vision_extractor_returns_structured_candidates_with_source_positions() -> None:
    tokens = ImagePdfParser(FixtureOcrAdapter(FIXTURES / "ocr_sample.json")).parse(
        Path("scanned-quotation.pdf")
    ).tokens

    fields = VisionExtractor().extract(tokens, "quotation")

    assert fields["unit_price"].value == "12.50"
    assert fields["unit_price"].page == 2
    assert fields["unit_price"].bbox == (10.0, 10.0, 120.0, 30.0)


def test_reconciler_accepts_matching_ocr_and_vision_values() -> None:
    ocr = {"unit_price": candidate("12.50", "0.96", "ocr")}
    vision = {"unit_price": candidate("12.50", "0.93", "vision")}

    result = ExtractionReconciler().reconcile(ocr, vision)

    assert result.fields["unit_price"].value == "12.50"
    assert result.warnings == []


def test_reconciler_flags_conflicting_unit_price_without_selecting_one() -> None:
    ocr = {"unit_price": candidate("12.50", "0.96", "ocr")}
    vision = {"unit_price": candidate("12.60", "0.94", "vision")}

    result = ExtractionReconciler().reconcile(ocr, vision)

    assert "unit_price" not in result.fields
    assert [warning.code for warning in result.warnings] == ["PARSE_CONFLICT"]


def test_reconciler_flags_low_confidence_without_silently_accepting_value() -> None:
    ocr = {"unit_price": candidate("12.50", "0.55", "ocr")}
    vision = {"unit_price": candidate("12.50", "0.58", "vision")}

    result = ExtractionReconciler(minimum_confidence=Decimal("0.80")).reconcile(ocr, vision)

    assert "unit_price" not in result.fields
    assert [warning.code for warning in result.warnings] == ["LOW_CONFIDENCE"]


def candidate(value: str, confidence: str, origin: str) -> FieldCandidate:
    return FieldCandidate(
        value=value,
        page=1,
        bbox=(10.0, 10.0, 100.0, 30.0),
        confidence=Decimal(confidence),
        origin=origin,
    )