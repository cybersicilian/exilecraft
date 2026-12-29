#!/usr/bin/env python3
"""The pack's keys: contextual rules first, moved defaults only where a rule can't separate two bindings (#205, #234).

    python3 pack/tools/keybinds/keybinds.py            # check, then write pack/config/defaultoptions/keybindings.txt
    python3 pack/tools/keybinds/keybinds.py --check    # check the plan and the shipped file
    python3 pack/tools/keybinds/keybinds.py --check-live <instance>/logs/exile-keys.tsv   # audit current keys without writing
    python3 pack/tools/keybinds/keybinds.py --report <instance>/logs/exile-keys.tsv   # refresh contexts from a game
    python3 pack/tools/keybinds/keybinds.py --apply <instance>   # give an older instance the plan (#3319)

Inputs, all beside this file unless named:
- defaults.txt: every binding's mod default (from an instance's options.txt).
- contexts.tsv: each binding's own conflict context (scan_jars.py reads it from bytecode; --report from the game).
- RULES: Exile Core's assets/exile_core/exile_keys/*.json (pack.json, guns.json, ...), the files the game reads. A rule makes its bindings
  apply only in a situation (holding a tool, riding, falling) and gives them a priority; the strongest live claim on a
  key gets it, and a binding no rule names claims at 0.
- REMAP below: new default keys, for pairs no situation separates.

Two bindings clash when they sit on the same key and modifier, their own contexts overlap (GUI and in-game never do;
UNIVERSAL overlaps everything), their priorities are equal and their conditions can hold at once. Every clash fails
the run, except keys in SHARED, which are shared by design. A rule may also not take a RESERVED vanilla key (walking,
chat, the hotbar) away from it.

Default Options applies keybindings.txt as the defaults: a player's own changed keys are kept, and Reset in Controls
returns to these.
"""
import argparse, json, os, sys
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
PACK = os.path.dirname(os.path.dirname(HERE))
ROOT = os.path.dirname(PACK)
OUT = os.path.join(PACK, "config", "defaultoptions", "keybindings.txt")
RESOURCES = os.path.join(ROOT, "mods", "exile-core", "src", "main", "resources")
RULES = os.path.join(RESOURCES, "assets", "exile_core", "exile_keys", "pack.json")
U = "key.keyboard.unknown"

