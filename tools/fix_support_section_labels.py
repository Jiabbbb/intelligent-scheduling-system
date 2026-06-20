from pathlib import Path

from docx import Document
from docx.oxml.ns import qn


def set_paragraph_text(paragraph, text):
    for run in paragraph.runs:
        run.text = ""
    run = paragraph.runs[0] if paragraph.runs else paragraph.add_run()
    run.text = text
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")


def main():
    path = sorted(
        [
            p
            for p in Path(".").glob("*.docx")
            if not p.name.startswith("~$")
            and "backup" not in p.name
            and p.stat().st_size > 1_000_000
        ],
        key=lambda x: x.stat().st_mtime,
        reverse=True,
    )[0]
    doc = Document(path)
    updates = {
        250: "4.7.2 工具规则层等价类与边界值设计",
        251: "工具规则层主要由密码校验、邮箱格式、JWT 字段解析、时间与日期工具构成。该层输入空间清晰，适合用等价类和边界值说明为什么选择这些参数组，再用 JUnit 参数化测试统一执行。",
        252: "表4-14b SUPPORT 工具规则层等价类与边界值分析表",
        253: "4.7.3 支撑规则判定表设计",
        254: "基础支撑中的规则函数虽然不直接对应业务 Service，但仍存在条件组合，例如密码是否为空、长度是否满足、是否包含字母和数字。该类规则先用判定表列出条件和动作，再映射到参数化测试用例。",
        259: "4.7.5 配置与辅助结构边界设计",
        260: "基础支撑模块没有独立业务 Dao，本节将分页对象、查询构造、菜单树、路由树、岗位树、过滤器和配置 Bean 作为结构边界验证对象。测试重点是空集合、多层级、缺省配置和 Bean 加载是否稳定。",
        261: "表4-14d SUPPORT 配置与辅助结构边界设计表",
    }
    for idx, text in updates.items():
        set_paragraph_text(doc.paragraphs[idx], text)
    doc.save(path)
    print(f"Fixed support section labels in {path}")


if __name__ == "__main__":
    main()
