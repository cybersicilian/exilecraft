"""The plain-text changelog shared by the launcher, annotated tags and player site."""
import json
from pathlib import Path
import re

# See noteGroups and notes in releases.mjs. The four-item Nightly .2 is a flat list.
TOPIC = re.compile(r"([^—\n]{1,40}) — (\S.*)")
NOTICE = "Before you play"
INTERNAL = re.compile(
    r"^(?:pack published|restored this release|first release on this channel|"
    r"the client files are unchanged|(?:added|updated|removed) [\d,]+ "
    r"(?:mods?|(?:resource|shader) packs?|(?:[a-z ]+ )?files?))\b"
    r"|\b[\d,]+ pack files?\b|(?<!\w)#\d+\b|https?://github\.com/|\bh-[0-9a-f]{6}\b",
    re.IGNORECASE,
)


def check_notes(items):
    """Check structure before public tagging. Player value and accuracy still need review."""
    if not isinstance(items, (list, tuple)) or not 1 <= len(items) <= 20:
        raise ValueError("Supply 1–20 player-facing changelog items")
    previous = None
    topics = set()
    seen = set()
    for index, item in enumerate(items):
        where = f"Changelog item {index + 1}"
        if (not isinstance(item, str) or not item or item != item.strip()
                or not item.isprintable() or len(item.encode("utf-16-le")) > 2000):
            raise ValueError(f"{where}: write a single line of up to 1,000 characters")
        match = TOPIC.fullmatch(item)
        topic, body = match.groups() if match else ("", item)
        if ((not topic and ("—" in item or len(items) > 4))
                or topic != topic.strip() or (topic and not any(c.isalnum() for c in topic))):
            raise ValueError(f"{where}: use a short heading followed by ‘ — ’ and the note")
        if previous is not None and bool(previous) != bool(topic):
            raise ValueError(f"{where}: use topics consistently throughout this release")
        if ((topic.casefold() == NOTICE.casefold() and (topic != NOTICE or (index and previous != NOTICE)))
                or re.match(r"Before you play\s*[:–-]", body, re.IGNORECASE)):
            raise ValueError(f"{where}: put ‘Before you play — ’ instructions first")
        if topic != previous and topic.casefold() in topics:
            raise ValueError(f"{where}: keep all ‘{topic}’ notes together with the same spelling")
        if INTERNAL.search(body) or INTERNAL.search(topic):
            raise ValueError(f"{where}: describe the change for players without internal references or file counts")
        if not body.endswith((".", "!", "?", ".”", "!”", "?”")) or not any(c.isalnum() for c in body):
            raise ValueError(f"{where}: write a complete sentence with final punctuation")
        if body.casefold() in seen:
            raise ValueError(f"{where}: remove the duplicate note")
        seen.add(body.casefold())
        topics.add(topic.casefold())
        previous = topic


def offline_history(history):
    """Undated pack notes can be selected by the publisher, but aren't shipped offline."""
    published = []
    for entry in history["entries"]:
        try:
            check_notes(entry["items"])
        except ValueError as error:
            raise ValueError(f"{entry['name']}: {error}") from error
        if entry.get("date"):
            published.append(entry)
        elif not entry.get("versionId") or entry.get("manifest") or entry.get("archive"):
            raise ValueError(f"{entry['name']}: add the release date")
    return {**history, "entries": published}


if __name__ == "__main__":
    history = json.loads((Path(__file__).resolve().parents[1] / "changes.json").read_text())
    dated = offline_history(history)["entries"]
    print(f"Checked {len(history['entries'])} releases, {len(dated)} dated for the launcher")
