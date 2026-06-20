from pathlib import Path

from docx import Document


def main():
    path = sorted(
        [p for p in Path(".").glob("*.docx") if not p.name.startswith("~$")],
        key=lambda p: p.stat().st_mtime,
        reverse=True,
    )[0]
    doc = Document(path)
    start = None
    end = None
    for i, paragraph in enumerate(doc.paragraphs):
        text = paragraph.text.strip()
        if text == "4、单元测试":
            start = i
        elif text == "5、集成测试" and start is not None:
            end = i
            break
    if start is None or end is None:
        raise RuntimeError("chapter 4 boundary not found")

    chapter_text = "\n".join(p.text for p in doc.paragraphs[start:end])
    table_text = "\n".join(
        cell.text
        for table in doc.tables
        for row in table.rows
        for cell in row.cells
    )
    full_text = chapter_text + "\n" + table_text
    required = [
        "等价类划分表",
        "边界值分析表",
        "条件/动作",
        "白盒分支覆盖设计表",
        "分支或条件描述",
        "4.8 单元测试执行结果与缺陷归纳",
        "原TEST-UT-AUTH/USER 测试用例设计（保留）",
        "场景法",
        "错误推测法",
        "Mock 交互验证",
        "补充设计方法与原用例表对应关系",
    ]
    missing = [item for item in required if item not in full_text]

    equivalence_headers = {"编号", "测试对象", "输入项", "划分依据/规则", "有效等价类", "无效等价类", "代表值", "推导用例"}
    boundary_headers = {"编号", "测试对象", "输入项", "边界规则", "下点/离点", "边界点", "上点/离点", "预期结果", "推导用例"}
    white_headers = {"编号", "类/方法", "分支或条件描述", "覆盖目标", "触发输入/前置条件", "预期结果", "对应用例"}
    equivalence_count = 0
    boundary_count = 0
    white_count = 0
    decision_count = 0
    bridge_count = 0
    empty_tables = 0
    empty_cells = 0

    for table in doc.tables:
        if not table.rows:
            empty_tables += 1
            continue
        first_row = [cell.text.strip() for cell in table.rows[0].cells]
        first_set = set(first_row)
        all_text = "".join(cell.text.strip() for row in table.rows for cell in row.cells)
        if not all_text:
            empty_tables += 1
        for row in table.rows:
            for cell in row.cells:
                if not cell.text.strip():
                    empty_cells += 1
        if equivalence_headers.issubset(first_set):
            equivalence_count += 1
        if boundary_headers.issubset(first_set):
            boundary_count += 1
        if white_headers.issubset(first_set):
            white_count += 1
        if first_row and first_row[0] == "条件/动作":
            decision_count += 1
        if first_row and first_row[:4] == ["补充设计方法", "适用原因", "本模块推导过程", "对应原用例/执行用例"]:
            bridge_count += 1

    print(f"file={path}")
    print(f"chapter_range={start}-{end}")
    print(f"chapter4_question_marks={chapter_text.count('?')}")
    print(f"document_tables={len(doc.tables)}")
    print(f"empty_tables={empty_tables}")
    print(f"empty_cells={empty_cells}")
    print(f"standard_equivalence_tables={equivalence_count}")
    print(f"standard_boundary_tables={boundary_count}")
    print(f"standard_whitebox_tables={white_count}")
    print(f"decision_tables={decision_count}")
    print(f"method_bridge_tables={bridge_count}")
    print(f"missing_required={missing}")
    if missing or chapter_text.count("?") or empty_tables or equivalence_count < 6 or boundary_count < 6 or white_count < 6 or decision_count < 6 or bridge_count < 6:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
