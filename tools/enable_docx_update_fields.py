from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import shutil
import tempfile
from xml.etree import ElementTree as ET


W_NS = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
ET.register_namespace("w", W_NS)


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
    tmp = Path(tempfile.mkstemp(suffix=".docx")[1])
    settings_name = "word/settings.xml"
    with ZipFile(path, "r") as zin, ZipFile(tmp, "w", ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            data = zin.read(item.filename)
            if item.filename == settings_name:
                root = ET.fromstring(data)
                existing = root.find(f"{{{W_NS}}}updateFields")
                if existing is None:
                    existing = ET.Element(f"{{{W_NS}}}updateFields")
                    root.insert(0, existing)
                existing.set(f"{{{W_NS}}}val", "true")
                data = ET.tostring(root, encoding="utf-8", xml_declaration=True)
            zout.writestr(item, data)
    shutil.move(str(tmp), path)
    print(f"Enabled updateFields in {path}")


if __name__ == "__main__":
    main()
