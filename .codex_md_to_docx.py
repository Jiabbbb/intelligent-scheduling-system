# -*- coding: utf-8 -*-
from pathlib import Path
import os
import re
from docx import Document
from docx.shared import Inches, Pt
from docx.oxml import OxmlElement
from docx.oxml.ns import qn

base = Path('.').resolve()
md_path = base / '软件质量保证与测试技术测试报告_最终整合版.md'
out_env = os.environ.get('DOCX_OUT')
out_path = Path(out_env).resolve() if out_env else base / '软件质量保证与测试技术测试报告_最终整合版_JMeterJProfiler真实执行版.docx'

def set_font(run, name='宋体', size=10.5):
    run.font.name = name
    run._element.rPr.rFonts.set(qn('w:eastAsia'), name)
    run.font.size = Pt(size)

def add_paragraph(doc, text):
    p = doc.add_paragraph()
    r = p.add_run(text)
    set_font(r)
    return p

def add_code(doc, lines):
    for line in lines:
        p = doc.add_paragraph()
        r = p.add_run(line)
        set_font(r, name='Consolas', size=9)

def split_table_row(line):
    line = line.strip()
    if line.startswith('|'):
        line = line[1:]
    if line.endswith('|'):
        line = line[:-1]
    return [cell.strip() for cell in line.split('|')]

def is_sep(line):
    cells = split_table_row(line)
    return bool(cells) and all(re.fullmatch(r':?-{3,}:?', c.strip()) for c in cells)

def add_table(doc, rows):
    if not rows:
        return
    width = max(len(r) for r in rows)
    table = doc.add_table(rows=len(rows), cols=width)
    table.style = 'Table Grid'
    for i, row in enumerate(rows):
        for j in range(width):
            text = row[j] if j < len(row) else ''
            cell = table.cell(i, j)
            cell.text = text
            for p in cell.paragraphs:
                for run in p.runs:
                    set_font(run, size=9)
    doc.add_paragraph()

def resolve_img(path_text):
    path_text = path_text.strip().strip('<>')
    p = Path(path_text)
    if not p.is_absolute():
        p = base / p
    return p

lines = md_path.read_text(encoding='utf-8').splitlines()
doc = Document()
styles = doc.styles
styles['Normal'].font.name = '宋体'
styles['Normal']._element.rPr.rFonts.set(qn('w:eastAsia'), '宋体')
styles['Normal'].font.size = Pt(10.5)

in_code = False
code_lines = []
i = 0
while i < len(lines):
    line = lines[i]

    if line.strip().startswith('```'):
        if in_code:
            add_code(doc, code_lines)
            code_lines = []
            in_code = False
        else:
            in_code = True
        i += 1
        continue

    if in_code:
        code_lines.append(line)
        i += 1
        continue

    if not line.strip():
        doc.add_paragraph()
        i += 1
        continue

    if line.strip().startswith('|') and i + 1 < len(lines) and lines[i + 1].strip().startswith('|') and is_sep(lines[i + 1]):
        rows = [split_table_row(line)]
        i += 2
        while i < len(lines) and lines[i].strip().startswith('|'):
            rows.append(split_table_row(lines[i]))
            i += 1
        add_table(doc, rows)
        continue

    m = re.match(r'^(#{1,6})\s+(.*)$', line)
    if m:
        level = min(len(m.group(1)), 4)
        text = m.group(2).strip()
        p = doc.add_heading(text, level=level)
        for run in p.runs:
            set_font(run, size=16 if level == 1 else 14 if level == 2 else 12)
        i += 1
        continue

    img = re.match(r'^!\[(.*?)\]\((.*?)\)', line.strip())
    if img:
        alt = img.group(1).strip()
        path = resolve_img(img.group(2))
        if path.exists() and path.suffix.lower() in {'.png', '.jpg', '.jpeg', '.bmp'}:
            try:
                doc.add_picture(str(path), width=Inches(5.8))
                if alt:
                    add_paragraph(doc, alt)
            except Exception:
                add_paragraph(doc, f'【图片占位】{alt}：{path}')
        else:
            add_paragraph(doc, f'【图片占位】{alt}：{path}')
        i += 1
        continue

    if line.startswith('- '):
        p = doc.add_paragraph(style='List Bullet')
        r = p.add_run(line[2:].strip())
        set_font(r)
        i += 1
        continue

    numbered = re.match(r'^(\d+)\.\s+(.*)$', line)
    if numbered:
        p = doc.add_paragraph(style='List Number')
        r = p.add_run(numbered.group(2).strip())
        set_font(r)
        i += 1
        continue

    add_paragraph(doc, line)
    i += 1

if code_lines:
    add_code(doc, code_lines)

doc.save(out_path)
print(out_path)
