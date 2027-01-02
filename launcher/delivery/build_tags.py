"""Bind an Exilecraft public release to one annotated, immutable GitHub tag."""
import re
import subprocess

from pack_version import pack_version, require_chemistry
from release_notes import check_notes

REMOTE = "https://github.com/cybersicilian/exilecraft.git"


def name(version, build=None):
    version = pack_version({"versionId": version})
    if build is None:
        return "modpack-v" + version
    if type(build) is not int or not 0 < build < 2**31:
        raise ValueError("Invalid launcher build")
    return f"launcher-v{version}-b{build}"


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def ensure_tag(version, archive, items, *, build=None, manifest=None, source=None):
    """Check a public tag, optionally creating it from an explicitly selected build commit."""
    tag = name(version, build)
    if build is None:
        require_chemistry(version, checksum=archive, manifest=manifest)
    # Both share and publish (including explicit --note overrides) pass here.
    # Existing tags can be checked without supplying new notes.
    if items:
        check_notes(items)
    ref = "refs/tags/" + tag
    if (build is None) != (manifest is not None):
        raise ValueError("Expected a pack manifest or a launcher build")
    hashes = {"Archive-SHA256": archive}
    if manifest is not None:
        hashes["Manifest-SHA256"] = manifest
    if not all(re.fullmatch("[a-f0-9]{64}", digest) for digest in hashes.values()):
        raise ValueError("Invalid release digest")
    if source and (not re.fullmatch("[0-9a-f]{40}", source) or git("cat-file", "-t", source) != "commit"):
        raise ValueError("Use the full SHA of the commit used for this build")
    remote = git("ls-remote", "--refs", REMOTE, ref)
    local = git("tag", "--list", tag)
    if not local and remote:
        git("fetch", "--no-tags", REMOTE, f"{ref}:{ref}")
    elif not local:
        if not source:
            raise ValueError(f"Missing {tag}. Supply --push-tag-from with the exact build commit.")
        if not items:
            raise ValueError("Supply player-facing notes for the new build tag")
        title = f"Launcher {version} · Build {build}" if build else "Modpack " + version
        notes = "\n".join("- " + item for item in items)
        receipt = "\n".join(f"{k}: {v}" for k, v in hashes.items())
        git("tag", "-a", tag, source, "-m", f"{title}\n\n{notes}\n\nSource: {source}\n{receipt}")
    if git("cat-file", "-t", ref) != "tag":
        raise ValueError(f"Expected an annotated build tag for {tag}")
    target = git("rev-parse", ref + "^{commit}")
    lines = git("for-each-ref", "--format=%(contents)", ref).splitlines()
    for key, value in {"Source": target, **hashes}.items():
        if [line for line in lines if line.startswith(key + ":")] != [f"{key}: {value}"]:
            raise ValueError(f"{tag} has a different {key}. Use a new version.")
    if source and source != target:
        raise ValueError(f"{tag} points to a different commit")
    oid = git("rev-parse", ref)
    if not remote and source:
        git("push", "--no-follow-tags", REMOTE, f"{oid}:{ref}")
        remote = git("ls-remote", "--refs", REMOTE, ref)
    if remote.split() != [oid, ref]:
        raise ValueError(f"Publish the exact {tag} tag on GitHub first")
    return tag
