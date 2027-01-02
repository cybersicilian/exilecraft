"""Read launcher/build.py channels and install the dedicated side of a full export."""
from contextlib import contextmanager
from hashlib import file_digest
import json
from pathlib import Path
import re
import shutil
import stat
import subprocess
import tempfile
from urllib.parse import urlsplit, urljoin
from urllib.request import build_opener, HTTPRedirectHandler, Request
from zipfile import ZipFile

NAMES = {"Exilecraft", "Exilecraft • Private Alpha"}
PACKS = {"exile-ores", "exile-progression", "exile-tags", "exile-world"}
# Four core packs are mandatory even for legacy exports. The House first ships separately in .10.
CITY_PACK = "house-of-boul"
MANAGED_PACKS = PACKS | {CITY_PACK}
MC, NEO = "1.21.1", "21.1.267"
INSTALLER = "25bbe66e82205abeccdfd23bdac61e6a8e9ff1333885f3c9f31d392a5ec97e60"
ARGS = f"libraries/net/neoforged/neoforge/{NEO}/unix_args.txt"
MIB = 1 << 20
CONFIG = {"config", "defaultconfigs"}
CONTENT = {"mods", "moonlight-global-datapacks", "dynamic-data-pack-cache"}
SKIP = {"resourcepacks", "shaderpacks"}


