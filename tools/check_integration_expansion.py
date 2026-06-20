from pathlib import Path

from docx import Document


def main():
    path = Path("智能排班系统测试报告专一版_集成测试扩展版.docx")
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
        "5.1.4 集成测试设计过程与覆盖关系",
        "图5-1 集成测试设计与执行流程图",
        "flowchart TD",
        "5.1.5 服务间调用链与依赖边界设计",
        "表5-3b 关键服务调用链与真实/Mock 边界表",
        "MessageServiceImpl",
        "SystemFeignService",
        "ThirdPartyFeignService",
        "ShiftSchedulingAlgorithmService",
        "5.1.6 集成测试套件与执行顺序",
        "integration-feign-contract-suite",
        "integration-real-env-suite",
    ]
    missing = [item for item in required if item not in full_text]
    empty_tables = 0
    for table in doc.tables:
        table_all = "".join(cell.text.strip() for row in table.rows for cell in row.cells)
        if not table_all:
            empty_tables += 1
    print(f"file={path}")
    print(f"chapter5_range={start}-{end}")
    print(f"chapter5_question_marks={chapter_text.count('?')}")
    print(f"document_tables={len(doc.tables)}")
    print(f"empty_tables={empty_tables}")
    print(f"missing_required={missing}")
    if missing or chapter_text.count("?") or empty_tables:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
