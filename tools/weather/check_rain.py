#!/usr/bin/env python3
"""Our code asks Exile Core's Sky for the weather, never vanilla's world-wide flags (docs/weather.md).

Storms are local in the pack (Weather, Storms & Tornadoes), so Level.isRaining() and isThundering() are always false
on the server and setWeatherParameters() changes nothing anyone sees. Per-block Level.isRainingAt(pos) is fine: Core
answers it from Sky. Exits 1 and lists each line that breaks the rule.

    python3 tools/weather/check_rain.py
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BAD = re.compile(r'\.(isRaining|isThundering|setWeatherParameters)\(')
# The weather system itself, the mixins that answer vanilla, the client (which the engine keeps in step), and tests.
ALLOWED = ('/exile_core/world/weather/', '/mixin/', '/client/', 'GameTest.java')


def broken():
    for src in sorted(ROOT.glob('mods/exile-*/src/main/java')):
        for path in sorted(src.rglob('*.java')):
            name = path.relative_to(ROOT).as_posix()
            if any(a in name for a in ALLOWED):
                continue
            for n, line in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
                code = line.split('//')[0].strip()
                if BAD.search(code) and not code.startswith(('*', '/*')):
                    yield f'{name}:{n}: {code}'


if __name__ == '__main__':
    found = list(broken())
    print('\n'.join(found) or 'Weather checks: every one asks Sky.')
    sys.exit(bool(found))
