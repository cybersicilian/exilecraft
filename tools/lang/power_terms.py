"""Shared wording for client translations, manuals and the player wiki."""
import re

import physical_units

TERM = re.compile("redstone", re.I)
# Exile's mineral cabinet identifies the ore as cinnabar. Controls use a
# signal, while the compacted block is a cell. Match Create's _emphasis_ too.
PART = re.compile(
    r"[_\s-]+_?(?:acceptor|accumulator|activat|addon|api|array|automation|button|conduit|contraption|breaker|cable|card|"
    r"circuit|clock|coil|comparator|component|condition|connector|contact|control|converter|current|"
    r"detector|device|emitter|engineer|feedback|gate|illuminator|in[dp]|integration|interface|interval|"
    r"jack|lamp|lantern|level|light|link|lock|logic|magnet|mechan|mode|operat|output|override|"
    r"p2p|port|probe|programm|pulse|randomizer|ready|relay|repeater|requester|setting|"
    r"siren|source|state|switch|system|tick|thermostat|timer|torch|transmi|trigger|upgrade|wall torch|wir)", re.I)
CONTROL = re.compile(
    r"\b(?:activate|apply|applying|by|conducts?|configure|emit|for|from|give|gives|ignore|needs|on|"
    r"or|powers|receive|trigger|uses|seconds of|mechanisms and|remote|ins and outs of|requires?|send|sends|using|via|with|without) (?:an? )?[_]?$", re.I)
# Do not touch resource identifiers, book navigation, translation references,
# HTML tags or the destination half of a Markdown link.
REFERENCE = re.compile(
    r"\$\([^)]*\)|<[^>\n]*>|\]\([^)\n]*\)|`[^`\n]+`|(?:[\w.-]+:|[\w.-]+/)[\w./-]*redstone[\w./-]*"
    r'|[a-z_]+\.redstone[\w.]*', re.I)


NOT_SWITCH = r"(?!\s+(?:dust|ores?|torch|blocks?|lamp|comparator|repeater|links?|wires?|ingots?|alloy|crystals?)\b)"
# (pattern, replacement), in order; replacements are lower case and take the case of what they replace.
RULES = [
    (r"<power of (?:the |an? )?redstone signal>", "signal level"),
    (r"<block of redstone>", "cinnabar block"),
    (r"<redstone signals>", "signals"),
    (r"<redstone signal>", "signal"),
    (r"<redstone pulses>", "pulses"),
    (r"<redstone pulse>", "signal pulse"),
    (r"<redstone[- ](power|current)>", "signal"),
    (r"<redstone[- ]powered>", "signal-driven"),
    (r"<redstone[- ]control(led|lable)>", r"signal-control\1"),
    (r"<redstone sensitivity>", "signal control"),
    (r"<redstone[- ](control|input|output|i/o|io|mode|level|strength|state)>", r"signal \1"),
    (r"<(powered|triggered|disabled|enabled|activated|controlled|controllable|toggled|held|locked|stopped|paused|out) "
     r"(?:by|with|via) redstone>" + NOT_SWITCH, r"\1 by a signal"),
    (r"<(emits?|emitting|outputs?|outputting|receives?|receiving|provides?|providing|produces?) redstone>"
     + NOT_SWITCH, r"\1 a signal"),
    (r"<redstone (is ignored|to activate)>", r"signal \1"),
    (r"<comparator signals>", "output signals"),
    (r"<comparator signal>", "output signal"),
    (r"<signal strengths>", "signal levels"),
    (r"<signal strength>", "signal level"),
]
# `<` and `>` mark where a word starts and ends: at any non-letter, so Create's _underlined phrases_ match too.
RULES = [(re.compile(p.replace("<", r"(?<![A-Za-z])").replace(">", r"(?![A-Za-z])"), re.I), r) for p, r in RULES]
SMALL = {"a", "an", "of", "by", "the", "to"}


