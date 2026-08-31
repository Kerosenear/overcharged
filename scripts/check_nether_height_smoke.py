"""Read-only roof/storage and old-floor checks on an isolated generated Nether."""
import argparse
from functools import lru_cache
from pathlib import Path
import zlib

from check_nether_support_smoke import read_nbt


class World:
    def __init__(self, path):
        self.path = path

    @lru_cache(None)
    def sections(self, cx, cz):
        path = self.path / "DIM-1/region" / f"r.{cx // 32}.{cz // 32}.mca"
        with path.open("rb") as file:
            file.seek(4 * (cx % 32 + (cz % 32) * 32))
            offset = int.from_bytes(file.read(4), "big") >> 8
            assert offset, (cx, cz)
            file.seek(offset * 4096)
            length = int.from_bytes(file.read(4), "big")
            assert file.read(1) == b"\x02"
            data = read_nbt(zlib.decompress(file.read(length - 1)))
        assert data["Status"] == "minecraft:full", (cx, cz, data["Status"])
        return {s["Y"]: s["block_states"] for s in data["sections"] if "block_states" in s}

    def block(self, x, y, z):
        states = self.sections(x // 16, z // 16).get(y // 16)
        if states is None:
            return "minecraft:air"
        palette = states["palette"]
        if len(palette) == 1:
            return palette[0]["Name"]
        bits = max(4, (len(palette) - 1).bit_length())
        per_long = 64 // bits
        index = y % 16 * 256 + z % 16 * 16 + x % 16
        packed = states["data"][index // per_long] & ((1 << 64) - 1)
        return palette[(packed >> (index % per_long * bits)) & ((1 << bits) - 1)]["Name"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--old-world", type=Path)
    parser.add_argument("--chunk-x", type=int, default=18)
    parser.add_argument("--chunk-z", type=int, default=-9)
    parser.add_argument("--chunks", type=int, default=9)
    args = parser.parse_args()
    world = World(args.world)
    old = World(args.old_world) if args.old_world else None
    columns, bedrock = 0, 0
    for z in range(args.chunk_z * 16, (args.chunk_z + args.chunks) * 16):
        for x in range(args.chunk_x * 16, (args.chunk_x + args.chunks) * 16):
            assert world.block(x, 226, z) == "minecraft:bedrock", ("missing roof", x, z)
            assert world.block(x, 0, z) == "minecraft:bedrock", ("missing floor", x, z)
            for y in range(227, 256):
                assert world.block(x, y, z) == "minecraft:air", ("filled roof padding", x, y, z)
            if old:
                assert old.block(x, 191, z) == "minecraft:bedrock", ("old roof", x, z)
                for y in range(5):
                    was_bedrock = old.block(x, y, z) == "minecraft:bedrock"
                    assert was_bedrock == (world.block(x, y, z) == "minecraft:bedrock"), ("moved lower bedrock", x, y, z)
                    bedrock += was_bedrock
            columns += 1
    print(f"PASS: {columns} columns, roof at 226 (+35), all 227..255 air, floor at 0; "
          f"{bedrock} original lower bedrock blocks preserved.")


if __name__ == "__main__":
    main()
