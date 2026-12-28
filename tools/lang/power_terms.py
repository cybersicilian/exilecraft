"""Shared wording for client translations, manuals and the player wiki."""
import re

TERM = re.compile("redstone", re.I)
# Exile's mineral cabinet identifies the ore as cinnabar. Controls use a
# signal, while the compacted block is a cell. Match Create's _emphasis_ too.
PART = re.compile(
    r"[_\s-]+_?(?:acceptor|accumulator|activat|addon|api|array|automation|button|conduit|contraption|breaker|cable|card|"
    r"circuit|clock|coil|comparator|component|connector|contact|control|converter|current|"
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
    r"\$\([^)]*\)|<[^>\n]*>|\]\([^)\n]*\)|(?:[\w.-]+:|[\w.-]+/)[\w./-]*redstone[\w./-]*"
    r'|[a-z_]+\.redstone[\w.]*', re.I)


def display(text):
    """Plain player-facing text, including strings derived from registry paths."""
    if not TERM.search(text):
        return text

    if text == "Redstone Wire":
        return "Cinnabar Wire"
    text = re.sub("redstone_power", "power_level", text, flags=re.I)
    text = re.sub("redstone-y", "automatic", text, flags=re.I)
    text = text.replace("Redstone and Display Links", "Signal Links and Display Links")
    text = text.replace("Signals & Redstone", "Signals & Power").replace("Redstone glyphs", "Power Source glyphs")
    text = text.replace("Redstone_ signal", "Power_ signal").replace("Redstone and Automation", "Power and Automation")

    def replace(match):
        word = match[0]
        tail = text[match.end():].lower()
        if tail.startswith(" lamp"):
            name = "test"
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


def prose(text):
    """Rewrite the readable spans of book markup and lang values."""
    if not TERM.search(text):
        return text
    # The Engineering manual puts the link caption inside the tag.
    text = re.sub(r"(<link;[^;>]+;)([^;>]+)", lambda m: m[1] + display(m[2]), text)
    out = []
    start = 0
    for match in REFERENCE.finditer(text):
        out.extend((display(text[start:match.start()]), match[0]))
        start = match.end()
    return "".join(out) + display(text[start:])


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
