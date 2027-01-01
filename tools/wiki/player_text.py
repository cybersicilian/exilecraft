"""Public text from fields shared with the internal progression reference."""
import re

# Only remove unambiguous citation groups. If an editorial note is mixed
# with the rule, leave the whole optional field to the reference build.
_CITATION = re.compile(
    r"\s*\((?:(?:[A-Z][a-z]+,? )?(?:\d{4}-\d{2}-\d{2}|\d{1,2} [A-Z][a-z]+ \d{4})|#\d+)"
    r"(?:, #\d+)*\)")
_EDITORIAL = re.compile(
    r"\b(?:Ian|TODO|TBD|planned|proposed|deferred|pending|unimplemented|unreleased|placeholder|"
    r"still to come|not in the pack yet|until it is built|stand-in biomes|design (?:call|doc|document)|working name|first draft|not yet|coming soon|we (?:plan|want|will))\b"
    r"|#\d{2,}\b|\b20\d{2}-\d{2}-\d{2}\b|\b\d{1,2} [A-Z][a-z]+ 20\d{2}\b|\bdocs/", re.I)


def gameplay_text(value: str) -> str:
    text = _CITATION.sub("", value).strip()
    text = re.sub(r"\s*\((?:was|formerly|previously) [^()]*\)", "", text, flags=re.I)
    return "" if _EDITORIAL.search(text) else text

# A translated string may expect a value supplied only at runtime.
_FORMAT = re.compile(r"%(?:\d+\$)?(?:\.\d+)?[sdf]|\{\d+\}")
_BOOK_TAG = re.compile(r"\[/?(?:color(?:=\w+)?|br|b|i)\]", re.I)


# Retired devices are lookup anchors. Describe the job the current item performs.
_LOOKUPS = {
    "minecraft:observer": "Detect a Change",
    "minecraft:comparator": "Check a Storage Level",
    "minecraft:repeater": "Send Regular Pulses",
    "create:pulse_extender": "Time a Pulse",
    "create:pulse_repeater": "Repeat a Pulse",
    "create:pulse_timer": "Set a Pulse Interval",
    "create_connected:sequenced_pulse_generator": "Generate a Pulse Train",
}


def lookup_label(rid: str, title: str) -> str:
    return _LOOKUPS.get(rid) or player_title(title)


def player_line(value: str) -> str:
    """Keep complete tooltip lines, without book formatting or empty value labels."""
    line = _BOOK_TAG.sub(" ", value).strip()
    if _FORMAT.search(line) or line.endswith(":") or re.fullmatch(r"[A-Z]+(?:_[A-Z]+)+", line):
        return ""
    line = " ".join(line.split())
    # Translate imported tips before automatic item links split a signal phrase
    # into a mineral link and a separate word. Only the two Create dials expose
    # these readings to Signal Wire (exile_core:signal_dials).
    if re.search(r"\bcomparators?\b", line, re.I) and not re.search(r"\bcomparator signals?\b", line, re.I):
        if re.search(r"\b(?:speedometer|stressometer)\b", line, re.I):
            return "Set the Signal Wire socket against the gauge to Extract to read its level."
        return ""
    if "Train Track" in line:
        line = line.replace("place the Observer nearby", "place the Train Observer nearby")
    line = re.sub(r"\bcinnabar (?=signals?\b|power\b|pulses?\b)", lambda m: "Redstone " if m[0][0].isupper() else "redstone ", line, flags=re.I)
    if "redstone" in line.lower() or "comparator" in line.lower():
        from power_terms import prose
        line = prose(line)
    return line


def player_title(value: str) -> str:
    """Label a family of items when the exact variant is known only in game."""
    value = re.sub(r"\s*\([^()]*docs/[^()]*\)", "", value)
    value = re.sub(r"\s+stand-in$", "", value)
    if _FORMAT.search(value):
        value = _FORMAT.sub("", value).replace("[]", "").strip(" :–-")
        value = re.sub(r" of the$", "", value)
    if "_" in value:
        value = re.sub(r"\s*\([a-z_]+(?:, [a-z_]+)+\)$", "", value)
        value = value.replace("_", " ").title()
    return value or "Item"
