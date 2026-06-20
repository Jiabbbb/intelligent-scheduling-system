from pathlib import Path
import shutil

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt
from PIL import Image, ImageDraw, ImageFont


ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "智能排班系统测试报告专一版_参数化补充版.docx"
OUTPUT = ROOT / "智能排班系统测试报告专一版_CI集成测试修正版.docx"
FLOWCHART = ROOT / "artifacts" / "ci_integration_flowchart.png"
WORKFLOW = ROOT / ".github" / "workflows" / "backend-integration-tests.yml"
RERUN_SCRIPT = ROOT / "Dev" / "backend" / "smart-scheduling-system-server" / "scripts" / "rerun-failed-tests.ps1"


def set_run_font(run, name="宋体", size=10.5, bold=False):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)
    run.font.size = Pt(size)
    run.bold = bold


def set_cell_text(cell, text, bold=False, size=9.5):
    cell.text = ""
    p = cell.paragraphs[0]
    for idx, line in enumerate(str(text).split("\n")):
        if idx:
            p.add_run().add_break()
        run = p.add_run(line)
        set_run_font(run, size=size, bold=bold)


def find_font():
    candidates = [
        Path("C:/Windows/Fonts/msyh.ttc"),
        Path("C:/Windows/Fonts/simhei.ttf"),
        Path("C:/Windows/Fonts/simsun.ttc"),
    ]
    for font in candidates:
        if font.exists():
            return str(font)
    return None


def draw_arrow(draw, start, end, fill=(60, 65, 75), width=3):
    draw.line([start, end], fill=fill, width=width)
    x1, y1 = start
    x2, y2 = end
    if abs(y2 - y1) >= abs(x2 - x1):
        direction = 1 if y2 > y1 else -1
        pts = [(x2, y2), (x2 - 9, y2 - direction * 14), (x2 + 9, y2 - direction * 14)]
    else:
        direction = 1 if x2 > x1 else -1
        pts = [(x2, y2), (x2 - direction * 14, y2 - 9), (x2 - direction * 14, y2 + 9)]
    draw.polygon(pts, fill=fill)


def multiline_center(draw, box, text, font, fill=(25, 31, 42)):
    lines = text.split("\n")
    line_heights = []
    widths = []
    for line in lines:
        bbox = draw.textbbox((0, 0), line, font=font)
        widths.append(bbox[2] - bbox[0])
        line_heights.append(bbox[3] - bbox[1] + 6)
    total_h = sum(line_heights)
    x1, y1, x2, y2 = box
    y = y1 + ((y2 - y1) - total_h) / 2
    for line, w, h in zip(lines, widths, line_heights):
        draw.text((x1 + ((x2 - x1) - w) / 2, y), line, font=font, fill=fill)
        y += h


