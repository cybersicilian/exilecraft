"""Resolve object mentions once the final edition's IDs, redirects and art are known.

An explicit destination always wins. The text index also contains unavailable and
ambiguous names, so a longer object can't accidentally link to a shorter one.
"""
from __future__ import annotations

from collections import defaultdict
from dataclasses import dataclass
from html import escape, unescape
import re

from field_items import bind_steps, share_icons
from recipe_parts import RESOURCE, TEXT, map_text
from reference_context import (FIELD_DRINKS, GUIDED, GUIDES, GUIDE_GROUPS, KIT_NAMES, QUALIFIED, QUALIFIED_ITEMS,
                               SEAL_MATERIALS, TEA_GUIDES, starting_supplies)
from power_terms import display


OBJECTS = frozenset(("item", "block", "food", "ingredient", "material", "potion", "vehicle"))
# Single words used as labels, actions, qualities or perk names in the same wiki.
DESCRIPTORS = set("""active ancient basic black blue bright brown burning charred chopped clean closed cold
    common cool coppery cracked creative cut dark deep dry empty enchanted extra fast fired first fresh full
    giant gilt glazed glowing golden great green grey hard heavy high hot large last light linked little long
    loose low medium natural new normal old orange open other polished present pure purple quick raw red
    regular reinforced rich rough round sealed sharp short simple small smooth soft solid spent square
    standard steep strong stripped tall tiny true warm weak wet white wide wild wooden yellow""".split())
GENERIC = set("""atlas back bar beam block board bottle branch brick camp cap card cell cloud column container
    core counter crate crop cross cut dust eye field file gem ingot jar layer mark mould note pack panel piece
    pile pipe post record seal shell sign slab slice socket source spring stairs throne tile tip trap well
    advancement air armor arrow attack bag base basic bed blue body bone book boots bowl box break
    button cast charge chest class coating cold cooking craft crafting damage death defense door draw drop dye
    effect empty end energy equipment experience eye farm fire flow focus food form fuel gate gear glass green
    growth hand head heat helmet hit home hook iron item jump key kit lead light lock luck magic mana map master
    metal mine mod name open ore output pack page paper part path pattern place plate point power range raw red
    recipe repair research result ring room root salt sand saw scale seed set shield skill skin slot speed staff
    stand star station step stone strength string table tag target tier time tool top trade tree use village
    wall water wave white wood work world""".split())
# These short labels name several objects or actions in the pack. Even a
# number in front ("one cell", "3 plates") does not identify the mod.
CONTEXT_ONLY = frozenset("hammer forge ingot plate shell cloud bin cell essence cask lure throne".split())
# Capitalized verbs often introduce an exact object. Other capitalized words
# can be part of a longer name, such as "Polished Gold Block".
LEAD = set("""a an the and or your in at by on for from into to through under beside above below over of with
    without before after near return get produce gain unlock select interact activate output run read a each one two three four five six eight first then next finally any all more new another every
    add apply attach bring brew break build buy carry charge collect combine connect consume cook craft create
    cut deliver drink drop earn eat equip exchange feed fill find form gather get give grow harvest have hold
    insert install keep kill light make mine mix obtain offer open pick place plant pour power prepare press
    produce put reach remove replace research reward rewards run set show smelt spend start take trade turn
    unlock use using visit wear yield needs need requires feed fed bind dig grind separate winnow leach
    inspect rub bake ripen heat try shape choose hang lay recover infuse weave fit shear nine salvage pass
    ferment melt roast wash work polish mill eats strike sow distil seat reclaim load wire throw toss
    brush roll insulate its dry blast burn coat crouch-use dyeing flees less link no pan salt thin wind storm-struck""".split())
CONTEXT = re.compile(r"\b(?:a|an|the|your|one|two|some|each|wear|equip|pick up|craft|hold|make|place|"
                     r"take|bring|use|using|add|with|from|into|collect|brew|harvest|eat|drink|mine|gather|"
                     r"requires?|need|needs|costs?|of|for|gives?|yields?|buy|sell|trade|find|drop|drops) $", re.I)
