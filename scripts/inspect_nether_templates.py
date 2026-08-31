"""Read-only summary of authored Nether megastructure NBT templates."""
import gzip
import io
import struct
import sys
from collections import Counter
from pathlib import Path


def read_nbt(path: Path):
    stream = io.BytesIO(gzip.decompress(path.read_bytes()))

    def number(fmt):
        return struct.unpack(fmt, stream.read(struct.calcsize(fmt)))[0]

    def string():
        return stream.read(number(">H")).decode("utf-8")

    def payload(kind):
        if kind in (1, 2, 3, 4, 5, 6):
            return number({1: ">b", 2: ">h", 3: ">i", 4: ">q", 5: ">f", 6: ">d"}[kind])
        if kind == 7:
            return stream.read(number(">i"))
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
        if kind in (11, 12):
            length = number(">i")
            fmt = ">i" if kind == 11 else ">q"
            return [number(fmt) for _ in range(length)]
        raise ValueError(f"Unsupported NBT tag {kind}")

    assert number(">b") == 10
    string()
    return payload(10)


def summarize(path: Path):
    data = read_nbt(path)
    palette = [state["Name"] for state in data["palette"]]
    blocks = [(tuple(block["pos"]), palette[block["state"]]) for block in data["blocks"]]
    visible = [(pos, state) for pos, state in blocks if state not in {
        "minecraft:air", "minecraft:structure_void", "minecraft:structure_block"
    }]
    bounds = None if not visible else tuple((min(p[i] for p, _ in visible), max(p[i] for p, _ in visible)) for i in range(3))
    explicit_air = [pos for pos, state in blocks if state == "minecraft:air"]
    air_bounds = None if not explicit_air else tuple((min(p[i] for p in explicit_air), max(p[i] for p in explicit_air)) for i in range(3))
    print(f"{path.as_posix()}: size={tuple(data['size'])} visible={len(visible)} explicit_air={len(explicit_air)} bounds={bounds} air_bounds={air_bounds}")
    print("  " + ", ".join(f"{name}={count}" for name, count in Counter(state for _, state in visible).most_common()))


if __name__ == "__main__":
    for argument in sys.argv[1:]:
        path = Path(argument)
        if path.is_dir():
            for item in sorted(path.rglob("*.nbt")):
                summarize(item)
        else:
            summarize(path)