# binding -> (new key[:MODIFIER], why). Only what no rule can fix: two always-live bindings on one key.
REMAP = {
    "key.trashslot.delete_all": (U, "bulk discard reaches open containers and only the last stack can be recovered"),
    "key.punchy.open_main_menu": ("key.keyboard.f8:SHIFT", "F8 toggles shaders"),
    "key.punchy_moves.camera_editor": ("key.keyboard.f7:SHIFT", "F7 selects shaders"),
    "key.punchy_moves.camera_toggle_v": ("key.keyboard.f7:CONTROL", "V casts the selected spell"),
    "key.punchy_moves.free_camera": ("key.keyboard.backslash", "B opens the backpack"),
    "key.punchy_moves.emote_menu": ("key.keyboard.f10", "C is crawl"),
    "key.punchy.inspect": ("key.keyboard.i:CONTROL", "I looks up a hovered item"),
    "key.punchy.triggerable.punchy_sword_inspect_old": (U, "use Inspect, J opens the Ledger"),
    "key.punchy.triggerable.punchy_sword_inspect_rework": (U, "use Inspect, G opens accessories"),
    **{"key.aero_cam_sync.devtest." + name: (U, "development controls stay available in Controls")
       for name in ("collision", "policy", "probe", "snapshot", "suppress", "third_person", "vanilla_eye")},
    **{"key.electrodynamics." + name: (U, "the pack uses the monazite, not this equipment")
       for name in ("jetpackascend", "jetpackmode", "servoleggingsmode", "swapbattery", "togglenvgs", "toggleservoleggings")},
    "iris.keybind.toggleShaders": ("key.keyboard.f8", "K is Quark's lock rotation; shaders live on the F keys"),
    "iris.keybind.shaderPackSelection": ("key.keyboard.f7", "O was Apotheosis' radial mining; kept beside the toggle"),
    "iris.keybind.reload": ("key.keyboard.f8:CONTROL", "R is the spell wheel"),
    "quark.keybind.variant_selector": (U, "Chipped is the pack's decor-variant tool"),
    "quark.keybind.change_hotbar": (U, "Z is the Tinkers helmet; Twilight's swap does the same"),
    "key.twilightforest.swap_hotbar": (U, "duplicate of Quark's hotbar swap"),
    "key.twilightforest.zoom": (U, "Z is the Tinkers helmet"),
    "key.creategbd.beam_reactor_toggle": (U, "one machine's toggle; bind it if you build one"),
    "key.parcool.dodge": (U, "Monster Expansion's roll (X) is the pack's one dodge"),
    "key.parcool.hide_in_block": (U, "C is crawl, always live"),
    "key.loadToolbarActivator": (U, "creative hotbar saving; the pack is survival"),
    "key.saveToolbarActivator": (U, "creative hotbar saving; the pack is survival"),
    "keys.vampirism.select_skills": (U, "Vampirism's menu: our Vampire and Werewolf skills live in the Ledger (#3056)"),
    "keys.vampirism.skill_screen": (U, "Vampirism's skill screen: its skills come from our form trees, not points (#3056)"),
    "keys.vampirism.minion_task": (U, "minions are off by config (#3056)"),
    # Vampirism and Werewolves' other keys (#3159): their mod defaults sat on the spell wheel, the hotbar and crawl.
    "keys.vampirism.action": ("key.keyboard.b:ALT", "R is the spell wheel; the vampire's action wheel (bat form) is Alt+B"),
    "keys.vampirism.action1": (U, "1-3 are the hotbar; the action wheel (Alt+B) reaches every action"),
    "keys.vampirism.action2": (U, "1-3 are the hotbar; the action wheel (Alt+B) reaches every action"),
    "keys.vampirism.action3": (U, "1-3 are the hotbar; the action wheel (Alt+B) reaches every action"),
    "keys.vampirism.select_ammo": (U, "C is crawl; Vampirism's crossbows and quarrels are cut (Tinkers crossbow)"),
    "keys.vampirism.suck": (U, "the vampire bites by crouching with an empty hand (Vampire.onFeed, #3056); V is casting"),
    "keys.werewolves.bite": (U, "the werewolf bites as the vampire does, crouching with an empty hand (#3056); V is casting"),
    "keys.vampirism.vision": ("key.keyboard.comma", "N is taken four times over; comma was free"),
    "keys.vampirism.blood_potion_crafting": (U, "a hunter's key; the hunter faction is closed to players"),
    "mod.chiselsandbits.keys.reset-caches": (U, "debug"),
    "petrolpark.key.qEFFWE": (U, "debug"),
    "petrolpark.key.deleteItem": (U, "debug"),
    # Always-live keys that shared a letter with another always-live key.
    "supplementaries.keybind.quiver": ("key.keyboard.v", "mod default; listed so a later change is noticed"),
    "key.sophisticatedbackpacks.inventory_interaction": ("key.keyboard.c:SHIFT", "C is crawl"),
    "keybinds.give_up": ("key.keyboard.g:CONTROL", "G is accessories; giving up should take two keys"),
    "keybinds.show_wounds": (U, "no menus: the HUD figure and the Ledger's Body page show the wounds, Core's bandages treat from the hand (#80)"),
    "create_mobile_packages.keyinfo.open_portable_stock_ticker": ("key.keyboard.apostrophe", "G is accessories"),
    "create_mobile_packages.keyinfo.open_player_networks_screen": (U, "no menus the pack doesn't need (Ian, 2026-12-06): the networks screen; the stock ticker stays"),
    "key.oritech.augment_screen": ("key.keyboard.g:SHIFT", "G is accessories"),
    "key.celestech.implante_modo": ("key.keyboard.n:ALT", "implants are worn inside; their keys live on Alt"),
    "key.celestech.implante_sobremarcha": ("key.keyboard.g:ALT", "implants live on Alt"),
    "key.celestech.implante_bolsillo": ("key.keyboard.m:ALT", "implants live on Alt"),
    "key.celestech.ver_mundo": ("key.keyboard.o:ALT", "Y was free but Ctrl+Y is redo; the guide pair sits on O"),
    # Worn gear is on all the time, so it can't take V (cast), B (backpack), G or H from the player.
    "key.celestech.visor_alternar": ("key.keyboard.v:ALT", "V is spell casting"),
    "key.celestech.visor_prospectar": ("key.keyboard.b:ALT", "B is the backpack"),
    # A rule may not take chat or movement keys, so these tool keys sit on Alt even with the rule.
    # Both shift keys of a vehicle on C would tie with the vehicle console's C.
    "tfmg.keyinfo.transmission_shift_up": ("key.keyboard.page.up", "C and V are the console's; Page Up/Down shift gears"),
    "tfmg.keyinfo.transmission_shift_down": ("key.keyboard.page.down", "C is the console's third key"),
    # Guns are modified at the gunsmith's vise, not in a screen (docs/guns-and-brewing.md, #489).
    "key.irons_artifice.open_modifier_menu": (U, "the vise replaces Iron's modifier menu; the server refuses its packet"),
    "key.ntgl.attachments": (U, "the vise replaces NTGL's attachment screen"),
    "key.ntgl.leave": (U, "G is accessories; NTGL's power armor is cut (guns.csv: NTGL is CGS's runtime only)"),
    # H is the how-to key (Exile Core's process cards come back on it); what else sat on plain H moves off.
    "accessories.key.open_accessories_screen": (U, "H is the how-to card; G is Curios' screen, and Accessories' own has its button in the inventory"),
    "key.hide_icons": (U, "H is the how-to card; voice chat's own settings hide the icons"),
    "key.neovitae.edit_hud": (U, "H is the how-to card; the HUD layout editor is rare, bind it to rearrange the HUD"),
    "key.superbwarfare.edit_mode": (U, "H is the how-to card; Superb Warfare's hand guns are cut (docs/warfare.md)"),
    # Refreshed from the 2026-12-04 client (#2539): ~300 bindings the checker had never seen.
    "key.jei.showRecipe": (U, "the Ledger is the recipe viewer (#1758); R over an item opens its recipes"),
    "key.jei.showUses": (U, "the Ledger is the recipe viewer (#1758); U over an item opens its uses"),
    "key.jei.bookmark": (U, "the Ledger is the recipe viewer (#1758); A over an item marks it"),
    "key.jei.recipeBack": (U, "the Ledger is the recipe viewer (#1758); Backspace in a screen clears the Catalogue's search (#1771)"),
    "key.ars_nouveau.head_curio_hotkey": (U, "G is Curios; the head curio's menu opens from it"),
    "key.goety.activate_curio": ("key.keyboard.a:SHIFT", "G is Curios; Shift+A activates a Goety curio"),
    "key.goety.ceaseFire": ("key.keyboard.f:SHIFT", "B is the backpack; Shift+F holds or releases your servants' fire"),
    "key.goety.witch.extractPotions": ("key.keyboard.e:SHIFT", "witch keys sit on Shift; G is Curios"),
    "key.goety.witch.robe": ("key.keyboard.v:SHIFT", "witch keys sit on Shift; V casts"),
    "key.goety.lich.lichForm": ("key.keyboard.l:SHIFT", "lich keys sit on Shift (night vision Shift+M)"),
    "key.goety.lich.magnet": ("key.keyboard.r:SHIFT", "lich keys sit on Shift; R is the spell wheel"),
    "key.goety.lich.laugh": (U, "a cosmetic laugh; K was Quark's rotation lock"),
    "key.legendary_monsters.helmet_ability": ("key.keyboard.c:ALT", "worn gear lives on Alt; C crawls"),
    "key.legendary_monsters.roar_ability": ("key.keyboard.c:ALT", "worn gear lives on Alt; shares Alt+C with the other helmets, one helmet at a time"),
    "key.legendary_monsters.mossy_chestplate_ability": ("key.keyboard.e:ALT", "worn gear lives on Alt; R is the spell wheel"),
    "key.legendary_monsters.fiery_boots_ability": ("key.keyboard.f:ALT", "worn gear lives on Alt; X dodges"),
    "key.deeperdarker.boost": ("key.keyboard.w:ALT", "worn gear lives on Alt; B is the backpack"),
    "key.rocketnautics.toggle_alignment": ("key.keyboard.y:ALT", "worn gear lives on Alt; Y is MineTorio research"),
    "key.aether.invisibility_toggle.desc": ("key.keyboard.i:SHIFT", "V casts; Shift+I for invisibility"),
    "key.aero_cam_sync.toggle": (U, "a viewing preference; set it in its config"),
    "key.aero_player_tilt.toggle": (U, "a viewing preference; set it in its config"),
    "key.camping.open": (U, "no menus the pack doesn't need (Ian, 2026-12-06): one portable store by key, the Sophisticated backpack; the camping pack still opens from the hand"),
    "key.minetorio.pack": ("key.keyboard.b:SHIFT", "B is the backpack; Shift+B is MineTorio's pack"),
    "key.satiscraftory.open_build_menu": ("key.keyboard.b:CONTROL", "B is the backpack; Ctrl+B builds"),
    "key.toms_storage.open_terminal": ("key.keyboard.s:CONTROL", "B is the backpack; Ctrl+S opens the storage terminal"),
    "key.cyberspace.cyberspace_leave_keybind": ("key.keyboard.q:CONTROL", "C crawls; Ctrl+Q quits cyberspace"),
    "key.monsterexpansion.arborix_call_key": ("key.keyboard.x:SHIFT", "C crawls; beside the Arborix's jump on X"),
    "key.species.disguise_action": ("key.keyboard.d:ALT", "G is Curios; Alt+D for disguise"),
    "key.voice_chat": ("key.keyboard.n:CONTROL", "V casts; the voice menu sits by Ctrl+M mute"),
    "key.voice_chat_group": (U, "G is Curios; groups open from the voice menu (Ctrl+N)"),
    "key.disable_voice_chat": (U, "N is MineTorio logistics; the voice menu (Ctrl+N) and Ctrl+M mute cover it"),
    "key.dungeonconfig.open": (U, "a settings screen; K is Quark's rotation lock"),
    "key.minetorio.belt_path": ("key.keyboard.k:SHIFT", "K is Quark's rotation lock; Shift+K traces a belt"),
    "key.minetorio.ping": ("key.keyboard.t:ALT", "Alt+G is the implants' overdrive; a ping sits by T, chat"),
    "key.minetorio.network": ("key.keyboard.n:SHIFT", "Alt+N is the implants' mode"),
    "key.minetorio.pollution_stats": ("key.keyboard.o:SHIFT", "Alt+O is the tablet's view; beside pollution on O"),
    "key.superbwarfare.config": (U, "a settings screen; Alt+O is the tablet's view"),
    "key.superbwarfare.melee": (U, "Superb Warfare's hand guns are cut (docs/warfare.md)"),
    "key.parcool.open_setting_skilltree": (U, "no menus: ParCool's moves are Agility perks in the Ledger"),
    "key.effortlessbuilding.undo.desc": ("key.keyboard.z:SHIFT", "Z picks up from belts and Ctrl+Z is MineTorio's undo"),
    "key.effortlessbuilding.redo.desc": ("key.keyboard.y:SHIFT", "Y is MineTorio research"),
    "key.weaponmaster_ydm.opengui": (U, "a settings screen; V casts"),
    "key.minetorio.armor_grid": (U, "no menus: MineTorio's armour tab is cut (HiddenTabsMixin)"),
    "key.superbwarfare.vehicle_seek": ("key.keyboard.g", "X is a vehicle's interact; aboard, G locks on (Curios waits till you step out)"),
    "simulated.keyinfo.rotate_mode": ("key.keyboard.tab:SHIFT", "Tab is the player list"),
    # M is the atlas (Ian, 2026-12-04); what sat beside it keeps its letter on a modifier.
    "key.mute_microphone": ("key.keyboard.m:CONTROL", "M is the atlas; on Ctrl a map press never mutes you"),
    "key.goety.lich.nightVision": ("key.keyboard.m:SHIFT", "M is the atlas; only a lich uses it"),
    # Screens with nothing the pack needs (Ian, 2026-12-06: "remove unnecessary menus").
    "key.aether.open_accessories.desc": (U, "no menus: Aether accessories are cut (Curios holds accessories)"),
    "key.apotheosis.open_world_tier_select": (U, "no menus: manual world-tier changes are off (apotheosis.cfg)"),
    "key.guideme.guide": (U, "no menus: the guide item is hidden; the Ledger is the manual"),
    "key.jade.config": (U, "no menus: the look-at panel is the pack's own style"),
    "key.minetorio.research": (U, "no menus: MineTorio research is off (enableResearch=false)"),
    "key.presencefootsteps.settings": (U, "no menus: a client setting nobody needs mid-game"),
    "key.ars_nouveau.open_documentation": (U, "no menus (Ian, 2026-12-06): held Ctrl opened a doc page on every press; the Ledger is the manual"),
}
# The client reads the same transitions for players carrying options.txt across updates.
with open(os.path.join(RESOURCES, "exile_core", "key_moves.json")) as f:
    MOVES = json.load(f)
