#!/usr/bin/env python3
"""Check offhand Field Notes against gameplay evidence, without booting Minecraft."""
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CORE = Path("mods/exile-core/src/main")
LANG = CORE / "resources/assets/exile_core/lang/en_us.json"
TAG = CORE / "resources/data/exile_core/tags/item/offhand_tools.json"
PREFIX = "exile_core.ledger.offhand."

# Reviewed non-tools, scoped to the declaring file and class. Never exempt a whole module.
REVIEWED = {
    "currency, consumables and charges": """
        CoinItem BrewItem RemedyItem TreatmentItem TreatmentItem.Dressing NightSoilItem
        Firebomb.Bottle ChargeItem PoolCrystal ResonanceCell""",
    "books, documents and cosmetics": """
        PlanItem ArtificersBestiaryItem ChronicleItem LoreBooks.BookItem ClothesItem
        HeirloomItem Curios.KazooItem""",
    "building supplies and containers": """
        OutpostDeedItem PaverItem NettedCritterItem HolderItem FacadeItem.Part FacadeItem.Operator
        WireItem BiomeDiscs.WaxDisc Cyberspace.StoreItem FallenStars.StarItem""",
    "boss offerings and quest tokens": """
        GlazedCrownItem SealHarnessItem SealOfTheSeneschalItem WorkOrderItem GorgingCaskItem
        KindledCrucibleItem FusePlateItem CharonsObolItem CrucibleHarnessItem""",
    "weapons with delegated firing or draw": "LentItem LentBowItem RepeaterItem",
}
# Item classes whose use is covered outside their class body.
EXTERNAL = {
    "StarwatchChartItem": tuple(f"exile_frontier:starwatch_chart_{kind}" for kind in ("fall", "chord", "voice")),
    "GeneSwabItem": "exile_core:gene_swab",
    "MortarItem": "mortar", "CarvingChiselItem": "chisel", "BowDrillItem": "#exile_core:igniters",
    "SpellWand": "VesselHolder", "VesselItem": "VesselHolder",
}
# Direct offhand checks in event handlers, independent of the UI registrations.
CONTEXT = {
    "FishingRodItem": "rod", "CrucibleItem": "transfer", "torch": "aether:ambrosium_torch",
    "LockItems.isPick": "pick", "NightLines.isRod": "rod", "Tongs.holds": "tongs",
    "PaintItem.kind": "exile_core:paint", "chisel": "chisel", "hammer": "hammer",
    "isDesignator": "designator", "isPanOrPot": "pan", "lid": "lid", "open": "camera",
    "spear": "staff", "weight": "weight", "Items.SPYGLASS": "loupe",
    "BrushItem": "brush", "ShieldItem": "shield", "GeigerCounterItem": "geiger",
    "HookItem": "HookItem", "Items.COMPASS": "trace", "Items.FLINT": "flint",
    "Items.SHEARS": "shears", "HuntingPerks.KNIVES": "knife", "Wiring.WRENCHES": "wrench",
    "Tags.Items.TOOLS_WRENCH": "wrench", "Explosives.SLOW_MATCH": "match",
    "Items.FILLED_MAP": "minecraft:filled_map", "Paints.PAINT": "exile_core:paint",
}
# Ingredients, cargo, entity equipment and other non-tool operands.
SUPPLIES = set("""
    Seed relic exile_compat$ours BrokenGear.isBroken ForagePerks.isTanBark HandCosts.stock accepts.test body.focusSchools
    focusSchools book cloth drinkable holdsBellbronze ink isResonium isTanBark light lit
    GAME ItemTags.DYEABLE ItemTags.LOGS ItemTags.PLANKS Items.BONE_MEAL Items.BOWL Items.BREAD
    Items.BUCKET Items.ENCHANTED_BOOK Items.GLASS_BOTTLE Items.GUNPOWDER Items.HONEYCOMB
    Items.ITEM_FRAME Items.LINGERING_POTION Items.POTION Items.SAND Items.SPLASH_POTION
    Items.STRING Items.SUGAR_CANE Items.WATER_BUCKET NUGGETS SaltRecipe.RAW_FISH net.minecraft.tags.TagKey.create
    BannerItem BlockItem ChargeItem DyeItem ExileFood.SPICE_MIX ItemTags.BANNERS Items.IRON_INGOT
    Items.PAPER Items.REDSTONE_TORCH Items.STICK Items.WRITTEN_BOOK PEBBLES PiglinAi.BARTERING_ITEM
    PotteryRegistry.CLAY SEALS Tags.Items.GEMS_LAPIS fish Items.BOOK
""".split())

