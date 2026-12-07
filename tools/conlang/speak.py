"""The register hook: English to the language and back for a speaker and a listener (#2154, #2176).

    import speak
    speak.say(spec, "You saw the hall.", speaker="beggar", listener="king")   # -> (line, level)
    speak.read(spec, line)                                                     # -> (English, level)

Both directions take an optional register, given as the speaker's and the listener's class. A spec with a culture
section (spec.extra["culture"], from a list's [culture] blocks or a bundle) goes through the culture's Tongue: its
level for that pair swaps pronouns and words, adds the polite, honorific or humble ending, a particle and a title,
and a known saying is its native line. A spec with no culture, or a call with no speaker and listener, is the plain
network: the hook changes nothing. The register rules themselves are the culture lane's (culture/register.py)."""
from __future__ import annotations

_tongues: dict[int, tuple[object, object]] = {}


def _tongue(spec):
    """The culture's Tongue for this spec object, or None when it has no culture section."""
    if not spec.extra.get("culture"):
        return None
    hit = _tongues.get(id(spec))
    if hit and hit[0] is spec:
        return hit[1]
    from culture import Tongue
    t = Tongue.of(spec)
    _tongues.clear()
    _tongues[id(spec)] = (spec, t)
    return t


def say(spec, english: str, speaker: str = "", listener: str = "", gloss: bool = False) -> tuple[str, str]:
    """(the line, the register level used, "" for none). No culture or no pair: the plain forward network."""
    t = _tongue(spec)
    if t is not None:
        return t.say(english, speaker, listener, gloss)
    from sections.translator import network
    from translator import translate
    return translate(*network(spec, "forward"), english, gloss), ""


def read(spec, native: str) -> tuple[str, str]:
    """(the English, the register level the line was said in, "" for none). A known saying reads as its meaning."""
    t = _tongue(spec)
    if t is not None:
        r = t.read(native)
        return (r["meaning"] if "saying" in r else r["english"]), r["level"]
    from reverse import english
    from sections.translator import network
    return english(*network(spec, "back"), native), ""
