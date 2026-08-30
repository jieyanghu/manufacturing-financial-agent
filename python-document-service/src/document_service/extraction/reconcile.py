from __future__ import annotations

from dataclasses import dataclass
from decimal import Decimal, InvalidOperation

from document_service.parsers.image_pdf import FieldCandidate


@dataclass(frozen=True)
class ExtractionWarning:
    code: str
    field: str
    message: str


@dataclass(frozen=True)
class ReconciledExtraction:
    fields: dict[str, FieldCandidate]
    warnings: list[ExtractionWarning]


class ExtractionReconciler:
    def __init__(self, minimum_confidence: Decimal = Decimal("0.80")) -> None:
        self.minimum_confidence = minimum_confidence

    def reconcile(
        self,
        ocr: dict[str, FieldCandidate],
        vision: dict[str, FieldCandidate],
    ) -> ReconciledExtraction:
        accepted: dict[str, FieldCandidate] = {}
        warnings: list[ExtractionWarning] = []
        for field in sorted(set(ocr) | set(vision)):
            ocr_candidate = ocr.get(field)
            vision_candidate = vision.get(field)
            candidates = [value for value in (ocr_candidate, vision_candidate) if value is not None]

            if len(candidates) == 2 and not self._same_value(field, candidates[0].value, candidates[1].value):
                warnings.append(ExtractionWarning(
                    code="PARSE_CONFLICT",
                    field=field,
                    message=f"OCR 与视觉抽取的 {field} 不一致",
                ))
                continue

            best = max(candidates, key=lambda candidate: candidate.confidence)
            if best.confidence < self.minimum_confidence:
                warnings.append(ExtractionWarning(
                    code="LOW_CONFIDENCE",
                    field=field,
                    message=f"{field} 的抽取置信度低于阈值",
                ))
                continue
            accepted[field] = best
        return ReconciledExtraction(fields=accepted, warnings=warnings)

    @staticmethod
    def _same_value(field: str, first: str, second: str) -> bool:
        if field == "unit_price":
            try:
                return Decimal(first).compare(Decimal(second)) == Decimal("0")
            except InvalidOperation:
                return first.strip() == second.strip()
        return first.strip() == second.strip()