def make_flowchart():
    FLOWCHART.parent.mkdir(exist_ok=True)
    img = Image.new("RGB", (1600, 1200), "white")
    draw = ImageDraw.Draw(img)
    font_path = find_font()
    title_font = ImageFont.truetype(font_path, 42) if font_path else ImageFont.load_default()
    box_font = ImageFont.truetype(font_path, 28) if font_path else ImageFont.load_default()
    note_font = ImageFont.truetype(font_path, 24) if font_path else ImageFont.load_default()

    draw.text((470, 35), "GitHub Actions 集成测试执行流程", font=title_font, fill=(20, 35, 60))

    boxes = {
        "trigger": (585, 120, 1015, 220, "提交代码 / PR / 手动触发"),
        "checkout": (585, 270, 1015, 370, "GitHub Actions 拉取代码\n安装 JDK 8、Node 16"),
        "frontend": (180, 455, 650, 565, "前端单元测试\nnpm install + npm run test:ci"),
        "mock": (950, 455, 1420, 565, "后端 Mock/Spring 集成回归\nmvn ... test"),
        "services": (470, 650, 1130, 790, "Docker Compose 启动真实依赖\nMySQL / Redis / RabbitMQ / Nacos\n等待健康检查通过"),
        "real": (585, 850, 1015, 950, "真实环境集成测试\nmvn -Preal-it verify"),
        "decision": (585, 1015, 1015, 1110, "是否有测试失败？"),
        "pass": (90, 1030, 500, 1150, "无失败\n上传报告和覆盖率\nCI 通过"),
        "fail": (1100, 1005, 1510, 1165, "有失败\n扫描 Surefire/Failsafe XML\n生成失败用例重跑命令\n上传报告 artifact"),
    }

    fill_main = (235, 244, 255)
    fill_service = (237, 248, 242)
    fill_decision = (255, 247, 225)
    fill_pass = (235, 249, 238)
    fill_fail = (255, 239, 239)
    border = (45, 84, 130)

    for key, (x1, y1, x2, y2, text) in boxes.items():
        fill = fill_main
        if key in {"services", "real"}:
            fill = fill_service
        if key == "decision":
            fill = fill_decision
        if key == "pass":
            fill = fill_pass
        if key == "fail":
            fill = fill_fail
        draw.rounded_rectangle((x1, y1, x2, y2), radius=18, fill=fill, outline=border, width=3)
        multiline_center(draw, (x1, y1, x2, y2), text, box_font)

    draw_arrow(draw, (800, 220), (800, 270))
    draw_arrow(draw, (710, 370), (455, 455))
    draw_arrow(draw, (890, 370), (1185, 455))
    draw_arrow(draw, (415, 565), (610, 650))
    draw_arrow(draw, (1185, 565), (990, 650))
    draw_arrow(draw, (800, 790), (800, 850))
    draw_arrow(draw, (800, 950), (800, 1015))
    draw_arrow(draw, (585, 1065), (500, 1090))
    draw_arrow(draw, (1015, 1065), (1100, 1090))

    draw.text((515, 1025), "通过", font=note_font, fill=(35, 100, 55))
    draw.text((1035, 1025), "失败", font=note_font, fill=(160, 45, 45))
    img.save(FLOWCHART, quality=95)


def remove_section(doc, start_prefix, end_prefix):
    start_para = None
    end_para = None
    for para in doc.paragraphs:
        text = para.text.strip()
        if start_para is None and text.startswith(start_prefix):
            start_para = para
        elif start_para is not None and text.startswith(end_prefix):
            end_para = para
            break
    if start_para is None or end_para is None:
        raise RuntimeError(f"Cannot find section {start_prefix} to {end_prefix}")

    body = doc._body._element
    children = list(body)
    start_idx = children.index(start_para._element)
    end_idx = children.index(end_para._element)
    for element in children[start_idx:end_idx]:
        body.remove(element)
    return end_para


def insert_paragraph(doc, ref_para, text="", style=None, font_size=10.5, bold=False, align=None):
    para = doc.add_paragraph(style=style)
    if text:
        run = para.add_run(text)
        set_run_font(run, size=font_size, bold=bold)
    if align is not None:
        para.alignment = align
    ref_para._element.addprevious(para._element)
    return para


def insert_table(doc, ref_para, headers, rows, font_size=9.5):
    table = doc.add_table(rows=1, cols=len(headers))
    table.style = "Table Grid"
    for idx, header in enumerate(headers):
        set_cell_text(table.rows[0].cells[idx], header, bold=True, size=font_size)
    for row in rows:
        cells = table.add_row().cells
        for idx, value in enumerate(row):
            set_cell_text(cells[idx], value, size=font_size)
    ref_para._element.addprevious(table._element)
    return table


def insert_picture(doc, ref_para, path, width_inches=6.6):
    para = doc.add_paragraph()
    para.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = para.add_run()
    run.add_picture(str(path), width=Inches(width_inches))
    ref_para._element.addprevious(para._element)


def insert_code(doc, ref_para, text, title=None, max_lines=None):
    if title:
        insert_paragraph(doc, ref_para, title, font_size=9.5, bold=True)
    lines = text.rstrip().splitlines()
    if max_lines:
        lines = lines[:max_lines]
    for line in lines:
        para = doc.add_paragraph()
        para.paragraph_format.left_indent = Inches(0.15)
        para.paragraph_format.space_after = Pt(0)
        run = para.add_run(line)
        set_run_font(run, name="Consolas", size=7.5)
        ref_para._element.addprevious(para._element)


