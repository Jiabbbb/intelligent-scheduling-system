from pathlib import Path

from docx import Document


def main():
    path = Path("智能排班系统测试报告专一版_集成测试简洁版.docx")
    doc = Document(path)
    start = end = None
    for i, paragraph in enumerate(doc.paragraphs):
        text = paragraph.text.strip()
        if text == "5、集成测试":
            start = i
        elif text.startswith("6、") and start is not None:
            end = i
            break
    if start is None or end is None:
        raise RuntimeError("chapter 5 boundary not found")
    chapter_text = "\n".join(p.text for p in doc.paragraphs[start:end])
    table_text = "\n".join(
        cell.text
        for table in doc.tables
        for row in table.rows
        for cell in row.cells
    )
    full_text = chapter_text + "\n" + table_text
    required = [
        "5.8.1 CI 集成测试中的典型例子",
        "表5-11a CI 集成测试典型例子表",
        "5.8.2 CI 集成测试执行流程",
        "图5-1 CI 集成测试执行流程图",
        "flowchart TD",
        "5.8.3 失败测试套件设计与使用",
        "ci-failure-demo-suite",
        "mvn -Dtest=CiFailureDemoTest test",
    ]
    forbidden = [
        "5.1.4 集成测试设计过程与覆盖关系",
        "5.1.5 服务间调用链与依赖边界设计",
        "5.1.6 集成测试套件与执行顺序",
    ]
    missing = [item for item in required if item not in full_text]
    unexpected = [item for item in forbidden if item in full_text]
    empty_tables = 0
    for table in doc.tables:
        if not "".join(cell.text.strip() for row in table.rows for cell in row.cells):
            empty_tables += 1
    print(f"file={path}")
    print(f"chapter5_range={start}-{end}")
    print(f"chapter5_question_marks={chapter_text.count('?')}")
    print(f"document_tables={len(doc.tables)}")
    print(f"empty_tables={empty_tables}")
    print(f"missing_required={missing}")
    print(f"unexpected_old_expansion={unexpected}")
    if missing or unexpected or chapter_text.count("?") or empty_tables:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
