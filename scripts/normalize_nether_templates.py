"""One-time, opt-in normalization of the six simple nether-brick test templates.

Run with --write to update the NBT assets. Exact originals are kept under build/.
This is deliberately not a build task: future authored templates must not be
silently replaced. The Java worldGenerationChecks task validates their ports.
"""
import argparse
import gzip
import io
from pathlib import Path
import shutil
import struct

ROOT = Path(__file__).resolve().parents[1]
TEMPLATES = ROOT / "src/main/resources/data/overcharged/structure/nether_megastructure/test_structure"


def read_nbt(path):
    stream = io.BytesIO(gzip.decompress(path.read_bytes()))

    def number(fmt):
        return struct.unpack(fmt, stream.read(struct.calcsize(fmt)))[0]

    def string():
        return stream.read(number(">H")).decode("utf-8")

    def payload(kind):
        if kind in (1, 2, 3, 4, 5, 6):
            return number({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind])
        if kind == 8:
            return string()
        if kind == 9:
            element, length = number(">b"), number(">i")
            return [payload(element) for _ in range(length)]
        if kind == 10:
            result = {}
            while child := number(">b"):
                name = string()
                result[name] = payload(child)
            return result
        raise ValueError(f"Unexpected tag {kind}; refusing to rewrite an authored template")

    assert number(">b") == 10 and string() == ""
    result = payload(10)
    assert not result["entities"] and result["palette"] == [{"Name": "minecraft:nether_bricks"}]
    assert set(result) == {"size", "entities", "blocks", "palette", "DataVersion"}
    assert all(set(b) == {"pos", "state"} and b["state"] == 0 for b in result["blocks"])
    return result


def encode(size, coordinates, version):
    data = bytearray()

    def add(fmt, *values):
        data.extend(struct.pack(fmt, *values))

    def string(value):
        encoded = value.encode("utf-8")
        add(">H", len(encoded))
        data.extend(encoded)

    def tag(kind, name):
        add(">b", kind)
        string(name)

    tag(10, "")
    tag(9, "size")
    add(">bi", 3, 3)
    add(">iii", *size)
    tag(9, "entities")
    add(">bi", 10, 0)
    tag(9, "blocks")
    add(">bi", 10, len(coordinates))
    for x, y, z in sorted(coordinates, key=lambda p: (p[1], p[2], p[0])):
        tag(9, "pos")
        add(">bi", 3, 3)
        add(">iii", x, y, z)
        tag(3, "state")
        add(">i", 0)
        add(">b", 0)
    tag(9, "palette")
    add(">bi", 10, 1)
    tag(8, "Name")
    string("minecraft:nether_bricks")
    add(">b", 0)
    tag(3, "DataVersion")
    add(">i", version)
    add(">b", 0)
    return gzip.compress(bytes(data), mtime=0)


def normalized(name, data):
    if name == "stairs":
        # Preserve every original step and landing height; only widen by one block.
        profile = {(b["pos"][1], b["pos"][2]) for b in data["blocks"]}
        return (24, 14, 48), {(x, y, z) for y, z in profile for x in range(24)}
    size, occupied = {
        "bridge": ((24, 2, 48), lambda x, z: True),
        # Base corner exits EAST and SOUTH, not NORTH and WEST.
        "corner": ((36, 2, 36), lambda x, z: x < 24 or z < 24),
        "crossroads": ((48, 2, 48), lambda x, z: 12 <= x < 36 or 12 <= z < 36),
        "dead_end": ((24, 2, 24), lambda x, z: True),
        # Base T exits NORTH, SOUTH and EAST; placed at cell X + 12.
        "three_way_crossroads": ((36, 2, 48), lambda x, z: x < 24 or 12 <= z < 36),
    }[name]
    return size, {(x, y, z) for x in range(size[0]) for y in range(size[1]) for z in range(size[2]) if occupied(x, z)}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    # This migration owns only the original six floor prototypes, never newly
    # authored support assets or decorative variants added to the same directory.
    for name in ("bridge", "corner", "crossroads", "dead_end", "stairs", "three_way_crossroads"):
        path = TEMPLATES / f"{name}.nbt"
        data = read_nbt(path)
        size, coordinates = normalized(path.stem, data)
        current = {tuple(b["pos"]) for b in data["blocks"]}
        changed = tuple(data["size"]) != size or current != coordinates
        print(f"{path.name}: {data['size']} -> {size}, {len(current)} -> {len(coordinates)} blocks, "
              + ("normalize" if changed else "already aligned"))
        if args.write and changed:
            backup = ROOT / "build/nbt-before-seam-fix" / path.name
            backup.parent.mkdir(parents=True, exist_ok=True)
            if not backup.exists():
                shutil.copy2(path, backup)
            path.write_bytes(encode(size, coordinates, data["DataVersion"]))
            checked = read_nbt(path)
            assert tuple(checked["size"]) == size and {tuple(b["pos"]) for b in checked["blocks"]} == coordinates


if __name__ == "__main__":
    main()
