#!/usr/bin/env python3
"""Write the one glyph-school table (docs/progression/spellcraft.md, How it weaves) from ars_data.py's GLYPHS.

    python3 -I tools/progression/generators/ars/glyph_schools.py

Writes datapacks/exile-progression/data/exile_core/exile/spellcraft/glyph_schools/ars_nouveau.json: every kept glyph
with an Iron's school, keyed by its glyph id. Exile Core's GlyphSchools reads it for marks, stains, crystals and
dual-casting. Glyphs without a school are left out (they're school-less). Needs no content index, so it never touches
the Ars data pack that ars_gen.py writes.
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ars_data import GLYPHS, glyph_item  # noqa: E402

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.dirname(HERE))))
OUT = os.path.join(REPO, "datapacks/exile-progression/data/exile_core/exile/spellcraft/glyph_schools/ars_nouveau.json")

table = {glyph_item(name): school for name, (tier, school, cut, *_rest) in sorted(GLYPHS.items()) if school and not cut}
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w") as f:
    json.dump({"glyphs": table}, f,
              indent=2, sort_keys=False)
    f.write("\n")
print(f"wrote {len(table)} glyph schools to {os.path.relpath(OUT, REPO)}")
