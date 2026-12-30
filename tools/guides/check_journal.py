#!/usr/bin/env python3
"""Check the Ledger directory against Wake Hall, including per-book Patchouli components.
Run with an optional mods folder to verify provider classes and books against the pack.
"""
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
    source = (client / 'GuideSource.java').read_text()
    files = (client / 'GuideFiles.java').read_text()
    words = (client / 'GuideWords.java').read_text()
    for path in client.glob('Guide*.java'):
        assert not re.search(r'\b(setScreen|openBookGUI|openGuide|openMenu|openGui|OPEN_GUIDE)\b', path.read_text()), path
    assert 'OPEN_GUIDE' not in (LEDGER / 'Ledger.java').read_text()
    lang = json.loads((CORE / 'resources/assets/exile_core/lang/en_us.json').read_text())
    # A gap hides all later chapters from the reader, including guides without a Wake Hall item.
    written = set(re.findall(r'written\("([a-z_]+)"', index))
    assert 'spellbuilding' in written
    chapters = 0
    for name in written:
        prefix = 'exile_core.guide.' + name + '.'
        pages = {key.removesuffix('.title') for key in lang if key.startswith(prefix)
                 and key.removesuffix('.title')[len(prefix):].isdigit()}
        assert pages and pages == {prefix + str(i) for i in range(1, len(pages) + 1)}, name
        for page in pages:
            assert lang[page + '.title'].strip() and lang[page].strip(), page
            for target in re.findall(r'\$\(l:([^)]+)\)', lang[page]):
                assert target in pages, (page, target)
        chapters += len(pages)
    print(f'{chapters} chapters in {len(written)} written guides have titles, text and valid links')
    # The four sets of process, frame, room and skill lessons use their storyboard ids, not item ids.
    assets = CORE / 'resources/assets/exile_core/ponder'
    keys = set()
    for name in ['scenes', 'forms', 'rooms', 'skills']:
        for key, board in json.loads((assets / (name + '.json')).read_text())['scenes'].items():
            assert key not in keys and board['components'], key
            keys.add(key)
            assert (assets / (key + '.nbt')).is_file(), key
            assert lang['exile_core.ponder.' + key + '.header'], key
    print(f'{len(keys)} local storyboards have distinct ids, schematics and guide titles')
    bindings = json.loads((assets.parent / 'guide_lessons/chapters.json').read_text())
    for book, chapters in bindings.items():
        for chapter, targets in chapters.items():
            assert targets and set(targets) <= keys and len(targets) == len(set(targets)), (book, chapter)
            if book.startswith('exile_core:'):
                assert chapter.startswith(book.replace(':', '.guide.') + '.') and lang[chapter + '.title'], chapter
            if book == 'tide:fishing_journal':
                assert f'b.begin("{chapter}",' in readers, chapter
    assert bindings['exile_core:survivalist']['exile_core.guide.survivalist.15'] == ['mould', 'crucible']
    adapter = (LEDGER.parent / 'compat/ponder/JournalPonder.java').read_text()
    player = (client / 'LedgerFilm.java').read_text()
    marks = (client / 'WatchMark.java').read_text() + (client / 'RecipesPage.java').read_text()
    for action in ['setScreen(', 'transitionTo(', 'openItemScene(', 'openScene(']:
        assert action not in adapter + player + marks, action
    assert 'scene.renderOverlay(' in adapter and 'renderScene(' in adapter
    assert 'Request.station(' in marks and 'Request.process(' in marks
    references = (client / 'GuideReferences.java').read_text()
    screen = (client / 'LedgerScreen.java').read_text()
    assert 'Request.chapter(section.id())' in references and 'film.draw(c, partialTick)' in screen
    assert 'hit.click instanceof WatchMark' in screen
    pages = references.split('List<Spread> PAGES = List.of(')[1].split(');')[0]
    targets = re.findall(r'[A-Z_]+', pages)
    assert len(set(targets)) == len(targets) >= 12
    for target in targets:
        assert lang['exile_core.ledger.guides.term.' + target.lower()], target
        assert lang['exile_core.ledger.tab.' + target.lower()], target
    assert 'Glossary.forEachTerm' in references and 'ledger.shown' in references
    assert 'LedgerRecipes.making(stack)' in references and 'ledger.toBestiary(creature)' in references
    assert 'guideBookmark && keyCode == GLFW.GLFW_KEY_ESCAPE' in screen
    print(f'{len(targets)} journal destinations have names and glossary definitions')
    ids = set(re.findall(r'item\("([^"]+)"', index))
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
    assert all(x in readers for x in ['BookRegistry', 'getBooks', 'guideme.Guides', 'getContents', 'getUnlockedPagesFor', 'isUnlockedFor', 'getContentRootFolder'])
    assert all('exile_core.ledger.guides.' + name in lang for name in re.findall(r'special\("[^:]+:([^"]+)"', index))
    for key in ids:
        assert '"' + key.split(':')[0] + '"' in files + words or key in {'tide:fishing_journal', 'voltaic:guidebook'}, key
    print(f'{count} Wake Hall guides covered, including {len(required)} distinct Patchouli stacks')
    if len(sys.argv) < 2:
        return
    # Read zip directories. Never initialize a mod or start Minecraft.
    required.update(['hexalia:verdant_grimoire', 'botania:lexica_botania'])
    types = set(re.findall(r'"([\w$.]+\.[A-Z][\w$]*)"', index + readers + source))
    found = set()
    for jar in Path(sys.argv[1]).glob('*.jar'):
        with zipfile.ZipFile(jar) as z:
            for path in z.namelist():
                if path.endswith('.class'):
                    types.discard(path[:-6].replace('/', '.'))
                elif path.endswith('/book.json'):
                    match = re.fullmatch(r'data/([^/]+)/(?:patchouli_books|modonomicon/books)/([^/]+)/book.json', path)
                    if match:
                        found.add(':'.join(match.groups()))
    assert not types, f'Missing native classes: {sorted(types)}'
    missing = (required | {'neovitae:guide'}) - found
    assert not missing, f'Missing books: {sorted(missing)}'
    print(f'Found {len(found)} registry book definitions and expected reader classes')


if __name__ == '__main__':
    check()