REMAP.update({name: (move["to"], "reserve J and H including sneak gestures (#3780)") for name, move in MOVES.items()})
EXCLUSIVE = {"key.keyboard.j": "key.exile_core.ledger", "key.keyboard.h": "key.exile_core.how_to"}

REMAP.update({f"key.ntgl.debug_{k}": (U, "NTGL's model-tuning debug keys") for k in (
    "x_add", "x_sub", "y_add", "y_sub", "z_add", "z_sub", "rx_add", "rx_sub", "ry_add", "ry_sub", "rz_add", "rz_sub",
    "zero", "show", "tuning_mode")})

# Keys shared by design: hold-modifiers, jump reused in the air, mouse buttons reused near ledges or in machines.
SHARED = {
    "key.keyboard.left.alt", "key.keyboard.left.shift", "key.keyboard.left.control", "key.keyboard.space",
    "key.mouse.left", "key.mouse.right", "key.mouse.middle",
}
# Pairs that share a key by design and fire together (NeoForge sends a key to every live binding on it).
PAIRS = {
    frozenset(("key.forward", "key.superbwarfare.move_forward")): "Superb Warfare drives with the walking keys",
    frozenset(("key.back", "key.superbwarfare.move_backward")): "Superb Warfare drives with the walking keys",
    frozenset(("key.left", "key.superbwarfare.move_left")): "Superb Warfare drives with the walking keys",
    frozenset(("key.right", "key.superbwarfare.move_right")): "Superb Warfare drives with the walking keys",
    frozenset(("key.back", "key.immersiveengineering.magnetEquip")): "IE's magnet glove is a double tap of walking back",
}
# Vanilla keys no rule may take away (NeoForge gives these the IN_GAME context).
RESERVED = {
    "key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint", "key.attack",
    "key.use", "key.chat", "key.playerlist", "key.command", "key.inventory", "key.drop", "key.swapOffhand",
} | {f"key.hotbar.{i}" for i in range(1, 10)}
VANILLA_IN_GAME = {"key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak", "key.sprint",
                   "key.attack", "key.chat", "key.playerlist", "key.command", "key.togglePerspective", "key.smoothCamera"}


