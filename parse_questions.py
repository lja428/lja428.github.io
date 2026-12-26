#!/usr/bin/env python3
"""把《电机拖动及应用》期末总复习 Word 题库解析为 questions.json。

用法:
    python3 parse_questions.py <题库.docx> [输出.json]

依赖: python-docx
"""
import json
import re
import sys
from pathlib import Path

from docx import Document


def parse_docx(path: Path) -> list[dict]:
    doc = Document(str(path))
    questions: list[dict] = []
    cur: dict | None = None

    def finish():
        nonlocal cur
        if cur and cur.get("stem") and cur.get("options") and cur.get("answer"):
            questions.append(cur)
        cur = None

    for para in doc.paragraphs:
        style = para.style.name if para.style is not None else ""
        text = para.text.strip()
        if not text:
            continue

        if style == "题干":
            finish()
            m = re.match(r"^(\d+)\s*[.、．]\s*(.*)$", text, re.S)
            if not m:
                raise ValueError(f"题干缺少题号: {text[:80]}")
            cur = {
                "id": int(m.group(1)),
                "type": "single",
                "stem": m.group(2).strip(),
                "options": [],
                "answer": "",
                "answerText": "",
                "explanation": "",
            }

        elif style == "选项" and cur is not None:
            m = re.match(r"^([A-H])\s*[.、．]\s*(.*)$", text, re.S)
            if not m:
                raise ValueError(f"选项格式异常: {text[:80]}")
            cur["options"].append({"key": m.group(1), "text": m.group(2).strip()})

        elif style == "答案" and cur is not None:
            m = re.match(r"^【答案】\s*([A-H]+)\s*[　\s]*(.*)$", text, re.S)
            if not m:
                raise ValueError(f"答案格式异常: {text[:80]}")
            cur["answer"] = m.group(1).strip()
            cur["answerText"] = m.group(2).strip()

        elif style == "解析" and cur is not None:
            body = re.sub(r"^【解析】\s*", "", text).strip()
            if not body or body.startswith("此题ChatGPT"):
                continue
            cur["explanation"] = (cur["explanation"] + "\n" + body).strip() if cur["explanation"] else body

    finish()
    return questions


def validate(questions: list[dict]) -> list[str]:
    errors: list[str] = []
    ids = [q["id"] for q in questions]
    if len(questions) != 400:
        errors.append(f"题目数量不是 400，而是 {len(questions)}")
    if len(set(ids)) != len(ids):
        errors.append("存在重复题号")
    missing = [i for i in range(1, 401) if i not in set(ids)]
    if missing:
        errors.append(f"缺少题号: {missing[:20]}")
    for q in questions:
        keys = [o["key"] for o in q["options"]]
        if len(keys) < 2:
            errors.append(f"第 {q['id']} 题选项不足")
        if q["answer"] and any(c not in keys for c in q["answer"]):
            errors.append(f"第 {q['id']} 题答案 {q['answer']} 不在选项 {keys} 中")
        if q["type"] == "single" and len(q["answer"]) != 1:
            q["type"] = "multiple"
        if len(q["answer"]) > 1:
            q["type"] = "multiple"
    return errors


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 1
    src = Path(sys.argv[1]).expanduser().resolve()
    out = Path(sys.argv[2]).expanduser().resolve() if len(sys.argv) > 2 else Path(__file__).with_name("questions.json")
    questions = parse_docx(src)
    errors = validate(questions)
    if errors:
        print("校验失败:")
        for e in errors:
            print(" -", e)
        return 2

    questions.sort(key=lambda q: q["id"])
    bank = {
        "id": "motor-drag-400",
        "title": "《电机拖动及应用》期末总复习 400 题",
        "shortTitle": "电机拖动 400 题",
        "course": "电机拖动及应用",
        "source": src.name,
        "count": len(questions),
        "questions": questions,
    }
    out.write_text(json.dumps(bank, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"OK: {len(questions)} 题 -> {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())