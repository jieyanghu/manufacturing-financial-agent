from __future__ import annotations

import json
import sys
from pathlib import Path

from openpyxl import load_workbook


def rows(path: Path) -> list[dict[str, object]]:
    workbook = load_workbook(path, read_only=True, data_only=True)
    try:
        sheet = workbook.active
        values = list(sheet.iter_rows(values_only=True))
    finally:
        workbook.close()
    headers = [str(value) for value in values[0]]
    return [dict(zip(headers, row, strict=True)) for row in values[1:]]


def main() -> None:
    output = Path(sys.argv[1])
    report_rows = rows(output / "reconciliation-report.xlsx")
    review_rows = rows(output / "review-required.xlsx")

    assert len(report_rows) == 3, report_rows
    assert {row["核验结果"] for row in report_rows} == {
        "MATCHED",
        "PRICE_MISMATCH",
        "NEED_RECONCILIATION_DATE",
    }
    matched = next(row for row in report_rows if row["核验结果"] == "MATCHED")
    assert str(matched["报价单价"]) == "12.50"
    assert matched["报价来源文件"] == "m01-latest.txt"
    assert "m01-future.txt" not in str(matched["报价来源完整路径"])

    assert len(review_rows) == 2, review_rows
    assert {row["核验结果"] for row in review_rows} == {
        "PRICE_MISMATCH",
        "NEED_RECONCILIATION_DATE",
    }

    audit_lines = (output / "audit.jsonl").read_text(encoding="utf-8").splitlines()
    assert audit_lines
    events = [json.loads(line) for line in audit_lines]
    assert events[0]["type"] == "TASK_STARTED"
    assert events[-1]["type"] == "TASK_COMPLETED"
    assert [event["sequence"] for event in events] == list(range(1, len(events) + 1))


if __name__ == "__main__":
    main()