def read_lines(path):
    with open(path) as f:
        return [l.rstrip("\n") for l in f if l.strip() and not l.startswith("#")]


def load_defaults():
    return dict(l.split(":", 1) for l in read_lines(os.path.join(HERE, "defaults.txt")))


def load_contexts():
    out = {}
    path = os.path.join(HERE, "contexts.tsv")
    if os.path.exists(path):
        for l in read_lines(path):
            name, ctx = l.split("\t")[:2]
            out[name] = ctx
    return out


def context_of(name, contexts, when=None):
    """A binding's own context, narrowed by its rule: a rule that applies only in screens makes it GUI."""
    if name in VANILLA_IN_GAME:
        return "IN_GAME"
    if when == {"screen": True}:
        return "GUI"
    ctx = contexts.get(name, "unknown")
    return "IN_GAME" if ctx == "unknown" else ctx


def overlap(a, b):
    """NeoForge: UNIVERSAL conflicts with everything; IN_GAME and GUI only with themselves. A custom context is
    read as UNIVERSAL, the cautious reading."""
    norm = lambda c: c if c in ("IN_GAME", "GUI") else "UNIVERSAL"
    a, b = norm(a), norm(b)
    return a == "UNIVERSAL" or b == "UNIVERSAL" or a == b


# Whether two rules can apply at once is not proven here. Skald's L10 proves it (tools/skald/src/keys.ts lowers
# each rule's `when` into the quest language's conditions and sweeps them with the Curve-proven evaluator) and
# writes disjoint.json beside this file; this script only reads that table (docs/quest-script.md, #1722).
TABLE = os.path.join(HERE, "disjoint.json")
REMAKE = "run `bun src/cli.ts keys` in tools/skald and commit pack/tools/keybinds/disjoint.json"


