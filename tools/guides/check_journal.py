#!/usr/bin/env python3
"""Check the Ledger directory against Wake Hall, including per-book Patchouli components.
Run with an optional mods folder to verify providers and native screens against the pack.
"""
import io
import json
import re
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = ROOT / "mods/exile-core/src/main"
LEDGER = CORE / "java/com/cybersicilian/exile_core/ledger"
SHELF = CORE / "resources/data/exile_core/exile/library"


def check():
    client = LEDGER / 'client'
    index = (client / 'GuideIndex.java').read_text()
    readers = (client / 'GuideReaders.java').read_text()
    menus = (LEDGER / 'GuideMenus.java').read_text()
    lang = json.loads((CORE / 'resources/assets/exile_core/lang/en_us.json').read_text())
    ids = set(re.findall(r'item\("([^"]+)"', index))
    ids.update(re.findall(r'\("([a-z_]+:[a-z_]+)", "', menus))
    volumes = index.split('for (String volume : List.of(')[1].split('))')[0]
    ids.update('tconstruct:' + s for s in re.findall(r'"([a-z_]+)"', volumes))
    registry = {'ae2:guide', 'botania:lexica_botania', 'neovitae:guide_book'}
    required = set()
    count = 0
    for file in SHELF.glob('*.json'):
        for book in json.loads(file.read_text())['books']:
            count += 1
            key = book['id']
            if key == 'minecraft:written_book':
                pages = book['components']['minecraft:written_book_content']['pages']
                for num, page in enumerate(pages, 1):
                    title, text = re.findall(r'"translate":"([^"]+)"', page)
                    assert title == text + '.title' and text.endswith('.' + str(num))
                    assert lang[text] and lang[title] and 'written("' + text.split('.')[2] + '"' in index
            elif key == 'patchouli:guide_book':
                required.add(book['components']['patchouli:book'])
            else:
                assert key in ids | registry, f'{key} needs a journal reader'
    assert len(required) >= 10 and count >= 31
    assert {"monsterexpansion:guidebook", "voltaic:guidebook"} <= ids
    assert {"create:ponder", "punchy_moves:tutorial", "apotheosis:world_tiers"} <= set(
        re.findall(r'"([a-z_]+:[a-z_]+)"', index))
    assert all(x in readers for x in ['BookRegistry', 'getBooks', 'guideme.Guides', 'openBookGUI', 'openGuide'])
    assert all('exile_core.ledger.guides.' + name in lang for name in re.findall(r'special\("[^:]+:([^"]+)"', index))
    print(f'{count} Wake Hall guides covered, including {len(required)} distinct Patchouli stacks')
    if len(sys.argv) < 2:
        return
    # Read zip directories and the nested Ponder jar. Never initialize a mod or start Minecraft.
    required.update(['hexalia:verdant_grimoire', 'botania:lexica_botania'])
    types = set(re.findall(r'"([\w$.]+\.[A-Z][\w$]*)"', index + readers + menus))
    found = set()
    for jar in Path(sys.argv[1]).glob('*.jar'):
        with zipfile.ZipFile(jar) as z:
            for path in z.namelist():
                if path.endswith('.class'):
                    types.discard(path[:-6].replace('/', '.'))
                elif path.startswith('META-INF/jarjar/ponder-') and path.endswith('.jar'):
                    with zipfile.ZipFile(io.BytesIO(z.read(path))) as inner:
                        types.difference_update(p[:-6].replace('/', '.') for p in inner.namelist() if p.endswith('.class'))
                elif path.endswith('/book.json'):
                    match = re.fullmatch(r'data/([^/]+)/(?:patchouli_books|modonomicon/books)/([^/]+)/book.json', path)
                    if match:
                        found.add(':'.join(match.groups()))
    assert not types, f'Missing native classes: {sorted(types)}'
    missing = (required | {'neovitae:guide'}) - found
    assert not missing, f'Missing books: {sorted(missing)}'
    print(f'Found {len(found)} registry book definitions and expected native classes including Ponder')


if __name__ == '__main__':
    check()
