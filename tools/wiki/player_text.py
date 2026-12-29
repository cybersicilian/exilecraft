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


def player_line(value: str) -> str:
    """Keep complete tooltip lines, without book formatting or empty value labels."""
    line = _BOOK_TAG.sub(" ", value).strip()
    if _FORMAT.search(line) or line.endswith(":") or re.fullmatch(r"[A-Z]+(?:_[A-Z]+)+", line):
        return ""
    return " ".join(line.split())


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