def rules_hash():
    """SHA-256 of the rule files as keys.ts hashes them: each file's name, a NUL, its bytes, a NUL, in name order."""
    import hashlib
    h = hashlib.sha256()
    folder = os.path.dirname(RULES)
    for name in sorted(n for n in os.listdir(folder) if n.endswith(".json")):
        with open(os.path.join(folder, name), "rb") as f:
            h.update(name.encode() + b"\0" + f.read() + b"\0")
    return h.hexdigest()


def load_disjoint(count):
    """The pairs of rules (by their place in load_rules' list) that can never apply at once."""
    if not os.path.exists(TABLE):
        sys.exit(f"{os.path.relpath(TABLE, ROOT)} is missing: {REMAKE}")
    with open(TABLE) as f:
        table = json.load(f)
    if table.get("rules") != rules_hash() or table.get("count") != count:
        sys.exit(f"{os.path.relpath(TABLE, ROOT)} was made from other key rules: {REMAKE}")
    return {frozenset(pair) for pair in table["disjoint"]}


def load_rules():
    """Every exile_keys/*.json beside pack.json, concatenated as Exile Core's KeyRuleLoader reads them."""
    rules = []
    for name in sorted(os.listdir(os.path.dirname(RULES))):
        if name.endswith(".json"):
            with open(os.path.join(os.path.dirname(RULES), name)) as f:
                rules += json.load(f)["rules"]
    return [(r["bindings"], r.get("when"), r.get("priority", 1), i) for i, r in enumerate(rules)]


