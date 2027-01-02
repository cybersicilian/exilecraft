"""Stable articles for registered recipe components the progression ledger does not cover.

The primary catalogue continues to own its pages, categories and search names.
Namespace-qualified IDs resolve tag members even when their names coincide.
"""
from __future__ import annotations

from collections import defaultdict
from hashlib import sha256
from html import escape
from itertools import chain
import json
import re

ID = re.compile(r"[a-z0-9_.-]+:[a-z0-9_./-]+")
INITIAL = 4
ENTITIES = {"mob", "boss", "npc"}


def inactive_fluids(rows):
    """The pack merges some fluids and some containers separately.

    A hidden bucket or a generic "not an item" classification should not
    suppress the liquid itself. The cider bottle is merged while its fluid
    is explicitly retained for the mixer and spout.
    """
    return {rid for rid, row in rows.items() if row.get("change") in {"merge", "cut"}
            and rid != "garnished:apple_cider"}


def member_targets(pages):
    """The indexed row is the exact reference for a variant without its own recipe.

    The first slice appears on the collection article itself. Later slices
    use Catalogues.members' normal URLs. Keep search free of empty articles.
    """
    from paging import PAGE_SIZE, page_url
    links = {}
    for page in pages:
        for i, rid in enumerate(page.get("mem", ())):
            slug = page["s"] + ("--members" if i >= PAGE_SIZE else "")
            links.setdefault(rid, page_url(slug, i // PAGE_SIZE + 1) + "#member-" + rid)
    return links


def sources_for(pages):
    """Keep explicit game references. Never infer a drop from a text mention."""
    links = defaultdict(dict)
    for page in pages:
        slug = page["s"]
        if rid := page.get("led", {}).get("gate_item"):
            links[rid][slug] = "Used For"
        for drop in page.get("dr", ()):
            links[drop["id"]][slug] = "Drops From"
        if station := page.get("led", {}).get("station"):
            links[station][slug] = "Makes"
        for text in [page.get("d", "")] + [v for _, v in page.get("sec", []) + page.get("ib", [])]:
            for rid in re.findall(r"""data-i=['"]([^'"]+)['"]""", text):
                links[rid].setdefault(slug, "Referenced By")
    return links


def collect(data, unavailable, blocks, pictured, registered, *, fluid_exclusions=frozenset()):
    """Attach a small article to each active, illustrated ID. A same-name
    item or an alias for an existing article must never change destination.
    """
    primary = data["pages"]
    taken = {p["s"] for p in chain(primary, data["guides"])}
    known = {p["id"] for p in primary if p.get("id") and p["k"] not in ENTITIES} | set(data.get("ids", {}))
    # Both the block and the fluid can share their ID with a living mob.
    # Keep the recipe index's ~ prefix until the article has been selected.
    occupied = {p["id"] for p in primary if p.get("id")}
    made, used, groups = defaultdict(list), defaultdict(list), defaultdict(list)
    fluids = data.get("fluid_icons", {})

    def members(slot):
        if slot.get("fl"):
            return ["~" + rid for rid in slot.get("fo") or [slot["fl"]]]
        return slot.get("o", ())

    for i, recipe in enumerate(chain(data["recipes"], data.get("intermediates", ()))):
        for rid in dict.fromkeys(k for slot in recipe["out"] for k in list(members(slot))[:1]):
            made[rid].append(i)
        for rid in dict.fromkeys(k for slot in recipe["in"] for k in members(slot)):
            used[rid].append(i)
        for slot in recipe["in"]:
            if name := slot.get("ft"):
                for rid in members(slot):
                    if name not in groups[rid]:
                        groups[rid].append(name)
    for tag, ids in data.get("tags", {}).items():
        for rid in ids:
            groups[rid].append(tag)

    sources = sources_for(primary)
    from reference_context import guide_sources
    for rid, slug in guide_sources(data["guides"]):
        sources[rid][slug] = "Referenced By"
    for key in sorted(set(used) | set(made) | set(groups) | set(sources)):
        fluid = key.startswith("~")
        rid = key.removeprefix("~")
        if rid in known or not ID.fullmatch(rid):
            continue
        info = data["items"].get(rid, {})
        if fluid:
            if rid in fluid_exclusions or (rid not in occupied and info.get("s")):
                continue
            icon, title, kind = fluids.get(rid), data.get("fluids", {}).get(rid), "fluid"
        else:
            if info.get("s") or rid in unavailable or not (info.get("material") or registered(rid)):
                continue
            kind = "material" if info.get("material") else "block" if rid in blocks else "item"
            icon, title = info.get("sp"), info.get("t")
        if not icon or not title:
            continue
        slug = "inventory-" + re.sub(r"[^a-z0-9]+", "-", rid).strip("-")[:120]
        if fluid and rid in occupied:
            slug += "-fluid"
        if slug in taken:
            slug += "-" + sha256(key.encode()).hexdigest()[:10]
        taken.add(slug)
        new = dict(s=slug, id=rid, m=rid.split(":")[0], k=kind, sp=icon, t=title, inventory=True)
        if key in sources:
            new["sources"] = list(sources[key].items())
        if key in made:
            new["rc"] = made[key]
        if key in used:
            new["ru"] = used[key]
        if key in groups:
            new["groups"] = sorted(set(groups[key]))
        if key in pictured:
            new["pictured"] = pictured[key]
        primary.append(new)
        occupied.add(rid)
        if not fluid:
            info["s"] = slug


def article(site, page, art, recipes) -> str:
    """The namesake's source, ingredient families and all indexed recipes."""
    from views import article_intro
    from article_reference import namesakes, room_section, end_sections

    mod = site.mod_link(page["m"])
    out = [site.crumbs(site.link("guide-crafting", "Crafting and Research"), mod),
           f'<h1>{escape(page["t"])}</h1><div class="body">', article_intro(site.infobox(page, art), namesakes(site, page) + page.get("d", "") + recipes.shortcuts(page)),
           '<div class="article-sections">', room_section(page)]
    if sources := page.get("sources"):
        from player_tables import table
        rows = [(escape(kind), site.link(slug, site.by_slug[slug]["t"])) for slug, kind in sources]
        out.append('<h2 id="references">References</h2>' + table(("Relationship", "Page"), rows))
    if tags := page.get("groups"):
        buttons = []
        for tag in tags:
            if page["k"] == "fluid":
                members = recipes.fluid_members.get(tag, [])
                if members:
                    buttons.append(site.ingredients.controls({"ft": tag, "fl": members[0], "fo": members}))
            else:
                buttons.append(site.tag_link(tag))
        if buttons:
            out.append(f'<h2>Ingredient Tags</h2><div class="recipe-parts">{" ".join(buttons)}</div>')
    out.extend((recipes.render(page), end_sections(page)))
    return '<article class="page inventory">' + "".join(out) + "</div></div></article>"


def uses(book, ids) -> str:
    """Show the first rows directly. Identical lists have a single on-demand
    file, including offline copies. Never fetch the graph to display a table.
    """
    if not ids:
        return ""
    key = tuple(ids)
    first = "".join(book.use_row(i) for i in ids[:INITIAL])
    controls, attr = "", ""
    if len(ids) > INITIAL:
        if key not in book.lists:
            from power_terms import prose
            rows = [prose(book.use_row(i)) for i in ids]
            raw = json.dumps(rows, ensure_ascii=False, separators=(",", ":"))
            digest = sha256(raw.encode()).hexdigest()[:20]
            file = book.out / "uses" / (digest + ".js")
            file.parent.mkdir(exist_ok=True)
            file.write_text(f'window.inventoryUses("{digest}",{raw});\n', encoding="utf-8")
            book.lists[key] = digest
        attr = f' data-uses="{book.lists[key]}"'
        controls = (f'<div class="scope"><input type="search" aria-label="Filter uses" autocomplete="off" '
                    f'placeholder="Filter {len(ids):,} recipes…">'
                    '<button type="button" class="reset" hidden>Clear</button></div>'
                    '<p role="status" class="meta"></p>')
    more = (f'<button class="more" type="button">Show More ({len(ids)-INITIAL:,})</button>' if controls else "")
    return (f'<section class="lookup inventory-uses" id="uses"{attr}><h2>Used In</h2>{controls}'
            '<div class="tw"><table class="wt uses"><thead><tr><th>Result</th><th>Recipe</th>'
            f'<th>Station</th></tr></thead><tbody>{first}</tbody></table></div>{more}</section>')


RECORDS = "recipe-references"
RECORD_SIZE = 24


def recipe_records(site) -> dict[str, str]:
    """Keep hidden ingredients inspectable without listing them as obtainable.

    The recipe viewer can hide a valid tag member, even one whose display
    name matches a different, obtainable item. Bind it by ID and registry.
    Existing articles, collection members and equivalents take priority.
    """
    from paging import page_url
    if "hidden_items" not in site.w:
        return {}
    ids = [rid for rid, info in site.w.get("items", {}).items() if info.get("sp") and ID.fullmatch(rid)]
    ids.extend("~" + rid for rid in site.w.get("fluids", {}) if rid in site.w.get("fluid_icons", {}))
    keys = [rid for rid in ids if site.info(rid)["s"] not in site.by_slug
            and rid not in site.member_links and rid not in site.row_links]
    keys.sort(key=lambda rid: (site.info(rid)["t"].casefold(), rid))
    return {rid: page_url(RECORDS, i // RECORD_SIZE + 1) + "#member-" + rid for i, rid in enumerate(keys)}


def write_records(site, write, title) -> None:
    """Give each non-catalogue ingredient a stable landing row and its alternatives."""
    from paging import page_url, pager
    records = site.recipe_records
    if not records:
        return
    families = defaultdict(list)
    for tag, members in site.w.get("tags", {}).items():
        for key in members:
            if key in records:
                families[key].append(tag)
    hidden = set(site.w["hidden_items"])
    keys = list(records)
    label = "Recipe References"
    for start in range(0, len(keys), RECORD_SIZE):
        number = start // RECORD_SIZE + 1
        nav = pager(RECORDS, number, len(keys), RECORD_SIZE, label)
        rows = []
        for rid in keys[start:start + RECORD_SIZE]:
            kind = "Fluid" if rid.startswith("~") else "Item"
            state = "Hidden from the recipe viewer" if rid in hidden else "Listed in recipe data"
            sample = site.w["items"].get(rid, {}).get("pictured")
            note = f'<br>Pictured · {escape(sample)}' if sample else ""
            tags = " ".join(site.tag_link(tag) for tag in sorted(set(families[rid])))
            identity = escape(rid.removeprefix("~"))
            rows.append(f'<tr id="member-{escape(rid)}"><td>{site.item_link(rid)}{note}</td>'
                        f'<td>{state}<br>{kind} · <code>{identity}</code></td><td>{tags or "—"}</td></tr>')
        body = (f'<article class="page inventory"><h1>{label}</h1>'
                '<p>These entries appear in recipes or tags. Some cannot be obtained directly. '
                'Open a tag to find other ingredients that fit.</p>' + nav +
                '<div class="tw"><table class="wt recipe-records"><thead><tr><th>Ingredient</th><th>In Game</th>'
                '<th>Ingredient Tags</th></tr></thead><tbody>' + "".join(rows) + '</tbody></table></div></article>')
        write(page_url(RECORDS, number), f"{label} · Page {number} · {title}", body)


# Compatibility names in the progression lists can coexist with the
# registered item. Keep the old row's ID and link the illustrated title
# to its active article. A name match on its own is insufficient.
COLLECTION_NAMES = {
    "vampirism:church_altar": "vampirism:altar_cleansing",
    "vampirism:bloody_spruce_sapling": "vampirism:dark_spruce_sapling",
    "vampirism:castle_block_dark_stone": "vampirism:dark_stone",
    "vampirism:castle_slab_dark_stone": "vampirism:dark_stone_slab",
    "vampirism:castle_stairs_dark_stone": "vampirism:dark_stone_stairs",
    "butterflies:butterfly_net_fireproof": "butterflies:fireproof_butterfly_net",
    "goetydelight:bowl_of_snap_unholy_tripe": "goetydelight:snap_unholy_tripe",
}


def collection_names(items, hidden):
    for old, active in COLLECTION_NAMES.items():
        if old not in items or active in hidden or active not in items:
            continue
        row, source = items[old], items[active]
        if row.get("s") or row["t"] != source["t"] or not source.get("sp"):
            continue
        row.pop("record", None)
        row["sp"] = source["sp"]
        if source.get("s"):
            row["s"] = source["s"]
        else:
            row["member"] = active


def illustrate_collections(data, pretty) -> None:
    """Use one actual member as the collection preview, without changing saved URLs.

    Ledger wildcards encode membership. Only rewrite a mechanically
    expanded wildcard title. Keep hand-written labels and existing slugs.
    """
    from fnmatch import fnmatchcase
    hidden = set(data.get("hidden_items", ()))
    pages = data["pages"]
    collection_names(data["items"], hidden)
    objects = {rid: info for rid, info in data["items"].items() if info.get("sp")}
    objects.update({row["id"]: row for row in pages if row.get("id") and row.get("sp")
                    and row["k"] in {"item", "block", "food", "material", "ingredient"}})
    actors = {row["id"]: row for row in pages if row.get("id") and row.get("sp") and row["k"] in ENTITIES}
    for page in pages:
        if page["k"] != "set":
            continue
        pattern = page.get("pat", "")
        leaf = pattern.rsplit(":", 1)[-1]
        old = page["t"]
        if "*" in leaf and old == pretty(leaf.replace("*", "all")):
            base = pretty(leaf.replace("*", "_"))
            mod = data.get("mods", {}).get(page.get("m"), "")
            name = (base + " Variants" if base else (mod + " Collection").strip())
            page["t"] = name
            if page.get("d"):
                page["d"] = page["d"].replace(f"<b>{escape(old)}</b>", f"<b>{escape(name)}</b>", 1)
        if page.get("sp"):
            continue
        records = actors if pattern.startswith("mob:") else objects
        pool = page.get("mem") or []
        if not pool and ":" in pattern and "*" in pattern:
            spec = pattern.removeprefix("mob:")
            prefix = spec.partition("*")[0]
            pool = sorted(rid for rid in records if rid.startswith(prefix) and fnmatchcase(rid, spec))
        selected = next((rid for rid in pool if rid in records and rid not in hidden), None)
        if not selected:
            selected = next((rid for rid in pool if rid in records), None)
        if selected:
            member = records[selected]
            page["sp"] = member["sp"]
            page["pictured"] = member.get("pictured") or member["t"]
            if not member.get("pictured"):
                if records is actors:
                    page["pictured_actor"] = member["s"]
                else:
                    page["pictured_item"] = selected
