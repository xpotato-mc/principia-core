"""Check base textures. GUI, particle atlas and shader buffers have their own sizes."""
import struct
from pathlib import Path

root = Path(__file__).resolve().parents[1]
files = sorted(root.glob("*/src/main/resources/assets/*/textures/[bi]*/*.png"))
count = 0
for path in files:
    if path.parent.name not in {"block", "item"}:
        continue
    with path.open("rb") as stream:
        header = stream.read(24)
    if (len(header) != 24 or header[:16] != b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR"
            or struct.unpack(">II", header[16:]) != (16, 16)):
        raise SystemExit(f"Expected 16x16 PNG: {path.relative_to(root)}")
    count += 1
if not count:
    raise SystemExit("No block or item textures found")
print(f"Checked {count} textures at 16x16")
