"""Package the compiled Java 21 classes and stock assets into a desktop JAR."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import sys

root = Path(__file__).resolve().parents[1]
classes, destination = map(Path, sys.argv[1:])
manifest = "Manifest-Version: 1.0\r\nMain-Class: vn.benmu.Main\r\n\r\n"
with ZipFile(destination, "w", ZIP_DEFLATED, compresslevel=5) as jar:
    jar.writestr("META-INF/MANIFEST.MF", manifest)
    for item in sorted(classes.rglob("*.class")):
        if "IntegrationChecks" not in item.name and "NinjaGameTest" not in item.name and "NavigationChecks" not in item.name and "PolishChecks" not in item.name:
            jar.write(item, item.relative_to(classes))
    for item in sorted((root / "src/main/resources").rglob("*")):
        if item.is_file() and item.suffix != ".mp3":
            jar.write(item, item.relative_to(root / "src/main/resources"))
