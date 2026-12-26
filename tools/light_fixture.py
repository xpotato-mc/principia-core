"""Build the empty 5³ GameTest volume for Java 1.21.1. No game assets needed."""
import gzip
from pathlib import Path
from struct import pack

def string(s):
    return pack(">H", len(s)) + s.encode("ascii")

def tag(kind, name, value):
    return bytes([kind]) + string(name) + value

def ints(*values):
    return pack(">Bi" + "i"*len(values), 3, len(values), *values)

def compounds(*entries):
    return pack(">Bi", 10, len(entries)) + b"".join(x + b"\0" for x in entries)

data = tag(10, "", tag(3, "DataVersion", pack(">i", 3955)) +
           tag(9, "size", ints(5, 5, 5)) +
           tag(9, "palette", compounds(tag(8, "Name", string("minecraft:air")))) +
           tag(9, "blocks", compounds(tag(9, "pos", ints(2, 2, 2)) + tag(3, "state", pack(">i", 0)))) +
           tag(9, "entities", compounds()) + b"\0")
path = Path(__file__).resolve().parents[1] / "neoforge/src/gameTest/resources/data/minecraft/structure/xp_photometry.nbt"
path.parent.mkdir(parents=True, exist_ok=True)
path.write_bytes(gzip.compress(data, mtime=0))
