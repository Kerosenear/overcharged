"""Read-only comparison of an isolated saved Nether with worldGenerationChecks output."""
import argparse
from collections import Counter
import json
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

    failures, protected, natural_ores = [], 0, 0
    for block in expected["blocks"]:
        actual = block_at(block["x"], block["y"], block["z"])
        if block["Support"] and actual == "minecraft:bedrock":
            protected += 1
        elif block["Name"] == "minecraft:netherrack" and actual in ("minecraft:nether_gold_ore", "minecraft:nether_quartz_ore"):
            # Vanilla underground_ores runs after surface_structures and can
            # replace the author's netherrack in alley planter beds.
            natural_ores += 1
        elif actual != block["Name"]:
            failures.append((block["x"], block["y"], block["z"], block["Name"], actual))
    start = chunk(expected["ChunkX"], expected["ChunkZ"])["structures"]["starts"]["overcharged:nether_megastructure"]
    supports = [piece for piece in start["Children"] if "MegaSupport" in piece]
    assert len(supports) == expected["SupportPieces"], (len(supports), expected["SupportPieces"])
    if expected.get("RequireStairs", True):
        assert any(piece["MegaSupport"].get("Low") for piece in supports), "No saved stair support"
        assert any(piece["MegaSupport"]["FloorY"] == 58 for piece in supports), "No saved floor-two support"
    if expected.get("RequireSolids"):
        assert any("/solid_" in piece["Template"] for piece in supports), "No saved solid foundation"
        for piece in supports:
            if piece["Template"].endswith("/solid_full"):
                assert piece.get("MegaExpandedSolidOrigin"), "Missing normalized facade origin flag"
                assert piece["TPX"] % 48 == 47 and piece["TPZ"] % 48 == 47, "Facade core shifted on reload"
    if expected.get("SupportVersion"):
        assert all(piece["MegaSupport"].get("Version") == expected["SupportVersion"] for piece in supports)
        assert all("test_structure" not in piece["Template"] for piece in start["Children"])
    if expected.get("RequirePathways"):
        assert all("pillars_9/pillars_9" in piece["Template"] and piece["MegaSupport"].get("Narrow") for piece in supports)
        layouts = [piece for piece in start["Children"] if not any(tag in piece for tag in ("MegaSupport", "MegaRemnant", "MegaLoot", "MegaSolidFacade"))]
        assert layouts and all((piece.get("MegaNarrowMask") or piece.get("MegaAssembly")) and "_extra_small" in piece["Template"] for piece in layouts)
    if expected.get("RequirePipes"):
        assert all("pillars_9/pillars_9" in piece["Template"] and piece["MegaSupport"].get("Narrow") for piece in supports)
        layouts = [piece for piece in start["Children"]
                   if not any(tag in piece for tag in ("MegaSupport", "MegaRemnant", "MegaLoot", "MegaSolidFacade")) and not piece.get("MegaArchitectureLayer")]
        assert layouts and all((piece.get("MegaNarrowMask") or piece.get("MegaAssembly")) and "_extra_small" in piece["Template"] for piece in layouts)
        pipe_layers = [piece for piece in start["Children"] if piece.get("MegaArchitectureLayer") or piece.get("MegaAssembly")]
        assert pipe_layers and all(piece["MegaArchitecture"]["Set"] == "pipes"
                                   and piece["MegaArchitecture"]["Variant"] == "pipe" for piece in pipe_layers)
    elif not expected.get("RequirePathways"):
        assert all("extra_small" not in piece["Template"] for piece in start["Children"])
    if expected.get("RequireCracks"):
        masonry = [piece for piece in start["Children"] if "MegaLoot" not in piece]
        assert all("MegaCracks" in piece for piece in masonry), "Missing saved fracture settings"
        assert all(piece["MegaCracks"] == expected["CrackSettings"] for piece in masonry), "Fracture seed/settings were not preserved"
        assert any(block["Name"] == "minecraft:cracked_nether_bricks" and block["Support"] for block in expected["blocks"]), "No cracked foundation sample"
        assert any(block["Name"] == "minecraft:cracked_nether_bricks" and not block["Support"] for block in expected["blocks"]), "No cracked layout sample"
        assert all("pillars_2" not in piece["Template"] for piece in supports), "Disabled pillars_2 generated"
        assert all(piece["MegaSupport"].get("DensePillars7") for piece in supports if "pillars_7" in piece["Template"]), "Sparse new pillars_7"
        if expected.get("SupportVersion", 0) >= 5:
            assert all(bool(piece["MegaSupport"].get("DensePillars3")) == bool(expected.get("DensePillars3", True))
                       for piece in supports if "pillars_3" in piece["Template"]), "Wrong saved pillars_3 spacing"
    if "Architecture" in expected:
        actual_architecture = []
        for piece in start["Children"]:
            if "MegaArchitecture" not in piece:
                continue
            spec = dict(piece["MegaArchitecture"])
            spec["Layer"] = int(bool(piece.get("MegaArchitectureLayer")))
            assert 0 <= spec["Window"] < 9
            if spec["Layer"]:
                assert piece["Template"].endswith("/architecture/" + spec["Module"] + "/" + spec["Variant"])
            actual_architecture.append(spec)
        normalize = lambda items: Counter(json.dumps(item, sort_keys=True) for item in items)
        assert normalize(actual_architecture) == normalize(expected["Architecture"]), "Saved architecture identity/window mismatch"
    if "Assemblies" in expected:
        normalize = lambda items: Counter(json.dumps(item, sort_keys=True) for item in items)
        actual_assemblies = [piece["MegaAssembly"] for piece in start["Children"] if "MegaAssembly" in piece]
        assert normalize(actual_assemblies) == normalize(expected["Assemblies"]), "Saved room/doorway/ruin assembly mismatch"
        if expected.get("RequireRooms"):
            assert any(assembly["Rooms"] for assembly in actual_assemblies), "No saved room selection"
            assert any(assembly["Architecture"]["Ruined"] for assembly in actual_assemblies), "No ruined assembly sample"
    if "FoundationAssemblies" in expected:
        normalize = lambda items: Counter(json.dumps(item, sort_keys=True) for item in items)
        actual_foundations = [piece["MegaFoundationAssembly"] for piece in supports if "MegaFoundationAssembly" in piece]
        assert normalize(actual_foundations) == normalize(expected["FoundationAssemblies"]), "Saved room foundation/erosion mismatch"
    if "Loot" in expected:
        normalize = lambda items: Counter(json.dumps(item, sort_keys=True) for item in items)
        assert normalize(piece["MegaLoot"] for piece in start["Children"] if "MegaLoot" in piece) == normalize(item["Spec"] for item in expected["Loot"]), "Saved loot selection mismatch"
        for item in expected["Loot"]:
            for chest in item["Spec"]["Chests"]:
                x, y, z = (item[axis] + chest[axis] for axis in ("X", "Y", "Z"))
                entity = next((e for e in chunk(x // 16, z // 16).get("block_entities", []) if (e["x"], e["y"], e["z"]) == (x, y, z)), None)
                assert entity and entity.get("LootTable") == "minecraft:chests/end_city_treasure" and entity.get("LootTableSeed") == chest["Seed"], ("Missing real loot block entity", x, y, z, entity)
    if "Remnants" in expected:
        normalize = lambda items: Counter(json.dumps(item, sort_keys=True) for item in items)
        assert normalize(piece["MegaRemnant"] for piece in start["Children"] if "MegaRemnant" in piece) == normalize(expected["Remnants"]), "Saved remnant selection mismatch"
        for piece in start["Children"]:
            if "MegaRemnant" in piece:
                assert not any(tag in piece for tag in ("MegaAssembly", "MegaArchitecture", "MegaSupport")), "Remnant spawned layout/architecture"
    if "Decor" in expected:
        actual_decor = [piece["Template"] for piece in start["Children"]
                        if "/decor/" in piece.get("Template", "") or piece.get("Template", "").endswith("/architecture/bridge_small/thick_columns")]
        assert Counter(actual_decor) == Counter(expected["Decor"]), "Saved context-decor pieces mismatch"
    if expected.get("RequireOldCity"):
        assert expected["Decor"], "Old-city sample has no decor"
        assert not any("MegaArchitecture" in piece for piece in start["Children"]), "Old city received regular architecture"
    assert not failures, f"{len(failures)} mismatches: {failures[:20]}"
    print(f"PASS: {len(expected['blocks'])} saved blocks, {protected} preserved bedrock positions, "
          f"{len(supports)} serialized support assemblies, {natural_ores} later vanilla ore replacements.")


if __name__ == "__main__":
    main()