# Inventory nouns that also have an everyday meaning. Demand an action or
# count and reject compound names before treating one as a reference.
SUPPLIES = {"saw", "glass", "paper", "string", "bucket", "bone", "book", "flint", "cordage", "gravel"}
HANDLING = re.compile(r"\b(?:carry|add|drop|place|put|use|using|make|hold|bring|fit|need|needs|spend|"
                      r"equip|attach|costs?|yields?|collect|gives?|turn|take|mix|cut|feed|insert|supply|"
                      r"craft|harvest|from|and|with|or|into|of|for|some|one|two|three|four) (?:a |an |the )?$", re.I)
QUALIFIER = re.compile(r" (?:blocks?|ingots?|ores?|slabs?|logs?|piles?|plates?|tools?|swords?|doors?|"
                       r"nuggets?|rods?|rocks?|shards?|dust|planks?|chests?|gears?|helmets?|wire|"
                       r"essence|panes?|bottles?|tubes?|cables?|sheets?|press|mill|pulp|frames?|"
                       r"bags?|covers?|handles?|arms?|heads?|powder|machine|beads?)\b", re.I)
# "Brush suspicious sand" and "bait a trap" use the name of a tool
# or ingredient as an action. Leave the action alone and inspect its object.
ACTIONS = {
    "brush": re.compile(r" (?:other|one|same|ineligible|just|the|it|a|an|suspicious|off|for|your)\b| of grass", re.I),
    "bait": re.compile(r" (?:a|an|the|your|it|each|with|jar|checks?)\b", re.I),
}
COUNT = re.compile(r"(?:\d+\s*[×x]?\s*|[×+]\s*)$")
WORD = re.compile(r"(?<![\w#:/-])[\w]+(?:['-]\w+)*")
PREFIX = re.compile(r"\b([A-Z][\w'-]*) $")
NEXT = re.compile(r" ([A-Z][\w'-]*)")
HREF = re.compile(r"""\bhref=(["'])([\w.-]+)\.html(?:[?#][^"']*)?\1""")
CLASS = re.compile(r"""\bclass=(["'])(.*?)\1""")
SPECIAL = re.compile(r'^<(?:th(?!\b[^>]*\bscope=[\x22\x27]row[\x22\x27])|kbd|samp|summary)\b|^<div class="(?:id|perk-heading)"|^<span class="registry-name"|^<span\b[^>]*\bclass=["\'](?:slot|glyph|il|recipe-qty|tag-name|category-name)\b', re.I)
# Regex tokenization is confined to generator-owned markup. TEXT consumes
# complete anchors, code, headings, navigation and controls in one token.
EMPH = re.compile(r"<(b|strong|em|i)>([^<>]+)</\1>")
RUNS = re.compile(
    r'<!--.*?-->|<div class="perk-heading">.*?</strong>'
    r"|<(a|button|code|pre|script|style|svg|select|label|textarea|h[1-6]|nav|summary|th|dt)\b[^>]*>.*?</\1>"
    r"|(?:[^<]+|<(b|strong|em|i)>[^<>]+</\2>)+|<[^>]*>", re.S)
TRIAL = re.compile(r'<label>(.*?</strong>)<span>([^<]+)</span>(<textarea name="([a-z]+)"[^>]*></textarea>)</label>', re.S)
END = re.compile(r"^</?([a-z0-9]+)\b", re.I)
PLURAL = re.compile(r"\b(bottle|bucket|flask|ingot|nugget|plate|gear|slab|plank|rod|block|"
                    r"potion|brick|log|crystal|seed|sword|pearl|shard|gem|stick|torch|arrow|dust|eye|book|bag|apple|"
                    r"bandage|splint|lockpick|cogwheel|withy|fibre|knife|bead|chute|deployer|candle|screw|feather)$")


