"""Reads the decompiled Terramity 0.9.8 block classes and prints each block's properties, for writing the port's
block table by hand. Usage: python3 -I inspect_blocks.py <decompiled net/mcreator/terramity dir> [id ...]"""
import re
import sys
from pathlib import Path

src = Path(sys.argv[1])
reg = (src / 'init/TerramityModBlocks.java').read_text()
classes = dict(re.findall(r'REGISTRY\.register\(\s*"([a-z0-9_]+)",\s*\(\) -> new (\w+)\(', reg))
wanted = sys.argv[2:] or sorted(classes)
for bid in wanted:
    cls = classes.get(bid)
    if not cls:
        print(bid, 'NOT REGISTERED')
        continue
    t = (src / 'block' / (cls + '.java')).read_text()
    sup = re.search(r'extends (\w+)', t).group(1)
    sound = re.search(r'SoundType\.(f_\d+_)', t)
    strength = re.search(r'm_60913_\(([^)]*)\)', t) or re.search(r'm_60978_\(([^)]*)\)', t)
    light = re.search(r'm_60953_\(s -> (\d+)\)', t)
    flags = [n for n, k in (('tool', 'm_60999_'), ('noOcc', 'm_60955_'), ('noColl', 'm_60910_'), ('ticks', 'm_60977_'),
                            ('be', 'EntityBlock'), ('use', 'm_6227_'), ('step', 'm_7892_'), ('tick', 'm_213897_'),
                            ('shape', 'm_5940_')) if k in t]
    print(f"{bid:40} {sup:22} {sound.group(1) if sound else '-':11} {strength.group(1) if strength else '-':12} "
          f"light={light.group(1) if light else 0} {' '.join(flags)}")
