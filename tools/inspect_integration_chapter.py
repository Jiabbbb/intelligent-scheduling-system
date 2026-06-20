from pathlib import Path

from docx import Document


def main():
    candidates = [
        Path("智能排班系统测试报告专一版_参数化补充版.docx"),
        Path("智能排班系统测试报告专一版.docx"),
    ]
    path = next(p for p in candidates if p.exists())
    doc = Document(path)
    start = end = None
    for i, paragraph in enumerate(doc.paragraphs):
        text = paragraph.text.strip()
        if text == "5、集成测试":
            start = i
        elif text.startswith("6、") and start is not None:
            end = i
            break
    print(f"file={path}")
    print(f"range={start}-{end}")
    for i, paragraph in enumerate(doc.paragraphs[start:end], start):
        text = paragraph.text.strip()
        if paragraph.style.name.startswith("Heading") or "表5" in text or "图5" in text or "调用" in text or "套件" in text:
            print(f"{i}: {paragraph.style.name}: {text[:220]}")
    print("tables:")
    for idx, table in enumerate(doc.tables, 1):
        table_text = "\n".join(
            "\t".join(cell.text.strip().replace("\n", " ") for cell in row.cells)
            for row in table.rows
        )
        if "IT-" in table_text or "集成" in table_text or "调用链" in table_text or "套件" in table_text:
            header = " | ".join(cell.text.strip().replace("\n", " ") for cell in table.rows[0].cells)
            print(f"TABLE {idx}: {header}")
            for line in table_text.splitlines()[:10]:
                print(line[:300])


if __name__ == "__main__":
    main()
