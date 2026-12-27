"""Version shared by local release feeds and private channel manifests."""
import re


def pack_version(index):
    version = index.get("versionId", "")
    if not isinstance(version, str) or len(version) > 64 or not re.fullmatch(
            r"[0-9]+\.[0-9]+\.[0-9]+(?:-[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?", version):
        raise ValueError("Set a numeric pack versionId, for example 0.1.0-alpha.1")
    return version
