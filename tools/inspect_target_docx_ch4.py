from pathlib import Path

from docx import Document


def main():
    path = Path("智能排班系统测试报告专一版.docx")
    doc = Document(path)
    start = end = None
    for i, paragraph in enumerate(doc.paragraphs):
        text = paragraph.text.strip()
        if text == "4、单元测试":
            start = i
        elif text == "5、集成测试" and start is not None:
            end = i
            break
    print(f"file={path}")
    print(f"chapter_range={start}-{end}")
    for i, paragraph in enumerate(doc.paragraphs[start:end], start):
        text = paragraph.text.strip()
        if paragraph.style.name.startswith("Heading") or "参数化" in text or "分层测试设计方法" in text:
            print(f"{i}: {paragraph.style.name}: {text}")
    print("tables with parameterized/method keywords:")
    for idx, table in enumerate(doc.tables, 1):
        table_text = "\n".join(
            "\t".join(cell.text.strip().replace("\n", " ") for cell in row.cells)
            for row in table.rows
        )
        if "参数化" in table_text or "设计方法" in table_text:
            first = " | ".join(cell.text.strip().replace("\n", " ") for cell in table.rows[0].cells)
            print(f"TABLE {idx}: {first}")


if __name__ == "__main__":
    main()
