#!/usr/bin/env python3
"""Audit: no on-screen text from our mods' Java, outside an explicit allow-list (#518).

Ian's rule (docs/feedback.md): feedback is diegetic. The client drops every action-bar message (Exile Core's
mixin/ActionBarMixin), so a `displayClientMessage(..., true)` in our code is a message nobody sees; it belongs to the
Cue kit (exile_core/cue/Cue.java) instead. Title cards are out too (#247). This check reads the Java sources of
mods/exile-* and fails on any call below in a file the allow-list does not name, and on allow-list entries that no
longer match anything (so the list only shrinks).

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
CALLS = re.compile(rf"\b({NAMES})\b")
NEEDLES = re.compile(NAMES.encode())

# Files allowed to name a call above, each with its reason. Globs are relative to the repository root.
ALLOWED = {
    "mods/exile-core/src/main/java/com/cybersicilian/exile_core/mixin/ActionBarMixin.java":
        "the ban itself: drops every overlay message on the client and logs its key",
    "mods/exile-lens/src/main/java/com/cybersicilian/exile_lens/LensClient.java":
        "Exile Lens is a dev capture tool; a chat line (overlay false) for a missing tour (docs/feedback.md)",
}


def sources(root=ROOT):
    """Our mods' Java files, as paths relative to root (parts of root itself, such as .claude, never matter)."""
    for path in sorted((root / "mods").glob("exile-*/src/*/java/**/*.java")):
        yield path.relative_to(root)


def hits(root=ROOT):
    """Every call above: (relative path, line number, line)."""
    out = []
    for rel in sources(root):
        for n, line in enumerate((root / rel).read_text(encoding="utf-8").splitlines(), 1):
            code = line.split("//", 1)[0]
            if CALLS.search(code) and not code.lstrip().startswith(("*", "/*", "import ")):
                out.append((rel.as_posix(), n, line.strip()))
    return out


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
        print(f"{len(bad)} on-screen text call(s) in our mods; use the Cue kit (docs/feedback.md) or allow-list the "
              f"file with a reason in tools/pack-audit/action_bar.py.")
    for g in stale:
        print(f"Stale allow-list entry (nothing matches it any more, remove it): {g}")
    if bad or stale:
        return 1
    print(f"No action-bar or title text in our mods outside {len(ALLOWED)} allow-listed file group(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
