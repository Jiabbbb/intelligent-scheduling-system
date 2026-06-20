from pathlib import Path

from docx import Document


def main():
    path = sorted([p for p in Path(".").glob("*.docx") if not p.name.startswith("~$")], key=lambda p: p.stat().st_mtime, reverse=True)[0]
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

    keywords = ["场景法", "错误推测法", "等价类", "边界值", "判定表", "白盒", "因果图"]
    for idx, table in enumerate(doc.tables, 1):
        table_text = "\n".join("\t".join(cell.text.strip().replace("\n", " ") for cell in row.cells) for row in table.rows)
        if any(keyword in table_text for keyword in keywords):
            first_row = " | ".join(cell.text.strip().replace("\n", " ") for cell in table.rows[0].cells)
            print(f"\nTABLE {idx}: {first_row}")
            for line in table_text.splitlines()[:8]:
                print(line)


if __name__ == "__main__":
    main()
