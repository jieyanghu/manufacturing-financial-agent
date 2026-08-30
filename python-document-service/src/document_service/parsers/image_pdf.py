from __future__ import annotations

import json
from dataclasses import dataclass
from decimal import Decimal
from pathlib import Path
from typing import Callable, Iterable, Literal, Mapping, Protocol


@dataclass(frozen=True)
class OcrToken:
    page: int
    bbox: tuple[float, float, float, float]
    text: str
    confidence: Decimal


@dataclass(frozen=True)
class OcrResult:
    tokens: tuple[OcrToken, ...]


@dataclass(frozen=True)
class FieldCandidate:
    value: str
    page: int
    bbox: tuple[float, float, float, float]
    confidence: Decimal
    origin: Literal["ocr", "vision"] | str


class OcrAdapter(Protocol):
    def extract(self, path: Path) -> Iterable[OcrToken]: ...


class FixtureOcrAdapter:
    def __init__(self, fixture_path: Path) -> None:
        self.fixture_path = fixture_path

    def extract(self, path: Path) -> Iterable[OcrToken]:
        payload = json.loads(self.fixture_path.read_text(encoding="utf-8"))
        return tuple(_token_from_mapping(item) for item in payload["tokens"])


class PaddleOcrAdapter:
    """PaddleOCR 的协议边界，运行时注入实际页面识别后端。"""

    def __init__(
        self,
        backend: Callable[[Path], Iterable[Mapping[str, object]]] | None = None,
    ) -> None:
        self.backend = backend

    def extract(self, path: Path) -> Iterable[OcrToken]:
        if self.backend is None:
            raise RuntimeError(
                "PaddleOCR 后端尚未配置；请注入能返回 page、bbox、text、confidence 的识别函数"
            )
        return tuple(_token_from_mapping(item) for item in self.backend(path))


class ImagePdfParser:
    def __init__(self, adapter: OcrAdapter) -> None:
        self.adapter = adapter

    def parse(self, path: Path) -> OcrResult:
        return OcrResult(tokens=tuple(self.adapter.extract(path)))


def _token_from_mapping(item: Mapping[str, object]) -> OcrToken:
    bbox_values = item["bbox"]
    if not isinstance(bbox_values, (list, tuple)) or len(bbox_values) != 4:
        raise ValueError("OCR bbox 必须包含四个坐标值")
    return OcrToken(
        page=int(item["page"]),
        bbox=tuple(float(value) for value in bbox_values),
        text=str(item["text"]),
        confidence=Decimal(str(item["confidence"])),
    )