def add_ci_section(doc, ref_para):
    workflow_text = WORKFLOW.read_text(encoding="utf-8")
    rerun_text = RERUN_SCRIPT.read_text(encoding="utf-8")

    insert_paragraph(doc, ref_para, "5.8 CI/持续集成执行说明", style="Heading 1", font_size=14, bold=True)
    insert_paragraph(
        doc,
        ref_para,
        "本项目的集成测试通过 GitHub Actions 自动执行，配置文件为 .github/workflows/backend-integration-tests.yml。"
        "该流程不是只在本地手动运行测试，而是在代码 push、pull request 和手动触发时，自动完成环境准备、前端测试、后端 Mock/Spring 集成回归、真实环境集成测试、失败用例收集和测试报告归档。",
    )

    insert_paragraph(doc, ref_para, "5.8.1 GitHub Actions 集成测试流程", style="Heading 2", font_size=12, bold=True)
    insert_paragraph(
        doc,
        ref_para,
        "CI 流程按“先基础回归、再真实依赖验证”的顺序执行。Mock/Spring 集成回归用于快速发现 Controller、Service、Dao 装配和接口返回问题；真实环境集成测试再通过 Docker Compose 启动 MySQL、Redis、RabbitMQ、Nacos，验证系统在接近部署环境下能否正常运行。",
    )
    insert_picture(doc, ref_para, FLOWCHART)
    insert_paragraph(doc, ref_para, "图5-1 GitHub Actions 集成测试流程图", font_size=9.5, align=WD_ALIGN_PARAGRAPH.CENTER)

    insert_paragraph(doc, ref_para, "5.8.2 CI 集成测试中的典型例子", style="Heading 2", font_size=12, bold=True)
    insert_table(
        doc,
        ref_para,
        ["测试类型", "对应代码或场景", "验证重点"],
        [
            (
                "Mock/Spring 集成回归",
                "SystemWebLayerIntegrationTest、EnterpriseWebLayerIntegrationTest、ShiftSchedulingWebLayerIntegrationTest",
                "验证 Web 层请求进入 Controller 后，能否完成 Service 调用、返回封装、异常分支处理和基础上下文加载。",
            ),
            (
                "服务间调用集成",
                "MessageServiceImpl 调用 SystemFeignService 获取邮箱，再调用 ThirdPartyFeignService 发送邮件；UserController 调用 ShiftSchedulingCalculateFeignService 判断员工是否忙碌。",
                "验证一个服务依赖另一个服务时，正常返回、远程调用失败、空结果等分支是否能被正确处理。",
            ),
            (
                "真实环境集成",
                "SystemServerRealEnvironmentIT、EnterpriseRealEnvironmentIT、ShiftSchedulingRealEnvironmentIT、各模块 *FunctionIT",
                "通过 Failsafe 和 real-it profile，在真实 MySQL、Redis、RabbitMQ、Nacos 条件下验证接口、数据库和外部依赖的组合行为。",
            ),
        ],
    )

    insert_paragraph(doc, ref_para, "5.8.3 GitHub Actions 配置文件说明", style="Heading 2", font_size=12, bold=True)
    insert_table(
        doc,
        ref_para,
        ["配置项", "实际配置", "作用"],
        [
            ("触发方式", "push 到 main/master、pull_request、workflow_dispatch", "覆盖日常提交、合并前检查和手动回归三种入口。"),
            ("前端测试", "Node.js 16，npm install，npm run test:ci", "先验证前端单元测试和覆盖率报告。"),
            ("后端回归", "JDK 8，mvn -pl sss-system-server,sss-enterprise,shift-scheduling-calculate-service -am test", "执行 Spring/Mock 集成回归，快速发现模块装配和接口行为问题。"),
            ("真实环境", "docker compose 启动 MySQL、Redis、RabbitMQ、Nacos，mvn -Preal-it verify", "验证后端服务在真实中间件环境下的集成行为。"),
            ("报告归档", "actions/upload-artifact 上传 surefire-reports、failsafe-reports、jacoco", "报告位置分两层：一是在 GitHub 仓库 Actions 页面中，进入 Continuous Integration Tests 的某次运行，在页面底部 Artifacts 区域下载 backend-surefire-reports、backend-failsafe-real-it-reports；二是在 CI 工作目录中，对应各模块 target/surefire-reports、target/failsafe-reports 和 target/site/jacoco。"),
            ("失败处理", "if: failure() 执行 scripts/rerun-failed-tests.ps1", "从测试报告中自动抽取失败用例，生成可单独重跑的 Maven 命令。"),
        ],
    )
    insert_code(doc, ref_para, workflow_text, "GitHub Actions 配置文件 .github/workflows/backend-integration-tests.yml 内容如下：")

    insert_paragraph(doc, ref_para, "5.8.4 失败测试套件设计与使用", style="Heading 2", font_size=12, bold=True)
    insert_paragraph(
        doc,
        ref_para,
        "本项目的失败测试套件是半自动生成的。第一次集成测试仍然按完整套件执行；如果 GitHub Actions 中 Maven 测试失败，后续步骤才会触发 rerun-failed-tests.ps1。脚本不会预先维护一张固定的失败清单，而是读取 Maven 生成的 TEST-*.xml 报告，识别 failure 或 error 节点，再按模块生成 -Dtest 或 -Dit.test 的重跑命令。",
    )
    insert_paragraph(
        doc,
        ref_para,
        "这里所说的“测试报告”不是本 Word 报告中的某个章节附件，而是 CI 执行时生成的构建产物。在线查看时进入 GitHub 仓库的 Actions 页面，选择名为 Continuous Integration Tests 的运行记录，在 Artifacts 中下载；本地查看时进入对应模块的 target/surefire-reports 或 target/failsafe-reports 目录，打开 TEST-*.xml 或同名 .txt 文件。",
    )
    insert_table(
        doc,
        ref_para,
        ["阶段", "自动化内容", "报告或输出位置", "人工动作"],
        [
            (
                "第一次集成运行",
                "GitHub Actions 执行完整 Maven test 或 real-it verify。",
                "Surefire: 各模块 target/surefire-reports/TEST-*.xml；Failsafe: 各模块 target/failsafe-reports/TEST-*.xml。",
                "无需人工挑选用例。",
            ),
            (
                "失败用例识别",
                "if: failure() 触发 rerun-failed-tests.ps1，扫描 failure/error 节点。",
                "失败用例表和重跑命令打印在 GitHub Actions 日志中。",
                "查看日志，确认失败类和失败方法。",
            ),
            (
                "报告归档",
                "upload-artifact 上传 surefire-reports、failsafe-reports 和 JaCoCo。",
                "GitHub Actions 运行记录页面底部 Artifacts 区域：backend-surefire-reports、backend-failsafe-real-it-reports；下载后可看到各模块 target/surefire-reports、target/failsafe-reports、target/site/jacoco。",
                "下载 artifact，结合 XML/TXT 报告定位失败原因。",
            ),
            (
                "单独重跑",
                "脚本默认只生成命令；加 -Execute 后可自动执行失败用例重跑。",
                "本地或 CI 日志输出重跑结果。",
                "修复代码后执行脚本给出的 Maven 命令或重新触发 workflow。",
            ),
        ],
    )
    insert_code(
        doc,
        ref_para,
        "\n".join(
            [
                "失败套件生成脚本关键逻辑摘录：",
                "1. 扫描 target/surefire-reports 或 target/failsafe-reports 下的 TEST-*.xml。",
                "2. 找到 testcase 中包含 failure 或 error 的节点。",
                "3. 将 JUnit 参数化用例名中的 [0]、(case) 后缀清理掉，生成 Maven 可识别的 Class#method 选择器。",
                "4. Surefire 失败用例生成 mvn ... -Dtest=Class#method test。",
                "5. Failsafe 失败用例生成 mvn ... -Dit.test=Class#method verify。",
            ]
        ),
    )

    insert_paragraph(doc, ref_para, "5.8.5 小结", style="Heading 2", font_size=12, bold=True)
    insert_paragraph(
        doc,
        ref_para,
        "因此，本项目的 CI 集成测试过程可以概括为：GitHub Actions 负责自动搭建环境、执行完整测试、保留测试报告；失败套件脚本负责把首次失败结果转化为可重跑命令；开发人员再根据 Surefire/Failsafe 报告和 Actions 日志修复问题并重新触发 CI。这样既保留了完整集成测试的覆盖面，也提高了失败定位和回归验证效率。",
    )


def main():
    if not SOURCE.exists():
        raise FileNotFoundError(SOURCE)
    make_flowchart()
    temp = OUTPUT.with_suffix(".tmp.docx")
    shutil.copyfile(SOURCE, temp)
    doc = Document(str(temp))
    ref_para = remove_section(doc, "5.8", "5.9")
    add_ci_section(doc, ref_para)
    doc.save(str(OUTPUT))
    temp.unlink(missing_ok=True)
    print(OUTPUT)
    print(FLOWCHART)


if __name__ == "__main__":
    main()
