#!/usr/bin/env python3
"""把 questions.json、JSZip 与 KaTeX 注入完整模板，生成可直接打开/部署的 index.html。"""
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parent
bank = json.loads((ROOT / "questions.json").read_text(encoding="utf-8"))
data = json.dumps(bank, ensure_ascii=False, separators=(",", ":")).replace("<", "\\u003c").replace(">", "\\u003e")
template = (ROOT / "app.full.template.html").read_text(encoding="utf-8")
for placeholder in ("__QUESTION_BANK__", "__JSZIP__", "__QRCODE_JS__", "__KATEX_JS__", "__KATEX_CSS__"):
    if placeholder not in template:
        raise SystemExit(f"模板缺少 {placeholder} 占位符")
jszip = (ROOT / "vendor" / "jszip.min.js").read_text(encoding="utf-8")
qrcode_js = (ROOT / "vendor" / "qrcode.min.js").read_text(encoding="utf-8")
katex_js = (ROOT / "vendor" / "katex" / "katex.min.js").read_text(encoding="utf-8")
katex_css = (ROOT / "vendor" / "katex" / "katex.embedded.css").read_text(encoding="utf-8")
out = (template.replace("__QUESTION_BANK__", data)
               .replace("__JSZIP__", jszip)
               .replace("__QRCODE_JS__", qrcode_js)
               .replace("__KATEX_JS__", katex_js)
               .replace("__KATEX_CSS__", katex_css))
(ROOT / "index.html").write_text(out, encoding="utf-8")
version = json.loads((ROOT / "version.json").read_text(encoding="utf-8")).get("version", "unknown")
print(f"OK: index.html ({len(out.encode('utf-8'))} bytes)，题库 {bank['count']} 题，版本 v{version}")