class Direct(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None  # Never forward channel authorization to another URL.


def digest(path, algorithm="sha256"):
    with path.open("rb") as stream:
        return file_digest(stream, algorithm).hexdigest()


@contextmanager
def source(url, token=None):
    parsed = urlsplit(url)
    if parsed.scheme == "gs":
        # Linux GCE images can use gcloud with the VM's read-only identity.
        if token or not re.fullmatch(r"gs://[a-z0-9][a-z0-9._-]+/[A-Za-z0-9_./-]+", url):
            raise ValueError("Use a plain gs:// object path and VM identity")
        with subprocess.Popen(["timeout", "1200", "gcloud", "storage", "cat", url, "--quiet"],
                              stdin=subprocess.DEVNULL, stdout=subprocess.PIPE) as proc:
            try:
                yield proc.stdout
            finally:
                proc.stdout.close()
            if proc.wait():
                raise OSError("Failed to read private Cloud Storage object")
        return
    if not parsed.scheme and Path(url).is_absolute():
        with open(url, "rb") as stream:
            yield stream
        return
    if (parsed.scheme != "https" or not parsed.hostname or parsed.username is not None
            or parsed.query or parsed.fragment or "\\" in url):
        raise ValueError("Use an absolute path or a private HTTPS URL without credentials or query")
    headers = {"User-Agent": "Exilecraft-Server/1", "Cache-Control": "no-cache"}
    if token:
        headers["Authorization"] = "Bearer " + Path(token).read_text().strip()
    with build_opener(Direct).open(Request(url, headers=headers), timeout=60) as stream:
        if stream.status != 200:
            raise ValueError("Unexpected response")
        yield stream


def transfer(stream, target, limit):
    with target.open("xb") as out:
        while chunk := stream.read(MIB):
            limit -= len(chunk)
            if limit < 0:
                raise ValueError("Download exceeds limit")
            out.write(chunk)


def channel(feed, token=None):
    with source(feed, token) as stream:
        raw = stream.read(65537)
    if len(raw) > 65536:
        raise ValueError("Oversize release.json")
    data = json.loads(raw)
    name, sha = data["file"], data["sha256"]
    if (not re.fullmatch(r"[A-Za-z0-9_-][A-Za-z0-9_.-]*\.mrpack", name)
            or not re.fullmatch("[a-f0-9]{64}", sha)):
        raise ValueError("Invalid release pointer")
    if feed.startswith("gs://"):
        return sha, feed.rsplit("/", 1)[0] + "/" + name
    return sha, urljoin(feed, name) if feed.startswith("https://") else str(Path(feed).with_name(name))


def dependency(item, target, reuse):
    size, sha = item["fileSize"], item["hashes"]["sha512"]
    if not re.fullmatch("[0-9a-f]{128}", sha):
        raise ValueError("Missing SHA-512")
    old = reuse / item["path"] if reuse else None
    if old and old.is_file() and not old.is_symlink() and old.stat().st_size == size:
        shutil.copyfile(old, target)
        if digest(target, "sha512") == sha:
            return
        target.unlink()
    url = next((u for u in item["downloads"] if urlsplit(u).netloc == "cdn.modrinth.com"
                and u.startswith("https://cdn.modrinth.com/")), None)
    if not url:
        raise ValueError("Missing Modrinth URL for " + item["path"])
    with source(url) as stream:
        transfer(stream, target, size)
    if target.stat().st_size != size or digest(target, "sha512") != sha:
        raise ValueError("Bad dependency " + item["path"])


def plan(archive):
    info = archive.getinfo("modrinth.index.json")
    if info.file_size > 16 * MIB or archive.namelist().count(info.filename) != 1:
        raise ValueError("Invalid pack index")
    index = json.loads(archive.read(info))
    if (index["name"] not in NAMES or (index["game"], index["formatVersion"]) != ("minecraft", 1)
            or index["dependencies"] != {"minecraft": MC, "neoforge": NEO}):
        raise ValueError(f"Expected Exilecraft {MC} / NeoForge {NEO}")
    outputs = {}
    remaining = 8192 * MIB

    def add(path, size, entry, seen):
        nonlocal remaining
        parts = path.split("/")
        if (any(not p.strip() or p.endswith((" ", ".")) or ":" in p or "\\" in p or "\0" in p
                for p in parts) or path in seen):
            raise ValueError("Unsafe or duplicate path " + repr(path))
        seen.add(path)
        if parts[0] in SKIP or path == "server.properties":
            return  # Never import a publisher's bind address or world settings.
        if not ((len(parts) > 1 and parts[0] in CONFIG | CONTENT)
                or (path == "observable_announce" and size == 0)):
            raise ValueError("Unsupported path " + repr(path))
        remaining -= size
        if not 0 <= size <= 1024 * MIB or remaining < 0 or len(outputs) >= 100000:
            raise ValueError("Pack exceeds limits")
        outputs[path] = entry

    seen = set()
    for item in index["files"]:
        side = item.get("env", {}).get("server", "required")
        if side in ("optional", "unsupported"):
            continue
        if side != "required":
            raise ValueError("Invalid server side")
        add(item["path"], item["fileSize"], item, seen)
    for prefix in ("overrides/", "server-overrides/"):
        seen = set()
        for entry in archive.infolist():
            if entry.is_dir() or not entry.filename.startswith(prefix):
                continue
            if stat.S_ISLNK(entry.external_attr >> 16):
                raise ValueError("Linked override")
            add(entry.filename[len(prefix):], entry.file_size, entry, seen)
    for required in ("mods/exile_core.jar", "mods/exile_writer.jar"):
        if required not in outputs or isinstance(outputs[required], dict) or not outputs[required].file_size:
            raise ValueError("Incomplete dedicated export, missing " + required)
    for name in PACKS:
        if f"moonlight-global-datapacks/{name}/pack.mcmeta" not in outputs:
            raise ValueError("Missing data pack " + name)
    prefix = "moonlight-global-datapacks/"
    folders = {path.removeprefix(prefix).split("/")[0] for path in outputs if path.startswith(prefix)}
    if folders - MANAGED_PACKS:
        raise ValueError("Unknown data pack layout")
    if re.fullmatch(r"0\.1\.0-alpha\.[0-9]{8}\.10", index.get("versionId", "")) and CITY_PACK not in folders:
        raise ValueError("Nightly .10 requires the House of Boul data pack")
    if CITY_PACK in folders:
        def city_json(name):
            entry = outputs.get(prefix + CITY_PACK + "/" + name)
            if entry is None or isinstance(entry, dict) or not 0 < entry.file_size <= 65536:
                raise ValueError("Missing or invalid House data pack file " + name)
            return json.loads(archive.read(entry))
        meta = city_json("pack.mcmeta")
        pack = meta.get("pack") if isinstance(meta, dict) else None
        if not isinstance(pack, dict) or pack.get("pack_format") != 48 or city_json("data/exile_legends/house/city.json") != {}:
            raise ValueError("Invalid House data pack")
    return outputs


def unpack(pointer, target, reuse=None, token=None):
    sha, url = pointer
    target.mkdir()
    with tempfile.TemporaryDirectory(dir=target.parent) as tmp:
        pack = Path(tmp) / "release.mrpack"
        with source(url, token) as stream:
            transfer(stream, pack, 4096 * MIB)
        if digest(pack) != sha:
            raise ValueError("Pack SHA-256 mismatch")
        with ZipFile(pack) as archive:
            outputs = plan(archive)
            for name, entry in outputs.items():
                path = target / name
                path.parent.mkdir(parents=True, exist_ok=True)
                if isinstance(entry, dict):
                    dependency(entry, path, reuse)
                else:
                    with archive.open(entry) as stream:
                        transfer(stream, path, entry.file_size)
    # Match pack/tools/boot-test.sh and the private server ZIP on a dedicated host.
    packs = target / "moonlight-global-datapacks"
    (target / "world").mkdir()
    packs.rename(target / "world/datapacks")
    defaults = {name: digest(target / name) for name in outputs if name.split("/")[0] in CONFIG}
    (target / ".defaults.json").write_text(json.dumps(defaults))
    print(f"Verified {sha[:12]} · {len(list((target/'mods').glob('*.jar')))} server mods", flush=True)


def loader(root):
    """Install once in isolation. The operator owns this cache, never the release."""
    cached = root / "loader"
    if not cached.exists():
        with tempfile.TemporaryDirectory(dir=root) as tmp:
            dest = Path(tmp)
            jar = dest / "installer.jar"
            with source(f"https://maven.neoforged.net/releases/net/neoforged/neoforge/{NEO}/"
                        f"neoforge-{NEO}-installer.jar") as stream:
                transfer(stream, jar, 64 * MIB)
            if digest(jar) != INSTALLER:
                raise ValueError("NeoForge checksum mismatch")
            subprocess.run(["java", "-jar", str(jar), "--install-server", "."], cwd=dest,
                           timeout=1200, check=True)
            if not (dest / ARGS).is_file():
                raise ValueError("Incomplete NeoForge install")
            prepared = dest / "ready"
            prepared.mkdir()
            (dest / "libraries").rename(prepared / "libraries")
            prepared.rename(cached)
    if not (cached / ARGS).is_file():
        raise ValueError("Repair the loader cache")
    return cached


def manifest(pack):
    with ZipFile(pack) as archive:
        plan(archive)
        label = json.loads(archive.read("modrinth.index.json"))["versionId"]
    sha = digest(pack)
    # The standalone SSH receiver is deployed without the launcher modules.
    # Pin the exact archive only after the same reviewed #3889 evidence as the publisher.
    approved_chemistry = frozenset()
    if re.fullmatch(r"(?:0\.10\.2|0\.1\.0-alpha\.[0-9]{8}\.10\.2)(?:[-.].*)?", label) and sha not in approved_chemistry:
        raise ValueError("0.10.2 blocked by #3889: no matching quantitative chemistry approval")
    return dict(release=label, file=f"Exilecraft-{sha[:12]}.mrpack", sha256=sha)


def receive(stream, expected, directory):
    """Receive one approved export via SSH. Only the uploader can write this mirror."""
    if not re.fullmatch("[a-f0-9]{64}", expected):
        raise ValueError("Expected a lowercase SHA-256")
    # Stay on the mirror filesystem. Its setgid directory supplies the reader group.
    with tempfile.TemporaryDirectory(dir=directory) as tmp:
        pack = Path(tmp) / "incoming.mrpack"
        transfer(stream, pack, 4096 * MIB)
        if digest(pack) != expected:
            raise ValueError("Incomplete upload or SHA-256 mismatch")
        data = manifest(pack)
        target = directory / data["file"]
        pack.chmod(0o640)
        try:
            target.hardlink_to(pack)
        except FileExistsError:
            if target.is_symlink() or digest(target) != expected:
                raise ValueError("Immutable release name already in use") from None
        pointer = Path(tmp) / "release.json"
        pointer.write_text(json.dumps(data) + "\n")
        pointer.chmod(0o640)
        pointer.replace(directory / "release.json")
        return data