COMMENTS = re.compile(r'("(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\')|//[^\n]*|/\*.*?\*/', re.S)
DECL = re.compile(r'\bclass\s+(\w+)\s+extends\s+(?:[\w.]+\.)?(\w*Item)\b([^{}]*)\{')
USE = re.compile(r'\bInteractionResult(?:Holder\s*<\s*ItemStack\s*>)?\s+'
                 r'(use|useOn|onItemUseFirst|interactLivingEntity)\s*\([^{};]*\)\s*\{')
PREDICATE = re.compile(r'\b([\w.$]+)\(\s*\w+\.getOffhandItem\(\)\s*\)')
HAND = re.compile(r'(?:\bc\.o|getOffhandItem\(\)|getItemInHand\(\s*(?:(?:net\.minecraft\.world\.)?InteractionHand\.)?OFF_HAND\s*\))'
                  r'\s*\.\s*(?:is\(\s*|getItem\(\)\s+instanceof\s+)([\w.]+)')
RULE = re.compile(r'OffhandUse\.register\(\s*"([^"]+)"')
KEY = re.compile(r'"(exile_core\.ledger\.offhand\.\w+)"')
MARKER = re.compile(r'\b(?:implements|extends)\s+[^{};]*\bOffhandUse\.Tool\b')
MAIN_ONLY = re.compile(r'^\s*(?:(?:var|ItemStack)\s+\w+\s*=\s*\w+\.getItemInHand\(\w+\);\s*)?'
                       r'if\s*\(\s*(?:\w+\.getHand\(\)|\w+)\s*'
                       r'(?:!=\s*(?:(?:net\.minecraft\.world\.)?InteractionHand\.)?MAIN_HAND|==\s*(?:(?:net\.minecraft\.world\.)?InteractionHand\.)?OFF_HAND)'
                       r'\s*\)\s*\{?\s*return\b')


REGISTRATION = re.compile(
    r'\bregister(?:Item)?\s*\(\s*"([a-z0-9_/]+)"\s*,\s*'
    r'(?:(?:[\w.]+\.)?(\w+)\s*::\s*new|(?:\([^)]*\)|\w+)\s*->\s*new\s+(?:[\w.]+\.)?(\w+)\s*\()'
)
# These are gameplay capabilities, including passive actions without an item use method.
# Dropping the registration must fail even when the English string is left behind.
ACTIONS = """
    camera lid pan weight transfer brush cauldron chisel cutters designator feather flint hammer harvest knife loupe mortar
    path pick powder rod shield shears sift sleeve staff strip till tongs trace wrench
""".split()


