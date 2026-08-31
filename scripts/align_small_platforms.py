"""Opt-in alignment of the six plain-brick layout/*_small prototypes only."""
import argparse
import shutil
from normalize_nether_templates import ROOT, encode, read_nbt


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--write', action='store_true')
    args = parser.parse_args()
    folder = ROOT / 'src/main/resources/data/overcharged/structure/nether_megastructure/layout'
    shapes = {
        'bridge': ((6, 2, 48), lambda x, z: True),
        'corner': ((27, 2, 27), lambda x, z: x >= 21 or z >= 21),
        'crossroads': ((48, 2, 48), lambda x, z: 21 <= x < 27 or 21 <= z < 27),
        'dead_end': ((6, 2, 24), lambda x, z: True),
        'three_way_crossroads': ((48, 2, 27), lambda x, z: 21 <= x < 27 or z >= 21),
    }
    for name in (*shapes, 'stairs'):
        path = folder / f'{name}_small.nbt'
        data = read_nbt(path)
        if name == 'stairs':
            size = (6, 14, 48)
            profile = {(b['pos'][1], b['pos'][2]) for b in data['blocks']}
            coords = {(x, y, z) for y, z in profile for x in range(6)}
        else:
            size, occupied = shapes[name]
            coords = {(x, y, z) for x in range(size[0]) for y in range(2) for z in range(size[2]) if occupied(x, z)}
        changed = tuple(data['size']) != size or coords != {tuple(b['pos']) for b in data['blocks']}
        print(f'{path.name}: {data["size"]} -> {size}; ' + ('align' if changed else 'already aligned'))
        if args.write and changed:
            backup = ROOT / 'build/nbt-before-small-platform-alignment' / path.name
            backup.parent.mkdir(parents=True, exist_ok=True)
            if not backup.exists():
                shutil.copy2(path, backup)
            path.write_bytes(encode(size, coords, data['DataVersion']))


if __name__ == '__main__':
    main()