def _cased(src, new):
    """`new` in the case of `src`: UPPER, Title Case, Capitalised or as written."""
    if src.isupper() and len(src) > 1:
        return new.upper()
    words = re.findall(r"[A-Za-z]+", src)
    if len(words) > 1 and all(w[0].isupper() for w in words if w.lower() not in SMALL):
        return " ".join(w if w in SMALL else w[:1].upper() + w[1:] for w in new.split(" "))
    return new[:1].upper() + new[1:] if src[:1].isupper() else new


def needs_translation(text):
    lowered = text.lower()
    return ("redstone" in lowered or "signal strength" in lowered or "comparator signal" in lowered
            or physical_units.needs_translation(text))


def display(text, *, units=True):
    """Plain player-facing text, including strings derived from registry paths."""
    if not needs_translation(text):
        return text
    if units:
        text = physical_units.display(text)
    for pat, rep in RULES:
        text = pat.sub(lambda m: _cased(m.group(0), m.expand(rep)), text)
    text = re.sub("redstone_power", "signal_level", text, flags=re.I)
    text = re.sub("redstone-y", "automatic", text, flags=re.I)
    text = text.replace("Redstone and Display Links", "Signal Links and Display Links")
    text = text.replace("Signals & Redstone", "Signals & Power").replace("Redstone glyphs", "Power Source glyphs")
    text = text.replace("Redstone_ signal", "Control_ signal").replace("Redstone and Automation", "Signals and Automation")

    def replace(match):
        word = match[0]
        tail = text[match.end():].lower()
        if tail.startswith(" lamp"):
            name = "signal"
        elif tail.startswith((" ore", " dust", " block", " alloy", " golem", " cube", " root")):
            name = "cinnabar"
        elif PART.match(tail) or tail.startswith(("_relay", " io", " info", " tab", " changes")):
            name = "signal"
        elif text[:match.start()].endswith("Valve closed (") or CONTROL.search(text[:match.start()]) or tail.startswith(
                (" and automation", " paused", " power", ":", " signal", "§6 signal", " is on/off",
                 " toggles", " or a computer", " charge", "[#]() signal", " whisper", " to create")):
            name = "power"
        else:
            name = "cinnabar"
        return name.upper() if word.isupper() else name.capitalize() if word[0].isupper() else name

    return TERM.sub(replace, text)


def prose(text, *, units=True):
    """Rewrite the readable spans of book markup and lang values."""
    if not needs_translation(text):
        return text
    # The Engineering manual puts the link caption inside the tag.
    text = re.sub(r"(<link;[^;>]+;)([^;>]+)", lambda m: m[1] + display(m[2], units=units), text)
    return readable(text, lambda span: display(span, units=units))


def readable(text, transform):
    """Keep book navigation, code and markup intact when applying a prose rule."""
    out = []
    start = 0
    for match in REFERENCE.finditer(text):
        out.extend((transform(text[start:match.start()]), match[0]))
        start = match.end()
    return "".join(out) + transform(text[start:])


# Only display fields in JSON books. Icons, recipe IDs, anchors and page
# types share files with prose and must still resolve to their original IDs.
FIELD = re.compile(
    r'("(?:text|name|title|description|body|summary|tooltip|caption|subtitle|landing_text|'
    r'titulo|texto|resumen|[^"]+\.mdx)"\s*:\s*")((?:[^"\\]|\\.)*)"', re.I)


def book(path, text, rewrite):
    # Leave translated editions to the client display fallback instead of
    # inserting English prose into them. Keep the existing English fallback
    # paragraphs bundled under other locales by a few mods.
    if re.search(r"/_?(?!en_us/)[a-z]{2}_[a-z]{2}/", path) and not re.search(
            r"(?i)redstone (signal|power|control|pulse)|signal strength|activated (?:by|with) redstone", text):
        return text
    if "/pt_br/" in path:
        text = text.replace("ativado com redstone", "ativado com energia")
    if path.endswith(".json"):
        return FIELD.sub(lambda m: m[1] + rewrite(m[2]) + '"', text)
    return rewrite(text)
