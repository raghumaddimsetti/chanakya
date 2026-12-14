from pathlib import Path
from subprocess import run
from xml.etree import ElementTree

resources = Path(__file__).resolve().parents[1] / "app/src/main/res"
strings = ElementTree.parse(resources / "values/strings.xml")
output = resources / "raw"
output.mkdir(exist_ok=True)
for item in strings.findall("string"):
    destination = output / (item.attrib["name"] + ".wav")
    run(["espeak-ng", "-v", "te", "-s", "125", "-w", str(destination), item.text], check=True)
    if destination.stat().st_size <= 44:
        raise RuntimeError(f"Missing audio in {destination}")
