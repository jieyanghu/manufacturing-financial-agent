from pathlib import Path

from fastapi import FastAPI, HTTPException

from document_service.models import ParseRequest, ParsedDocument
from document_service.parsers.excel import ExcelParser
from document_service.parsers.pdf import PdfParser
from document_service.parsers.text import TextParser
from document_service.parsers.word import WordParser

app = FastAPI(title="Finance Document Service", version="v1")

PARSERS = {
    ".xlsx": ExcelParser(),
    ".docx": WordParser(),
    ".txt": TextParser(),
    ".pdf": PdfParser(),
}


@app.get("/health")
def health() -> dict[str, str]:
    return {
        "status": "ok",
        "service": "document-service",
        "version": "v1",
    }


@app.post("/api/v1/parse", response_model=ParsedDocument)
def parse_document(request: ParseRequest) -> ParsedDocument:
    allowed_root = Path(request.allowed_root).resolve()
    requested_path = Path(request.path).resolve()

    if not allowed_root.is_dir():
        raise HTTPException(status_code=400, detail="allowed_root 必须是已存在的目录")
    if not requested_path.is_relative_to(allowed_root):
        raise HTTPException(status_code=403, detail="请求文件不在允许的任务目录内")
    if not requested_path.is_file():
        raise HTTPException(status_code=404, detail="请求文件不存在")

    parser = PARSERS.get(requested_path.suffix.lower())
    if parser is None:
        raise HTTPException(status_code=415, detail="不支持的文件类型")
    return parser.parse(requested_path, request.document_role)