def rule_for(name, rules):
    """The rule that names a binding: its `when` (None when it always applies), its priority and its place in the
    rule list; a binding no rule names always applies at priority 0 and has no place."""
    for bindings, when, prio, index in rules:
        for b in bindings:
            if b == name or ("*" in b and name.startswith(b.split("*")[0]) and name.endswith(b.split("*")[-1])):
                return when, prio, index
    return None, 0, None


def split(key):
    parts = key.split(":")
    return parts[0], (parts[1] if len(parts) > 1 else "NONE")


def check(binds, contexts, rules):
    errors = []
    for name in REMAP:
        if name not in binds:
            errors.append(f"REMAP names an unknown binding: {name}")
    apart = load_disjoint(len(rules))
    for bindings, _, _, _ in rules:
        for b in bindings:
            if "*" not in b and b not in binds:
                errors.append(f"pack.json names an unknown binding: {b}")
    final = {n: (REMAP[n][0] if n in REMAP else k) for n, k in binds.items()}
    return final, errors + conflicts(final, contexts, rules, apart, defaults=True)


def conflicts(final, contexts, rules, apart, defaults=False):
    errors = []
    groups = defaultdict(list)
    for n, k in final.items():
        key, mod = split(k)
        if key != U:
            when, prio, index = rule_for(n, rules)
            groups[(key, mod)].append((n, context_of(n, contexts, when), index, prio))
    if defaults:
        for key, owner in EXCLUSIVE.items():
            owners = [(row[0], mod) for (code, mod), rows in groups.items() if code == key for row in rows]
            if owners != [(owner, "NONE")]:
                errors.append(f"EXCLUSIVE {key} must belong only to {owner}, found {owners}")
    for (key, mod), members in sorted(groups.items()):
        for i, (a, ca, wa, pa) in enumerate(members):
            for b, cb, wb, pb in members[i + 1:]:
                if not overlap(ca, cb):
                    continue
                if frozenset((a, b)) in PAIRS:
                    continue
                if pa != pb:
                    low, high = (a, b) if pa < pb else (b, a)
                    if low in RESERVED and key not in SHARED:
                        errors.append(f"RESERVED {key} {mod}: {high} would take it from {low}")
                    continue
                if key in SHARED or frozenset((a, b)) in PAIRS or frozenset((wa, wb)) in apart:
                    continue
                errors.append(f"CLASH {key} {mod}: {a} and {b} (priority {pa}, {ca}/{cb})")
    return errors


