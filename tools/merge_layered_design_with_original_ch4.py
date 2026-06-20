from copy import deepcopy
from pathlib import Path
import shutil

from docx import Document
from docx.oxml.ns import qn


TARGET = Path("智能排班系统测试报告_含完整安全测试版.docx")
ORIGINAL_BACKUP = Path("智能排班系统测试报告_含完整安全测试版_backup_before_unit_rewrite.docx")
LAYERED_BACKUP = Path("智能排班系统测试报告_含完整安全测试版_layered_only_backup.docx")
MERGED_OUTPUT = Path("智能排班系统测试报告_含完整安全测试版_保留原第四章合并版.docx")


MODULE_HEADINGS = [
    "4.2 登录认证与用户员工模块单元测试",
    "4.3 角色权限与日志审计模块单元测试",
    "4.4 企业、门店与组织基础资料模块单元测试",
    "4.5 排班规则、任务、班次、员工与算法统计模块单元测试",
    "4.6 消息通知、用户消息与远程协作模块单元测试",
    "4.7 基础支撑与执行结果汇总",
]


RENUMBER_MAP = {
    "4.2": {
        "4.2.1 TEST-UT-AUTH/USER 测试用例设计": "4.2.7 原 TEST-UT-AUTH/USER 测试用例设计（保留）",
        "4.2.2 TEST-UT-AUTH/USER 测试结果": "4.2.8 原 TEST-UT-AUTH/USER 测试结果（保留）",
        "4.2.3 TEST-UT-AUTH/USER 测试过程中的差异情况": "4.2.9 原 TEST-UT-AUTH/USER 测试过程中的差异情况（保留）",
    },
    "4.3": {
        "4.3.1 TEST-UT-ROLE/LOG 测试用例设计": "4.3.7 原 TEST-UT-ROLE/LOG 测试用例设计（保留）",
        "4.3.2 TEST-UT-ROLE/LOG 测试结果": "4.3.8 原 TEST-UT-ROLE/LOG 测试结果（保留）",
        "4.3.3 TEST-UT-ROLE/LOG 测试过程中的差异情况": "4.3.9 原 TEST-UT-ROLE/LOG 测试过程中的差异情况（保留）",
    },
    "4.4": {
        "4.4.1 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试用例设计": "4.4.7 原 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试用例设计（保留）",
        "4.4.2 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试结果": "4.4.8 原 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试结果（保留）",
        "4.4.3 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试过程中的差异情况": "4.4.9 原 TEST-UT-ENT/STORE/POS/FESTIVAL/AREA 测试过程中的差异情况（保留）",
    },
    "4.5": {
        "4.5.1 TEST-UT-RULE/SCHED/ALG/STAT 测试用例设计": "4.5.7 原 TEST-UT-RULE/SCHED/ALG/STAT 测试用例设计（保留）",
        "4.5.2 TEST-UT-RULE/SCHED/ALG/STAT 测试结果": "4.5.8 原 TEST-UT-RULE/SCHED/ALG/STAT 测试结果（保留）",
        "4.5.3 TEST-UT-RULE/SCHED/ALG/STAT 测试过程中的差异情况": "4.5.9 原 TEST-UT-RULE/SCHED/ALG/STAT 测试过程中的差异情况（保留）",
    },
    "4.6": {
        "4.6.1 TEST-UT-MSG/USERMSG/FEIGN 测试用例设计": "4.6.7 原 TEST-UT-MSG/USERMSG/FEIGN 测试用例设计（保留）",
        "4.6.2 TEST-UT-MSG/USERMSG/FEIGN 测试结果": "4.6.8 原 TEST-UT-MSG/USERMSG/FEIGN 测试结果（保留）",
        "4.6.3 TEST-UT-MSG/USERMSG/FEIGN 测试过程中的差异情况": "4.6.9 原 TEST-UT-MSG/USERMSG/FEIGN 测试过程中的差异情况（保留）",
    },
    "4.7": {
        "4.7.1 TEST-UT-SUPPORT 基础支撑能力测试用例设计": "4.7.7 原 TEST-UT-SUPPORT 基础支撑能力测试用例设计（保留）",
        "4.7.2 TEST-UT-SUPPORT 基础支撑能力测试结果": "4.7.8 原 TEST-UT-SUPPORT 基础支撑能力测试结果（保留）",
        "4.7.3 TEST-UT-SUPPORT 测试过程中的差异情况": "4.7.9 原 TEST-UT-SUPPORT 测试过程中的差异情况（保留）",
        "4.7.4 单元测试执行结果汇总": "4.7.10 原单元测试执行结果汇总（保留）",
        "4.7.5 单元测试发现的问题": "4.7.11 原单元测试发现的问题（保留）",
        "4.7.6 测试过程中的总体差异情况": "4.7.12 原测试过程中的总体差异情况（保留）",
    },
}


