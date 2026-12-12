#!/usr/bin/env python3
"""Audit: no on-screen or chat text from our mods' Java, outside an explicit allow-list (#518, #665).

Ian's rule (docs/feedback.md): feedback is diegetic. The client drops every action-bar message (Exile Core's
mixin/ActionBarMixin), so a `displayClientMessage(..., true)` in our code is a message nobody sees; it belongs to the
Cue kit (exile_core/cue/Cue.java) instead. Title cards are out too (#247), and so is game information sent to a
player's chat with `sendSystemMessage` (#665): commands answer through their CommandSourceStack. This check reads the Java sources of
mods/exile-* and fails on any call below in a file the allow-list does not name, and on allow-list entries that no
longer match anything (so the list only shrinks). A method of ours that makes such a call is a wrapper (a bench's
`say`, say): calling it from another file (`Bench.say(...)`, or a bare `say(...)` in a class that extends Bench) counts
as a call too, wrappers of wrappers included, so allow-listing a helper never hides its callers. Test sources (src/test,
*GameTest.java) are not read: they put nothing in front of a player.

Run: python3 tools/pack-audit/action_bar.py   (exit 1 lists the offenders)
     python3 tools/pack-audit/action_bar.py --third-party   (lists pack mods whose jars send such text, #245)
"""
import fnmatch
import io
import pathlib
import re
import sys
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[2]
GRADLE_CACHE = pathlib.Path.home() / ".gradle/caches/modules-2/files-2.1"

# What puts words on the HUD: the action bar (from the server or the client) and title cards.
NAMES = ("displayClientMessage|setOverlayMessage|setActionBarText|ClientboundSetActionBarTextPacket"
         "|ClientboundSetTitleTextPacket|ClientboundSetSubtitleTextPacket")
# Chat to a player: only a call counts (a test player's override declares it); jars are not scanned for it (every mod
# that has a command names it).
CHAT = r"\.\s*sendSystemMessage\s*\("
CALLS = re.compile(rf"\b({NAMES})\b|{CHAT}")
NEEDLES = re.compile(NAMES.encode())

# Files allowed to name a call above, each with its reason. Globs are relative to the repository root.
ALLOWED = {
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/mixin/ActionBarMixin.java":
        "the ban itself: drops every overlay message on the client and logs its key",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/mixin/compat/firstaid/client/LoginTipMixin.java":
        "names the call as its injection target, to cancel First Aid's login chat line (#1808)",
    "mods/exile-lens/src/main/java/com/cybersicilian/exile_lens/LensClient.java":
        "Exile Lens is a dev capture tool; a chat line (overlay false) for a missing tour (docs/feedback.md)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/trial/FightLog.java":
        "Boss trials are an operator tool (/exile trial, docs/bosses/trials.md): the chat line a recording tester asked "
        "for, with a link to the fight file it wrote; nothing a player meets in play (#518)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/trial/TrialNet.java":
        "Boss trials are an operator tool (/exile trial, docs/bosses/trials.md): a boss call's answer as the screen closes; nothing a player meets in play (#518)",
    "mods/exile-legends/src/main/java/com/cybersicilian/exile_legends/family/FamilyHooks.java":
        "the ring offer between two players stays in chat until it has a diegetic form (#3397)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/skills/StarPerks.java":
        "the Lunar Calendar perk's daily date stays in chat until it has a diegetic form (#3397)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/skills/AffinityPerks.java":
        "Read It's spell name waits for a diegetic form (#3397)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/skills/SongPerks.java":
        "Musicianship's note name waits for a diegetic form (#3397)",
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/world/capture/CaptureBlock.java":
        "the site survey's rate line waits for a Cue.glance (#3397)",
    "mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/boss/cannon/CannonChargers.java":
        "the cannon's lines (bosses thread) wait for their cues (#3397)",
    "mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/boss/cannon/CannonFrameBlock.java":
        "calls CannonChargers.tell (#3397)",
    "mods/exile-frontier/src/main/java/com/cybersicilian/exile_frontier/boss/cannon/CannonShot.java":
        "calls CannonChargers.tell (#3397)",
}


def sources(root=ROOT):
    """Our mods' player-facing Java files, as paths relative to root (parts of root itself, such as .claude, never
    matter). Tests are left out: unit tests (src/test) and GameTests (*GameTest.java) show nothing to a player, and a
    GameTest that drives a wrapper would otherwise count as a caller of it (#1300)."""
    for path in sorted((root / "mods").glob("exile-*/src/*/java/**/*.java")):
        rel = path.relative_to(root)
        if rel.parts[3] != "test" and not rel.name.endswith("GameTest.java"):
            yield rel


# A method declaration, up to its body's brace: modifiers, a return type, the name, an opening parenthesis, and no
# assignment or semicolon (a statement).
DECL = re.compile(r"^\s*((?:(?:public|protected|private|static|final|synchronized|abstract|default)\s+)*)"
                  r"(?:<[^>]+>\s+)?\w[\w.<>\[\]?, ]*?\s+(\w+)\s*\([^=;]*$")
NOT_TYPES = {"return", "new", "throw", "else", "if", "for", "while", "switch", "catch", "case", "do", "try", "yield"}


def declares(code):
    """(method name, private?) when this line declares a method, else None."""
    d = DECL.match(code.split("{", 1)[0])
    return (d.group(2), "private" in d.group(1).split()) if d and code.split()[0] not in NOT_TYPES else None