def body(source, start):
    """Read one class or method, ignoring braces in literals."""
    depth = 1
    for token in re.finditer(r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|[{}]', source[start:]):
        if token[0] == '{':
            depth += 1
        elif token[0] == '}':
            depth -= 1
            if not depth:
                return source[start:start + token.start()]
    return source[start:]


def evidence(source):
    for cls in DECL.finditer(source):
        section = body(source, cls.end())
        uses = [m for m in USE.finditer(section) if not MAIN_ONLY.match(body(section, m.end()))]
        if uses:
            yield cls[1], cls[3]


def audit(root=ROOT, actions=ACTIONS):
    language = json.loads((root / LANG).read_text())
    values = json.loads((root / TAG).read_text())["values"]
    tags = {v if isinstance(v, str) else v["id"] for v in values}
    issues, keys, declared, marked = [], {PREFIX + 'generic'}, set(), set()
    candidates, operands, bindings = [], [], {}
    wiring = {}
    for path in sorted((root / "mods").glob("exile-*/src/main/java/**/*.java")):
        if path.stem.endswith(('Test', 'Tests', 'Checks')):
            continue
        source = path.read_text()
        if not any(s in source for s in ('InteractionResult', 'OffhandUse', 'getOffhandItem', 'OFF_HAND', 'register(', 'registerItem(', 'ItemThing.source(', 'c.o.')):
            continue
        src = COMMENTS.sub(lambda m: m[1] or ' ', source)
        name = path.relative_to(root)
        module = name.parts[1].replace('-', '_')
        for item, constructor, factory in REGISTRATION.findall(src):
            bindings.setdefault((module, constructor or factory), set()).add(f'{module}:{item}')
        if path.stem in ('ItemThing', 'ItemResearch', 'OffhandUse'):
            wiring[path.stem] = src
        rules = RULE.findall(src)
        keys.update(rules)
        declared.update(rules)
        if MARKER.search(src):
            marked.add(path.stem)
            keys.update(KEY.findall(src))
            declared.update(KEY.findall(src))
        if src.count('OffhandUse.register(') != len(rules):
            issues.append(f'{name}: use a literal translation key for each offhand rule')
        if 'client' in name.parts:
            continue
        for match in PREDICATE.finditer(src):
            operands.append((name, match[1]))
        for match in HAND.finditer(src):
            value = match[1].removesuffix('.get')
            value = value.removeprefix("net.minecraft.world.item.")
            if value.startswith('com.'):
                value = '.'.join(value.split('.')[-2:])
            operands.append((name, value))
        for cls, header in evidence(src):
            if MARKER.search(header):
                continue
            ref = cls if cls == path.stem else f'{path.stem}.{cls}'
            if any(ref in group.split() for group in REVIEWED.values()):
                continue
            candidates.append((name, ref, cls, module))

    for action in actions:
        if PREFIX + action not in declared:
            issues.append(f'Missing offhand rule for {action}. Check its gameplay registration.')
    for owner, fragments in {
        "ItemThing": ("OffhandUse.notes(", "Component.translatable(note)"),
        "ItemResearch": ("ItemThing.source(", '"Field Notes"'),
        "OffhandUse": ('"offhand_tools"', "stack.is(TOOLS)", "rule.matches.test(stack)"),
    }.items():
        if (actions == ACTIONS or owner in wiring) and not all(f in wiring.get(owner, '') for f in fragments):
            issues.append(f'{owner}: check the offhand Field Notes display path')
    for key in sorted(keys):
        if not re.search(r'\boff[ -]?hand\b', language.get(key, ''), re.I):
            issues.append(f'{LANG}: {key} must mention offhand use')

    def require(path, ref, expected):
        if expected and (expected in tags or expected in marked or PREFIX + expected in declared):
            return
        issues.append(f'{path}: {ref} needs offhand Field Notes ({expected or "review operand"}). '
                      'Use OffhandUse.Tool, a registered rule or the offhand_tools tag.')

    for path, value in sorted(set(operands)):
        if value not in SUPPLIES:
            require(path, value, CONTEXT.get(value))
    for path, ref, cls, module in candidates:
        expected = EXTERNAL.get(ref)
        if isinstance(expected, str):
            require(path, ref, expected)
        elif expected:
            for entry in sorted(set(expected) | bindings.get((module, cls), set())):
                require(path, ref, entry)
        else:
            for item in sorted(bindings.get((module, cls), {""})):
                require(path, ref, item or None)
    return issues


if __name__ == '__main__':
    problems = audit()
    for problem in problems:
        print(problem)
    if not problems:
        print("Offhand Field Notes audit passed.")
    raise SystemExit(bool(problems))