def check_live(path, rules):
    """Read current bindings, including player changes and new mods. Never apply REMAP here."""
    keys, contexts = {}, {}
    for line in read_lines(path):
        fields = line.split("\t")
        if len(fields) != 9 or not all(fields[i] for i in (0, 2, 3, 6)):
            sys.exit("Expected a nine-column exile-keys.tsv report")
        name, _, key, modifier, _, _, context, _, _ = fields
        if name in keys:
            sys.exit(f"Duplicate binding in report: {name}")
        keys[name] = f"{key}:{modifier}"
        contexts[name] = context
    if not keys:
        sys.exit("Empty key report")
    added = sorted(set(keys) - load_defaults().keys())
    print(f"{len(keys)} current bindings, {len(added)} outside the recorded defaults")
    for name in added:
        print(f"NEW {name} {keys[name]}")
    errors = conflicts(keys, contexts, rules, load_disjoint(len(rules)))
    if errors:
        sys.exit("\n".join(errors))


def render(final):
    return "".join(f"key_{n}:{':'.join(split(final[n]))}\n" for n in sorted(final))


def refresh_from_report(path):
    """Take each binding's context from the game's report; add bindings defaults.txt lacks."""
    defaults, contexts = load_defaults(), load_contexts()
    added = []
    for l in read_lines(path):
        cols = l.split("\t")
        name, ctx, dkey, dmod = cols[0], cols[6], cols[4], cols[5]
        contexts[name] = ctx
        if name not in defaults:
            defaults[name] = dkey if dmod == "NONE" else f"{dkey}:{dmod}"
            added.append(name)
    with open(os.path.join(HERE, "contexts.tsv"), "w") as f:
        f.write("# binding\tcontext\tsource  (from the game's logs/exile-keys.tsv)\n")
        for n in sorted(contexts):
            f.write(f"{n}\t{contexts[n]}\treport\n")
    if added:
        with open(os.path.join(HERE, "defaults.txt"), "a") as f:
            f.write("# Added from a game report; check the default is the mod's own, not the pack's.\n")
            for n in added:
                f.write(f"{n}:{defaults[n]}\n")
    print(f"contexts for {len(contexts)} bindings; {len(added)} new bindings added to defaults.txt")