def code_lines(path):
    """(line number, code without a trailing // comment, raw line) for each line that is not a comment."""
    for n, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        code = line.split("//", 1)[0]
        if not code.lstrip().startswith(("*", "/*", "import ")):
            yield n, code, line


def method_of(lines, n):
    """The method whose declaration last precedes line n, as (name, private?), or None."""
    return next((d for m, code, _ in reversed(lines) if m <= n and (d := declares(code))), None)


def hits(root=ROOT):
    """Every call above, direct or through one of our wrappers: (relative path, line number, line)."""
    files = {rel: list(code_lines(root / rel)) for rel in sources(root)}
    found = {}

    def scan(match):
        """Records each new matching line; returns the non-private methods those lines sit in (new wrappers)."""
        out = set()
        for rel, lines in files.items():
            for n, code, line in lines:
                if (rel, n) not in found and match(rel, code):
                    found[(rel, n)] = line.strip()
                    m = method_of(lines, n)
                    if m and not m[1]:
                        out.add((rel.stem, m[0]))
        return out

    wrappers, new = set(), scan(lambda rel, code: CALLS.search(code))
    while new - wrappers:
        new -= wrappers
        wrappers |= new
        new = scan(callers(new, files))
    return sorted((rel.as_posix(), n, line) for (rel, n), line in found.items())


def callers(wrappers, files):
    """A test for a line in another file that calls one of these wrappers: Class.method(...) anywhere, or a bare
    method(...) in a class that extends Class. Declarations (an override) are not calls."""
    owners = {c for c, _ in wrappers}
    qualified = re.compile("|".join(rf"\b{c}\s*\.\s*{m}\s*\(" for c, m in wrappers))
    parents = {rel: {c for c in owners if re.search(rf"\bextends\s+{c}\b", "\n".join(x[1] for x in lines))}
               for rel, lines in files.items()}

    def match(rel, code):
        if rel.stem in owners or declares(code):
            return False
        if qualified.search(code):
            return True
        return any(re.search(rf"(?<![.\w]){m}\s*\(", code) for c, m in wrappers if c in parents[rel])
    return match


def allowed(path, allow=ALLOWED):
    return next((g for g in allow if fnmatch.fnmatch(path, g)), None)


def audit(root=ROOT, allow=ALLOWED):
    """(offending hits, allow-list globs that matched nothing)."""
    found = hits(root)
    bad = [h for h in found if allowed(h[0], allow) is None]
    used = {allowed(h[0], allow) for h in found}
    stale = sorted(g for g in allow if g not in used)
    return bad, stale


def jar_hits(data):
    """Classes in a jar's bytes (and its jar-in-jar libraries) that name an on-screen text call."""
    out = []
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for name in z.namelist():
            if name.endswith(".class") and NEEDLES.search(z.read(name)):
                out.append(name[:-6].replace("/", "."))
            elif name.startswith("META-INF/jarjar/") and name.endswith(".jar"):
                out += jar_hits(z.read(name))
    return out


def cached_jar(meta, cache):
    """The Gradle cache's copy of the exact file a packwiz entry names: Modrinth's maven.modrinth/<mod-id>/<version>,
    CurseForge's curse.maven/<slug>-<project-id>/<file-id> (the versions our mods' builds fetched), else None."""
    text = meta.read_text(encoding="utf-8")
    field = lambda k: (re.search(rf'^{k}\s*=\s*"?([^"\n]+)"?', text, re.M) or [None, None])[1]
    if field("mod-id") and field("version"):
        dirs = [cache / "maven.modrinth" / field("mod-id") / field("version")]
    elif field("project-id") and field("file-id"):
        dirs = [d / field("file-id") for d in (cache / "curse.maven").glob(f"*-{field('project-id')}")]
    else:
        return None
    return next((j for d in dirs for j in d.glob("*/*.jar") if not j.name.endswith("-sources.jar")), None)


def third_party(root=ROOT, cache=GRADLE_CACHE):
    """Each pack mod (pack/mods/*.pw.toml): {name: classes that send action-bar or title text}, or None when its
    jar is not in the Gradle cache (only mods our builds run with are)."""
    out = {}
    for meta in sorted((root / "pack/mods").glob("*.pw.toml")):
        jar = cached_jar(meta, cache)
        out[meta.name[:-8]] = jar_hits(jar.read_bytes()) if jar else None
    return out


def report_third_party():
    """What the client's ActionBarMixin will drop from other mods (#245): a static list to check against play."""
    found = third_party()
    senders = {k: v for k, v in found.items() if v}
    for mod, classes in senders.items():
        print(f"{mod}: {len(classes)} class(es)")
        for c in classes:
            print(f"    {c}")
    missing = sorted(k for k, v in found.items() if v is None)
    print(f"{len(senders)} of {len(found) - len(missing)} cached pack mods send on-screen text; "
          f"{len(missing)} not in the Gradle cache, not scanned: {', '.join(missing)}")
    return 0


def main():
    if "--third-party" in sys.argv:
        return report_third_party()
    bad, stale = audit()
    for path, n, line in bad:
        print(f"{path}:{n}: {line}")
    if bad:
        print(f"{len(bad)} on-screen or chat text call(s) in our mods, direct or through a wrapper; use the Cue kit "
              f"(docs/feedback.md) or allow-list the file with a reason in tools/pack-audit/action_bar.py.")
    for g in stale:
        print(f"Stale allow-list entry (nothing matches it any more, remove it): {g}")
    if bad or stale:
        return 1
    print(f"No action-bar, title or chat text in our mods outside {len(ALLOWED)} allow-listed file group(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