def set_paragraph_text(paragraph, text):
    for run in paragraph.runs:
        run.text = ""
    run = paragraph.runs[0] if paragraph.runs else paragraph.add_run()
    run.text = text
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")


def body_children(doc):
    return list(doc._body._element)


def paragraph_by_text(doc, text):
    for paragraph in doc.paragraphs:
        if paragraph.text.strip() == text:
            return paragraph
    raise ValueError(f"paragraph not found: {text}")


def next_heading2_after(doc, heading):
    seen = False
    for paragraph in doc.paragraphs:
        text = paragraph.text.strip()
        if text == heading:
            seen = True
            continue
        if seen and paragraph.style.name == "Heading 2":
            return paragraph
    return paragraph_by_text(doc, "5、集成测试")


def elements_between(doc, start_paragraph, end_paragraph, skip_start=True):
    children = body_children(doc)
    start_idx = children.index(start_paragraph._element)
    end_idx = children.index(end_paragraph._element)
    if skip_start:
        start_idx += 1
    return children[start_idx:end_idx]


def insert_elements_after(paragraph, elements):
    anchor = paragraph._element
    for element in reversed(elements):
        anchor.addnext(deepcopy(element))


def main():
    if not ORIGINAL_BACKUP.exists():
        raise FileNotFoundError(ORIGINAL_BACKUP)
    if TARGET.exists() and not LAYERED_BACKUP.exists():
        shutil.copy2(TARGET, LAYERED_BACKUP)
    if not LAYERED_BACKUP.exists():
        raise FileNotFoundError(LAYERED_BACKUP)
    shutil.copy2(ORIGINAL_BACKUP, MERGED_OUTPUT)

    layered_doc = Document(LAYERED_BACKUP)
    merged_doc = Document(MERGED_OUTPUT)

    # Keep original execution/result subsections, but move their numbering after
    # the inserted layered-design subsections.
    for mapping in RENUMBER_MAP.values():
        for paragraph in merged_doc.paragraphs:
            text = paragraph.text.strip()
            if text in mapping:
                set_paragraph_text(paragraph, mapping[text])

    # Insert the new layered design process inside each original module, directly
    # after the module Heading 2 and before the original retained execution text.
    for heading in MODULE_HEADINGS:
        src_start = paragraph_by_text(layered_doc, heading)
        src_end = next_heading2_after(layered_doc, heading)
        elements = elements_between(layered_doc, src_start, src_end, skip_start=True)
        dst_heading = paragraph_by_text(merged_doc, heading)
        insert_elements_after(dst_heading, elements)

    # Insert the new cross-module summary after the original 4.7 section and
    # before chapter 5, if present in the layered-only version.
    try:
        src_start = paragraph_by_text(layered_doc, "4.8 单元测试执行结果与缺陷归纳")
        src_end = paragraph_by_text(layered_doc, "5、集成测试")
        elements = elements_between(layered_doc, src_start, src_end, skip_start=False)
        dst_end = paragraph_by_text(merged_doc, "5、集成测试")
        for element in elements:
            dst_end._element.addprevious(deepcopy(element))
    except ValueError:
        pass

    merged_doc.save(MERGED_OUTPUT)
    print(f"Merged layered design with original chapter 4 into {MERGED_OUTPUT}")
    print(f"Layered-only backup saved as {LAYERED_BACKUP}")


if __name__ == "__main__":
    main()