def apply_to(instance):
    """Writes the plan into an instance made before it (#3319): Default Options applies keybindings.txt only on an
    instance's first start. A binding still at its mod default takes the plan's key; one the player changed is kept.
    Backs options.txt up first, and refuses while that instance's game runs (it rewrites options.txt on exit)."""
    import shutil, subprocess, time
    opts = os.path.join(instance, "options.txt")
    if subprocess.run(["pgrep", "-f", os.path.abspath(instance)], capture_output=True).returncode == 0:
        sys.exit(f"{instance}: its game is running; quit it first, or the game writes its old keys back on exit")
    defaults = {n: split(k) for n, k in load_defaults().items()}
    plan = {}
    for l in read_lines(OUT):
        name, rest = l[len("key_"):].split(":", 1)
        plan[name] = split(rest)
    lines, moved = open(opts).read().split("\n"), 0
    current = {l[4:].split(":", 1)[0]: split(l.split(":", 1)[1])
               for l in lines if l.startswith("key_") and ":" in l}
    for i, l in enumerate(lines):
        if not l.startswith("key_") or ":" not in l:
            continue
        name, value = l[len("key_"):].split(":", 1)
        legacy = name in MOVES and split(value) == split(MOVES[name]["from"])
        if legacy:
            old = split(value)[0]
            if current.get(EXCLUSIVE[old]) != (old, "NONE") or plan[name] in current.values():
                continue
        if name in plan and (legacy or split(value) == defaults.get(name)) and plan[name] != split(value):
            key, mod = plan[name]
            lines[i] = f"key_{name}:{key}" + ("" if mod == "NONE" else f":{mod}")
            moved += 1
    backup = f"{opts}.{time.strftime('%Y%m%d-%H%M%S')}.bak"
    shutil.copy2(opts, backup)
    with open(opts, "w") as f:
        f.write("\n".join(lines))
    print(f"{moved} bindings moved to the pack's plan; your own keys kept; old file at {backup}")


def main():
    parser = argparse.ArgumentParser(description="Generate or check the pack's contextual keys.", allow_abbrev=False)
    modes = parser.add_mutually_exclusive_group()
    modes.add_argument("--check", action="store_true", help="verify the shipped plan without writing")
    modes.add_argument("--check-live", metavar="TSV", help="audit current assignments without writing")
    modes.add_argument("--report", metavar="TSV", help="refresh recorded contexts and generate defaults")
    modes.add_argument("--apply", metavar="INSTANCE", help="back up and migrate an older instance")
    args = parser.parse_args()
    if args.check_live is not None:
        check_live(args.check_live, load_rules())
        return
    if args.apply is not None:
        apply_to(args.apply)
        return
    if args.report is not None:
        refresh_from_report(args.report)
    binds, contexts, rules = load_defaults(), load_contexts(), load_rules()
    final, errors = check(binds, contexts, rules)
    for e in errors:
        print(e)
    if errors:
        sys.exit(1)
    ruled = sum(1 for n in binds if rule_for(n, rules)[1] > 0)
    print(f"{len(binds)} bindings: {ruled} contextual, {len(REMAP)} moved, no clashes outside the shared keys")
    expected = render(final)
    if args.check:
        if not os.path.isfile(OUT):
            sys.exit("Missing defaultoptions/keybindings.txt")
        with open(OUT) as f:
            if f.read() != expected:
                sys.exit("Stale defaultoptions/keybindings.txt. Regenerate with pack/tools/keybinds/keybinds.py")
        return
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w") as f:
        f.write(expected)
    print(f"wrote {os.path.relpath(OUT, ROOT)}")


if __name__ == "__main__":
    main()
