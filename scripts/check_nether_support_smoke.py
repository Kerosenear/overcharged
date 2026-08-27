"""Read-only comparison of an isolated saved Nether with worldGenerationChecks output."""
import argparse
from functools import lru_cache
import gzip
import io
from pathlib import Path
import struct
import zlib


def read_nbt(raw):
    stream = io.BytesIO(raw)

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
        if kind in (7, 11, 12):
            return [number({7: ">b", 11: ">i", 12: ">q"}[kind]) for _ in range(number(">i"))]
        raise ValueError(f"Unknown NBT tag: {kind}")

    assert number(">b") == 10
    string()
    return payload(10)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("expected", type=Path)
    args = parser.parse_args()
    expected = read_nbt(gzip.decompress(args.expected.read_bytes()))

    @lru_cache(None)
    def chunk(cx, cz):
        path = args.world / "DIM-1/region" / f"r.{cx // 32}.{cz // 32}.mca"
        with path.open("rb") as region:
            region.seek(4 * ((cx % 32) + (cz % 32) * 32))
            location = int.from_bytes(region.read(4), "big")
            assert location >> 8, f"Missing chunk {cx},{cz}"
            region.seek((location >> 8) * 4096)
            length = int.from_bytes(region.read(4), "big")
            compression = region.read(1)[0]
            data = region.read(length - 1)
            assert compression == 2, f"Expected zlib chunk, got {compression}"
            return read_nbt(zlib.decompress(data))

    def block_at(x, y, z):
        data = chunk(x // 16, z // 16)
        section = next((s for s in data["sections"] if s["Y"] == y // 16), None)
        if not section or "block_states" not in section:
            return "minecraft:air"
        states = section["block_states"]
        palette = states["palette"]
        if len(palette) == 1:
            return palette[0]["Name"]
        bits = max(4, (len(palette) - 1).bit_length())
        per_long = 64 // bits
        index = (y % 16) * 256 + (z % 16) * 16 + x % 16
        packed = states["data"][index // per_long] & ((1 << 64) - 1)
        return palette[(packed >> ((index % per_long) * bits)) & ((1 << bits) - 1)]["Name"]

    failures, protected = [], 0
    for block in expected["blocks"]:
        actual = block_at(block["x"], block["y"], block["z"])
        if block["Support"] and actual == "minecraft:bedrock":
            protected += 1
        elif actual != block["Name"]:
            failures.append((block["x"], block["y"], block["z"], block["Name"], actual))
    start = chunk(expected["ChunkX"], expected["ChunkZ"])["structures"]["starts"]["overcharged:nether_megastructure"]
    supports = [piece for piece in start["Children"] if "MegaSupport" in piece]
    assert len(supports) == expected["SupportPieces"], (len(supports), expected["SupportPieces"])
    assert any(piece["MegaSupport"].get("Low") for piece in supports), "No saved stair support"
    assert any(piece["MegaSupport"]["FloorY"] == 58 for piece in supports), "No saved floor-two support"
    assert not failures, f"{len(failures)} mismatches: {failures[:20]}"
    print(f"PASS: {len(expected['blocks'])} saved blocks, {protected} preserved bedrock positions, "
          f"{len(supports)} serialized support assemblies including stairs and floor two.")


if __name__ == "__main__":
    main()