def plural(noun: str) -> str:
    if noun.endswith("knife"):
        return noun[:-2] + "ves"
    if re.search(r"[^aeiou]y$", noun):
        return noun[:-1] + "ies"
    return noun + ("es" if noun.endswith(("ch", "sh", "x", "ss")) else "s")


def normalize(text: str) -> str:
    return text.replace("’", "'").replace("\xa0", " ").lower()


@dataclass(frozen=True)
class Target:
    slug: str
    icon: str
    kind: str
    name: str
    url: str = ''


class ItemLinks:
    """A per-edition index shared by articles, searchable rows and previews."""
    def __init__(self, site):
        self.pages: dict[str, Target] = {}
        self.ids: dict[str, Target] = {}
        self.scopes: dict[str, dict[str, Target]] = {}
        self.kits: dict[str, dict[str, Target]] = {}
        self.ingredients = getattr(site, "ingredients", None)
        self.words = defaultdict(list)
        self.providers = {}
        self.names: dict[str, Target | None] = {}
        if site.w.get("meta", {}).get("reference"):
            return
        choices = defaultdict(dict)
        blockers = set()
        # Family headings such as "Loose" and "Crop" summarize several
        # registry entries. Their full variants are the useful text targets.
        self.groups = set()
        for page in (*site.pages, *getattr(site, "inventory", ())):
            title, slug = page["t"], page["s"]
            self.providers[slug] = page.get("m") or (page.get("id") or "").partition(":")[0]
            key = normalize(title)
            if page["k"] not in OBJECTS and not page.get("inventory"):
                blockers.add(key)
                if page["k"] in {"mob", "boss", "npc"} and page.get("sp"):
                    # Honour explicit entity links, without claiming their
                    # names as items when they also occur in plain language.
                    self.pages[slug] = Target(slug, site.icon(page["sp"]) or "", site.kind(page), title)
                continue
            target = Target(slug, site.icon(page.get("sp")) or "", site.kind(page), title)
            self.pages[slug] = target
            if page.get("id"):
                self.ids[("~" if page["k"] == "fluid" else "") + page["id"]] = target
            if page.get("var") and " " not in title and not page.get("id") and page["k"] in {"item", "block"}:
                self.groups.add(slug)
            choices[key][slug] = target
            for name, texture in page.get("brews", {}).items():
                icon = site.icon({"i": texture}) or target.icon
                choices[normalize(name)][slug] = Target(slug, icon, target.kind, name)

        for rid, item in site.w.get("items", {}).items():
            title = item.get("t")
            if not title:
                continue
            key = normalize(title)
            if item.get("record"):
                choices.setdefault(key, {})
                continue
            slug = item.get("s") or site.w.get("ids", {}).get(rid)
            if target := self.pages.get(slug):
                # Two variants can share a translated name and an article.
                # Keep exact IDs distinct and don't guess among matching rows.
                row = getattr(site, "row_links", {}).get(rid, "")
                url = row if row.startswith(slug + ".html#variant-") else ""
                if url or slug not in choices[key]:
                    icon = site.icon(item.get("sp")) or target.icon
                    choices[key][url or slug] = Target(slug, icon, target.kind, title, url)
                self.ids.setdefault(rid, choices[key][url or slug])
            elif url := getattr(site, "member_links", {}).get(rid):
                icon = site.icon(item.get("sp")) or ""
                kind = "Pictured · " + item["pictured"] if item.get("pictured") else "Item"
                active = item.get("member", rid)
                url = site.member_links.get(active, url)
                self.ids[rid] = choices[key][active] = Target(active, icon, kind, title, url)
            elif url := getattr(site, "recipe_records", {}).get(rid) or getattr(site, "row_links", {}).get(rid):
                # A hidden object ID can be explicit evidence, but its name
                # alone must not override a playable item of the same name.
                self.ids[rid] = Target(rid, site.icon(item.get("sp")) or "", "Item", title, url)
                choices.setdefault(key, {})
            elif " " in key:
                # An unlisted variant still protects its complete name.
                choices.setdefault(key, {})

        for phrase, rid in QUALIFIED_ITEMS.items():
            if target := self.ids.get(rid):
                choices[phrase][target.url or target.slug] = target
        for term, targets in list(choices.items()):
            if "redstone" in term and " " in term:
                choices[normalize(display(term))].update(targets)
        for term, targets in choices.items():
            if len(term) < 3 or not WORD.match(term):
                continue
            matched = None
            if targets and term not in blockers:
                if len(targets) == 1:
                    matched = next(iter(targets.values()))
                elif " " in term and len({t.slug for t in targets.values()}) == 1:
                    # The exact IDs still lead to their own rows. A shared
                    # name such as Tin Stone can safely open the article
                    # itself, provided it is also the title of that article.
                    common = self.pages.get(next(iter(targets.values())).slug)
                    if common and normalize(common.name) == term:
                        matched = common
            self.names[term] = matched
        for term in blockers:
            if " " in term and not term.startswith(("the ", "a ", "an ")):
                self.names.setdefault(term, None)
        for name, target in list(self.names.items()):
            if target and PLURAL.search(name):
                self.names.setdefault(plural(name), target)
        for scope, hints in GUIDES.items():
            self.scopes[scope] = {label: self.ids[rid] for label, rid in hints.items() if rid in self.ids}
            for label in self.scopes[scope]:
                self.names.setdefault(label, None)
        classes = {p["t"]: p["s"] for p in site.pages if p["k"] == "background"}
        if classes or any(g["s"] == "guide-character" for g in site.w.get("guides", ())):
            for role, caption, items in starting_supplies():
                self.register_kit(classes.get(role), caption, items)
        for scope, groups in GUIDE_GROUPS.items():
            for label, slug in groups.items():
                if slug in self.groups and (group := self.pages.get(slug)):
                    title = "Loose Rocks" if slug == "loose" else group.name
                    self.names.setdefault(label, None)
                    self.scopes.setdefault(scope, {})[label] = Target(slug, group.icon, group.kind, title)
        for name in SEAL_MATERIALS.keys() | FIELD_DRINKS.keys():
            self.names.setdefault(name, None)
        # Crafting inputs identify "smooth stone slab" even when a mod
        # supplies a cosmetic namesake. Never infer an ID from a tag.
        for page in (*site.pages, *getattr(site, "inventory", ())):
            if page.get("rc"):
                self.bind(page["s"], self.recipe_ids(site, page["rc"]))
        for term in self.names:
            if first := WORD.match(term):
                self.words[first[0]].append(term)
        for terms in self.words.values():
            terms.sort(key=len, reverse=True)

    @staticmethod
    def recipe_ids(site, indices):
        for index in indices:
            if index >= len(site.recipes):
                continue
            row = site.recipes[index]
            if rid := site.stations.machine_id(site.stations.key(row)):
                yield rid
            for slot in row["in"]:
                if not slot.get("tag") and not slot.get("tags") and len(slot.get("o", ())) == 1:
                    yield slot["o"][0]

    def register_kit(self, role: str | None, caption: str, items: list[str]) -> None:
        """Bind a stack only to its own description. Wheat and wheat seeds
        can both be called wheat in different rows of the same table.
        """
        words = normalize(caption)
        bound = self.kits.setdefault(words, {})
        for rid in items:
            if not (target := self.ids.get(rid)):
                continue
            name = normalize(target.name)
            for label in (name, plural(name), *KIT_NAMES.get(rid, ())):
                if re.search(r"(?<![\w-])" + re.escape(label) + r"(?![\w-])", words):
                    self.names.setdefault(label, None)
                    bound[label] = target
        if role:
            self.scopes.setdefault(role, {}).update(bound)

    def bind(self, here, ids):
        """Disambiguate a full name only if the record names just one matching ID."""
        options = defaultdict(dict)
        for rid in ids:
            if target := self.ids.get(rid):
                name = normalize(target.name)
                if " " in name and name in self.names and (self.names[name] is None or "#member-" in target.url):
                    options[name][target.url or target.slug] = target
        for name, matches in options.items():
            if len(matches) == 1:
                self.scopes.setdefault(here, {}).setdefault(name, next(iter(matches.values())))

    @staticmethod
    def inline(target: Target, text: str, start: str = "") -> str:
        if not start:
            start = f'<a href="{escape(target.url or target.slug + ".html")}">'
        if cls := CLASS.search(start):
            start = start[:cls.end(2)] + " item-ref" + start[cls.end(2):]
        else:
            start = start[:-1] + ' class="item-ref">'
        # Keep the original grammar and casing in the article. Use the
        # canonical item name in the hint, including a form or tier if known.
        name = "" if unescape(text) == target.name else f' data-name="{escape(target.name)}"'
        kind = "" if target.kind == "Item" else f' data-kind="{escape(target.kind)}"'
        start = start[:-1] + kind + name + ">"
        image = f'<img src="icons/{escape(target.icon)}" alt="" loading="lazy">' if target.icon else ""
        return start + image + text + "</a>"

    def guide_step(self, step: str, label: str, original: str) -> str:
        """An item opens its article. The trophy keeps the explicit advancement in reach."""
        key = normalize(unescape(label))
        item = self.ids.get(GUIDED.get(key, ""))
        if key == "drying rack":
            item = self.names.get(key)
        if not item or not item.icon:
            return original
        caption = escape("View Advancement for " + item.name)
        trophy = (f'<a href="{escape(step)}.html" class="adv-ref" aria-label="{caption}" '
                  f'data-name="{escape(item.name)}" data-kind="View Advancement">'
                  '<svg viewBox="0 0 16 16" aria-hidden="true"><path fill="none" stroke="currentColor" '
                  'stroke-width="1.4" d="M4.5 2h7v4a3.5 3.5 0 0 1-7 0zM4 3H1v1q0 4 4 4m7-5h3v1q0 4-4 4'
                  'M8 10v3m-3 1h6"/></svg></a>')
        if key == "write it on parchment":
            return label[:-9] + self.inline(item, label[-9:]) + trophy
        return self.inline(item, label) + trophy

    def gate(self, rid: str, text: str, here: str) -> str:
        """Keep plate variants and decorative lookalikes bound to the stated base item."""
        target = self.ids.get(rid)
        if target and target.slug != here:
            pattern = re.compile(r"^(?:A look of |An? )(.+?)(?= set on a |: made from it )", re.I)
            if match := pattern.match(text):
                return text[:match.start(1)] + self.inline(target, match[1]) + text[match.end(1):]
        return text

    def existing(self, anchor: str, here: str = "") -> str:
        start, _, label = anchor.partition(">")
        href = HREF.search(start)
        if (href and here.startswith("guide-") and href[2].startswith("adv-") and "<" not in label[:-4]
                and "#" not in start and "class=" not in start):
            return self.guide_step(href[2], label[:-4], anchor)
        if not href or not (target := self.pages.get(href[2])) or "<img" in label:
            return anchor
        if (classes := CLASS.search(start)) and set(classes[2].split()).intersection(
                ("il", "gs", "part", "item-ref", "chain-link", "adv-node", "chip", "tile")):
            return anchor
        label = label[:-4]
        if "mk-el" in start and target.icon:
            # Preserve the compact element symbol and reveal its in-game
            # material on hover or focus, without a competing browser title.
            start = re.sub(r""" title=(["'])(.*?)\1""", "", start)
            return (f'{start} data-name="{escape(target.name)}" aria-label="{escape(target.name)}" '
                    f'data-sprite="{escape(target.icon)}">{label}</a>')
        if not label.strip() or "<" in label:
            return anchor
        alias = self.names.get(normalize(unescape(label)))
        if alias and alias.slug == target.slug:
            target = alias
        return self.inline(target, label, start + ">")

    def specific(self, plain: str, start: int, end: int, target: Target, here: str = "") -> bool:
        before, label, after = plain[:start], plain[start:end], plain[end:]
        if (prefix := PREFIX.search(before)) and prefix[1].lower() not in LEAD:
            if normalize(label) not in QUALIFIED.get(prefix[1].lower(), ()):
                return False
        if (following := NEXT.match(after)) and following[1].lower() not in {"and", "or", "to", "with", "from", "for", "act"}:
            return False
        # Member-only props, costume pieces and foods can coincide with
        # ordinary words ("host", "Swing", "bit"). Use explicit IDs there.
        if target.url and "#variant-" not in target.url and (
                " " not in label or normalize(label) in {"fresh water", "water cauldron"}):
            return False
        if "#member-" in target.url and target.slug.partition(":")[0] != self.providers.get(here):
            # Words like "flower head", "the noise" and "hot wings" are
            # also props, hats and dishes. Require a shared provider or
            # independent evidence from recipes, sources or instructions
            # that explicitly name the object in its in-game spelling.
            return (label == target.name and target.slug.partition(":")[0] != "simplehats"
                    and bool(COUNT.search(before) or re.search(
                        r"\b(?:use|place|craft|equip|hold|obtain|collect|make) (?:a |an |the )?$", before, re.I)))
        if " " in label:
            # A purely descriptive phrase, or a category heading, must not
            # redirect readers to one of several mod-specific variants.
            return True
        key = normalize(target.name)
        if key in CONTEXT_ONLY or target.kind == "Fluid" and key == "blood":
            return False
        if key == "basin" and not re.search(r"(?:[Cc]reate|[Pp]ress \+|[Mm]ixer \+) $", before):
            return False
        if key in ACTIONS and ACTIONS[key].match(after):
            return False
        if key == "pump" and after.lower().startswith(" the "):
            return False
        if label.isupper() and label != target.name:
            return False
        if target.kind == "Brew" or key in DESCRIPTORS or target.slug in self.groups:
            return False
        if key in {"recipe", "gate", "sign", "use", "item", "result", "time", "step", "level"}:
            return False
        if QUALIFIER.match(after):
            return False
        if COUNT.search(before):
            return True
        if key in {"wheat", "paper", "parchment", "gunpowder", "honeycomb", "bellows", "stick",
                   "hopper", "cordage", "crossbow", "obsidian", "saw", "scorchsteel", "feather"}:
            if re.search(r"(?:,|\b(?:a|an|or|and|mix|combine|set|feed|over|place|use|hold|under|insert|drop)) $", before, re.I):
                return True
        if key in SUPPLIES and HANDLING.search(before):
            return True
        if key in GENERIC:
            return not before.strip() and not after.strip() and label[:1].isupper()
        if target.kind == "Material" and re.search(r"\b(?:iron|lead|gold)$", label, re.I):
            return bool(CONTEXT.search(before)) or label == target.name
        return label[:1].isupper() or bool(CONTEXT.search(before))

    def segments(self, raw: str, here: str = "") -> list:
        """Return runs of text and (target, label) pairs. No raw HTML in dynamic previews."""
        if len(raw) < 3 or not self.pages:
            return []
        plain = raw.replace("’", "'").replace("\xa0", " ")
        lower = plain.lower()
        if len(lower) != len(plain):
            return []
        start, parts = 0, []
        scope = self.scopes.get(here, {})
        if here == "guide-character" and lower.strip() in self.kits:
            scope = self.kits[lower.strip()]
        until = 0
        for word in WORD.finditer(lower):
            i = word.start()
            if i < until:
                continue
            if word.end() < len(raw) and raw[word.end()] == ":" and (rid := RESOURCE.match(raw, i)):
                # Preserve literal evidence and bind by registry ID. Material
                # keys and /function names can overlap the item registry.
                until = rid.end()
                target = self.ids.get(rid[1])
                if (target and target.icon and target.slug != here and "Tinkers parts with " not in raw[:i]
                        and not raw[:i].endswith("/function ")):
                    parts.extend((raw[start:i], (target, raw[i:until])))
                    start = until
                continue
            for term in self.words.get(word[0], ()):
                if not lower.startswith(term, i):
                    continue
                end = i + len(term)
                if end < len(raw) and (lower[end].isalnum() or lower[end] in "_/-"):
                    continue
                exact = scope.get(term)
                # These materials are unified as the Create sheet in the
                # pack. Quark's decorative block has the same English name.
                if term in {"iron plate", "iron plates"} and self.providers.get(here) != "quark" and not exact:
                    exact = self.ids.get("create:iron_sheet")
                if term in {"gravel", "sand"}:
                    other = "sand" if term == "gravel" else "gravel"
                    if lower[:i].endswith((f"suspicious {other} or ", f"suspicious {other} and ")):
                        exact = self.ids.get("minecraft:suspicious_" + term)
                if here.startswith(TEA_GUIDES) and term in FIELD_DRINKS:
                    exact = self.ids.get(FIELD_DRINKS[term])
                if term in {"string", "bucket"} and (COUNT.search(plain[:i]) or HANDLING.search(plain[:i])):
                    if not QUALIFIER.match(plain[end:]) and not re.search(r"\b(?:of|bow|fishing) $", lower[:i]):
                        exact = self.ids.get("minecraft:" + term)
                if term in {"lead", "diamond", "candle"} and re.search(r"\b(?:a|your) $", lower[:i]):
                    # The held object is distinct from lead ore, diamond
                    # gear, a candle holder or the name of a longer item.
                    if re.match(r"(?:$|[.,;!?)]| (?:on|to|in|for|from|at|under|over|and|or|with|deep|into)\b)", lower[end:]):
                        exact = self.ids.get("minecraft:" + term)
                if term == "book" and here == "guide-magic" and re.search(r"\ba $", lower[:i]):
                    exact = self.ids.get("minecraft:book")
                target = exact or self.names[term]
                if not target and word[0] in {"the", "a", "an"}:
                    continue
                until = end
                if target and target.slug != here and (exact or self.specific(plain, i, end, target, here)):
                    parts.extend((raw[start:i], (target, raw[i:end])))
                    start = end
                break
        if parts:
            parts.append(raw[start:])
        return parts

    def prose(self, text: str, here: str = "") -> str:
        runs = self.segments(unescape(text) if "&" in text else text, here)
        if not runs:
            return text
        return "".join(escape(r) if isinstance(r, str) else self.inline(r[0], escape(r[1])) for r in runs)

    def emphasis(self, markup: str, here: str) -> str:
        """Retain emphasis inside split object names, never cross an existing control."""
        def place(match):
            phrase = match[0]
            if phrase.startswith("<") and not EMPH.match(phrase):
                return phrase
            if not EMPH.search(phrase):
                return phrase
            spans = list(EMPH.finditer(phrase))
            text, marks, start = "", [], 0
            for m in spans:
                text += unescape(phrase[start:m.start()])
                run = unescape(m[2])
                marks.append((len(text), len(text) + len(run), m[0]))
                text += run
                start = m.end()
            text += unescape(phrase[start:])
            # Only exact, balanced runs entirely inside the same name.
            pos, out, source = 0, [], 0
            for i, m in enumerate(spans):
                left, right, _ = marks[i]
                if left < pos:
                    continue
                for word in WORD.finditer(normalize(text), max(pos, left - 80)):
                    a = word.start()
                    if a > left:
                        break
                    found = False
                    for term in self.words.get(word[0], ()):
                        b = a + len(term)
                        if " " not in term or b < right or not normalize(text).startswith(term, a):
                            continue
                        scoped = self.scopes.get(here, {}).get(term)
                        target = scoped or self.names[term]
                        if not target or target.slug == here or not (scoped or self.specific(text, a, b, target, here)):
                            continue
                        if b < len(text) and (text[b].isalnum() or text[b] in "_/-"):
                            continue
                        if any(a < y and b > x and (a > x or b < y) for x, y, _ in marks):
                            continue
                        first = next(j for j, (x, _, _) in enumerate(marks) if x >= a)
                        last = max(j for j, (_, y, _) in enumerate(marks) if y <= b)
                        lead, tail = text[a:marks[first][0]], text[marks[last][1]:b]
                        if "&" in phrase[spans[first].start()-len(lead):spans[first].start()] or escape(lead) != lead or escape(tail) != tail:
                            continue
                        l, r = spans[first].start() - len(lead), spans[last].end() + len(tail)
                        out.extend([phrase[source:l], self.inline(target, phrase[l:r])])
                        source, pos, found = r, b, True
                        break
                    if found:
                        break
            return "".join(out) + phrase[source:]
        return RUNS.sub(place, markup)

    def prompt(self, match, here):
        """Move practice copy outside the textarea label before linking it."""
        heading, prompt, control, name = match.groups()
        linked = self.prose(prompt, here)
        if linked == prompt:
            return match[0]
        field = "trial-" + name
        return (f'<div class="trial-prompt"><label for="{field}">{heading}</label>'
                f'<span id="{field}-help">{linked}</span>'
                + control.replace("<textarea ", f'<textarea id="{field}" aria-describedby="{field}-help" ')
                + "</div>")

    def field_materials(self, markup: str, here: str) -> str:
        """One linked icon per well. Cost summaries reuse the same named items."""
        def well(match):
            name = normalize(unescape(match[1]))
            rid = "minecraft:" + SEAL_MATERIALS.get(name, "")
            target = self.ids.get(rid)
            if not target or not target.icon:
                return match[0]
            self.scopes.setdefault(here, {})[name] = target
            return "<td>" + self.inline(target, match[1]) + "</td>"

        if 'class="fg-flow"' in markup:
            markup = bind_steps(self, markup)
        if 'class="fg-seal"' in markup:
            markup = re.sub(r'<td><img class="fg-pixel" [^>]+><span>([^<]+)</span></td>', well, markup)
        return markup

    def __call__(self, markup: str, filename: str = "") -> str:
        if not self.pages:
            return markup
        here = filename.removesuffix(".html").split("--")[0]
        removed = here == "removed-content"
        if here.startswith("field-") and "fg-pixel" in markup:
            markup = self.field_materials(markup, here)
        if any(tag in markup for tag in ("<strong>", "<b>", "<em>", "<i>")):
            markup = self.emphasis(markup, here) if not removed else markup
        skip, depth = "", 0
        def token(match):
            nonlocal skip, depth
            part = match[0]
            if not part.startswith("<"):
                if depth or removed:
                    return part
                if ":" in part and self.ingredients:
                    tagged = self.ingredients.prose(part, known_only=True)
                    if tagged != part:
                        return map_text(tagged, lambda text: self.prose(text, here))
                return self.prose(part, here)
            if depth:
                if (name := END.match(part)) and name[1] == skip:
                    depth += -1 if part.startswith("</") else 1
            elif part.startswith("<a "):
                return self.existing(part, here)
            elif part.startswith("<label>") and "<textarea " in part:
                return TRIAL.sub(lambda m: self.prompt(m, here), part)
            elif part.startswith("<nav ") and 'class="fg-links"' in part:
                return re.sub(r"<a\b[^>]*>.*?</a>", lambda m: self.existing(m[0]), part)
            elif SPECIAL.match(part):
                skip, depth = END.match(part)[1], 1
            return part
        body = TEXT.sub(token, markup)
        return share_icons(body) if 'class="fg-flow"' in body else body
