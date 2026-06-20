from copy import deepcopy
from pathlib import Path
import importlib.util
import shutil

from docx import Document
from docx.oxml.ns import qn


ORIGINAL_BACKUP = Path("智能排班系统测试报告_含完整安全测试版_backup_before_unit_rewrite.docx")
STANDARD_LAYERED = Path("智能排班系统测试报告_含完整安全测试版_logic_layered_only.docx")
MERGED_OUTPUT = Path("智能排班系统测试报告_含完整安全测试版_标准表格逻辑贯通版.docx")


def load_rewriter():
    script = Path("tools/rewrite_unit_chapter_layered.py")
    spec = importlib.util.spec_from_file_location("unit_rewriter", script)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def set_paragraph_text(paragraph, text):
    for run in paragraph.runs:
        run.text = ""
    run = paragraph.runs[0] if paragraph.runs else paragraph.add_run()
    run.text = text
    run.font.name = "宋体"
    run._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")


def paragraph_by_text(doc, text):
    for paragraph in doc.paragraphs:
        if paragraph.text.strip() == text:
            return paragraph
    raise ValueError(f"paragraph not found: {text}")


def next_heading2_after(doc, start_paragraph):
    seen = False
    for paragraph in doc.paragraphs:
        if paragraph._element is start_paragraph._element:
            seen = True
            continue
        if seen and paragraph.style.name == "Heading 2":
            return paragraph
    return paragraph_by_text(doc, "5、集成测试")


def body_children(doc):
    return list(doc._body._element)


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


def renumber_original_subsections(doc, module_headings):
    for heading in module_headings:
        prefix = heading.split()[0]
        start = paragraph_by_text(doc, heading)
        end = next_heading2_after(doc, start)
        children = elements_between(doc, start, end, skip_start=True)
        allowed = {el for el in children}
        serial = 7
        for paragraph in doc.paragraphs:
            if paragraph._element not in allowed:
                continue
            text = paragraph.text.strip()
            if not text.startswith(prefix + "."):
                continue
            if not paragraph.style.name.startswith("Heading"):
                continue
            title = text.split(" ", 1)[1] if " " in text else text
            set_paragraph_text(paragraph, f"{prefix}.{serial} 原{title}（保留）")
            serial += 1


def build_standard_layered_chapter(rewriter):
    if not ORIGINAL_BACKUP.exists():
        raise FileNotFoundError(ORIGINAL_BACKUP)
    shutil.copy2(ORIGINAL_BACKUP, STANDARD_LAYERED)
    doc = Document(STANDARD_LAYERED)
    ref = rewriter.delete_old_chapter(doc)
    rewriter.add_overview(doc, ref)
    for idx, module in zip(["4", "6", "8", "10", "12", "14"], rewriter.MODULES):
        rewriter.add_module(doc, ref, idx, module)
    rewriter.add_final_summary(doc, ref)
    doc.save(STANDARD_LAYERED)


def build_merged_report(rewriter):
    shutil.copy2(ORIGINAL_BACKUP, MERGED_OUTPUT)
    layered_doc = Document(STANDARD_LAYERED)
    merged_doc = Document(MERGED_OUTPUT)
    module_headings = [module["heading"] for module in rewriter.MODULES]

    renumber_original_subsections(merged_doc, module_headings)

    for heading in module_headings:
        src_start = paragraph_by_text(layered_doc, heading)
        src_end = next_heading2_after(layered_doc, src_start)
        elements = elements_between(layered_doc, src_start, src_end, skip_start=True)
        dst_heading = paragraph_by_text(merged_doc, heading)
        insert_elements_after(dst_heading, elements)

    src_start = paragraph_by_text(layered_doc, "4.8 单元测试执行结果与缺陷归纳")
    src_end = paragraph_by_text(layered_doc, "5、集成测试")
    elements = elements_between(layered_doc, src_start, src_end, skip_start=False)
    dst_end = paragraph_by_text(merged_doc, "5、集成测试")
    for element in elements:
        dst_end._element.addprevious(deepcopy(element))

    merged_doc.save(MERGED_OUTPUT)


def main():
    rewriter = load_rewriter()
    build_standard_layered_chapter(rewriter)
    build_merged_report(rewriter)
    print(f"standard_layered={STANDARD_LAYERED}")
    print(f"merged_output={MERGED_OUTPUT}")


if __name__ == "__main__":
    main()
