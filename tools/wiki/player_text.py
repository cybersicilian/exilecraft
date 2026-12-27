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
