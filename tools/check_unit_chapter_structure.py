from pathlib import Path

from docx import Document


def main():
    path = sorted(
        [
            p
            for p in Path(".").glob("*.docx")
            if not p.name.startswith("~$")
            and "backup" not in p.name
            and p.name != "unit_rewrite_render_source.docx"
            and p.stat().st_size > 1_000_000
        ],
        key=lambda x: x.stat().st_mtime,
        reverse=True,
    )[0]
    doc = Document(path)
    start = None
    end = None
    for i, p in enumerate(doc.paragraphs):
        text = p.text.strip()
        if text == "4、单元测试":
            start = i
        elif text == "5、集成测试" and start is not None:
            end = i
            break
    if start is None or end is None:
        raise RuntimeError("chapter boundary not found")
    chapter_paras = doc.paragraphs[start:end]
    chapter_text = "\n".join(p.text for p in chapter_paras)
    required = [
        "4.2 登录认证与用户员工模块单元测试",
        "4.3 角色权限与日志审计模块单元测试",
        "4.4 企业、门店与组织基础资料模块单元测试",
        "4.5 排班规则、任务、班次、员工与算法统计模块单元测试",
        "4.6 消息通知、用户消息与远程协作模块单元测试",
        "4.7 基础支撑与执行结果汇总",
        "Controller 层等价类与边界值设计",
        "Service 层判定表设计",
        "白盒分支覆盖设计",
        "Dao 层与数据访问边界设计",
        "工具规则层等价类与边界值设计",
        "配置与辅助结构边界设计",
    ]
    missing = [item for item in required if item not in chapter_text]
    empty_cells = 0
    empty_tables = 0
    for table in doc.tables:
        table_text = "".join(cell.text.strip() for row in table.rows for cell in row.cells)
        if not table_text:
            empty_tables += 1
        for row in table.rows:
            for cell in row.cells:
                if not cell.text.strip():
                    empty_cells += 1
    print(f"file={path}")
    print(f"chapter4_paragraph_range={start}-{end}")
    print(f"chapter4_question_marks={chapter_text.count('?')}")
    print(f"chapter4_headings={sum(1 for p in chapter_paras if p.style.name.startswith('Heading'))}")
    print(f"document_tables={len(doc.tables)}")
    print(f"empty_tables={empty_tables}")
    print(f"empty_cells={empty_cells}")
    print(f"missing_required={missing}")
    if missing or chapter_text.count("?") > 0 or empty_tables > 0:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
