from pathlib import Path

from PIL import Image, ImageDraw, ImageFont


OUT = Path("artifacts/backend_surefire_reports_directory.png")


def pick_font():
    for candidate in [
        "C:/Windows/Fonts/msyh.ttc",
        "C:/Windows/Fonts/simhei.ttf",
        "C:/Windows/Fonts/simsun.ttc",
    ]:
        if Path(candidate).exists():
            return candidate
    return None


def main():
    OUT.parent.mkdir(exist_ok=True)
    lines = [
        ("backend-surefire-reports", "#1f2937"),
        ("|-- common", "#1f2937"),
        ("|   |-- shift-scheduling-calculate", "#1f2937"),
        ("|   |   `-- target", "#1f2937"),
        ("|   |       |-- surefire-reports    单元测试/回归测试结果（.txt 与 TEST-*.xml）", "#2563eb"),
        ("|   |       `-- site/jacoco         JaCoCo 覆盖率报告", "#059669"),
        ("|   `-- sss-system", "#1f2937"),
        ("|       `-- target", "#1f2937"),
        ("|           |-- surefire-reports", "#2563eb"),
        ("|           `-- site/jacoco", "#059669"),
        ("|-- framework", "#1f2937"),
        ("|   |-- sss-common", "#1f2937"),
        ("|   |   `-- target", "#1f2937"),
        ("|   |       |-- surefire-reports", "#2563eb"),
        ("|   |       `-- site/jacoco", "#059669"),
        ("|   `-- sss-feign", "#1f2937"),
        ("|       `-- target", "#1f2937"),
        ("|           |-- surefire-reports", "#2563eb"),
        ("|           `-- site/jacoco", "#059669"),
        ("`-- service", "#1f2937"),
        ("    `-- shift-scheduling-calculate-service", "#1f2937"),
        ("        `-- target", "#1f2937"),
        ("            `-- surefire-reports", "#2563eb"),
    ]

    font_path = pick_font()
    font = ImageFont.truetype(font_path, 30) if font_path else ImageFont.load_default()
    title_font = ImageFont.truetype(font_path, 42) if font_path else ImageFont.load_default()
    small_font = ImageFont.truetype(font_path, 24) if font_path else ImageFont.load_default()

    width = 1560
    line_h = 42
    start_y = 185
    legend_h = 96
    height = start_y + len(lines) * line_h + legend_h + 75
    img = Image.new("RGB", (width, height), "#ffffff")
    draw = ImageDraw.Draw(img)

    draw.rounded_rectangle((35, 30, width - 35, 122), radius=18, fill="#eff6ff", outline="#bfdbfe", width=2)
    draw.text((70, 52), "backend-surefire-reports 目录结构图", font=title_font, fill="#111827")
    draw.text((70, 132), "GitHub Actions artifact 下载后形成的测试报告目录", font=small_font, fill="#4b5563")

    for index, (line, color) in enumerate(lines):
        draw.text((70, start_y + index * line_h), line, font=font, fill=color)

    legend_y = start_y + len(lines) * line_h + 24
    draw.rounded_rectangle((70, legend_y, width - 70, legend_y + legend_h), radius=14, fill="#f9fafb", outline="#e5e7eb", width=2)
    draw.text((95, legend_y + 18), "说明：surefire-reports 保存测试执行结果；site/jacoco 保存覆盖率报告。", font=small_font, fill="#374151")
    draw.text((95, legend_y + 52), ".txt 便于人工查看，TEST-*.xml 便于 CI 和失败套件脚本自动解析。", font=small_font, fill="#374151")

    img.save(OUT)
    print(OUT.resolve())


if __name__ == "__main__":
    main()
