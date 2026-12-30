"""Only a healthy, sealed generation can become the active game."""
import fcntl
import gzip
import json
import os
from pathlib import Path
import shutil
import stat
import tempfile

from release import CONFIG, CONTENT, MIB, MANAGED_PACKS, digest

DEFAULTS = """motd=Exilecraft | BC27 | Private\\nWe kept a lamp lit for you.
max-players=8
view-distance=8
simulation-distance=6
gamemode=survival
difficulty=normal
allow-flight=true
spawn-protection=0
"""
PROTECTED = """server-ip=127.0.0.1
server-port=25566
online-mode=true
white-list={allowlist}
enforce-whitelist={allowlist}
enable-rcon=false
enable-query=false
enable-command-block=false
level-name=world
"""
TUNNEL = "hostEnabled = false\ndialtoneHostEnabled = false\nuseWhiteList = true\n"
MANAGED = CONTENT | {"libraries", "logs", "crash-reports", ".defaults.json", "eula.txt",
                     "observable_announce", "server.jar"}


def privacy(game):
    props = game / "server.properties"
    raw = props.read_bytes() if props.exists() else DEFAULTS.encode()
    # Only an explicit service setting can admit every authenticated account.
    allowlist = "false" if os.environ.get("EXILECRAFT_ACCESS") == "authenticated" else "true"
    enforced = PROTECTED.format(allowlist=allowlist).encode()
    # Last assignment wins in java.util.Properties. A blank line ends any continuation.
    keys = tuple(key.split(b"=")[0] + b"=" for key in enforced.splitlines())
    keep = [line for line in raw.splitlines() if not line.startswith(keys)]
    props.write_bytes(b"\n".join(keep).rstrip(b"\n") + b"\n\n" + enforced)
    e4mc = game / "config/e4mc/e4mc.toml"
    e4mc.parent.mkdir(parents=True, exist_ok=True)
    e4mc.write_text(TUNNEL)
    if not (game / "whitelist.json").exists():
        (game / "whitelist.json").write_text("[]\n")


def files(game):
    # Refuse linked/device data before copying any old state into a new game.
    for base, dirs, names in os.walk(game, onerror=raise_error):
        if Path(base) == game:
            dirs[:] = [d for d in dirs if d not in MANAGED]
        if Path(base) == game / "world/datapacks":
            dirs[:] = [d for d in dirs if d not in MANAGED_PACKS]
        for name in dirs + names:
            path = Path(base) / name
            mode = path.lstat().st_mode
            if not stat.S_ISDIR(mode) and not stat.S_ISREG(mode):
                raise ValueError(f"Non-regular game data {path}")
        for name in names:
            path = Path(base) / name
            if path.relative_to(game).parts[0] not in MANAGED:
                yield path


def raise_error(error):
    raise error


def capacity(game, reserve=1024 * MIB):
    size = sum(path.stat().st_size + 4096 for path in files(game))
    if shutil.disk_usage(game).free < size + reserve:
        raise OSError("Insufficient room to copy the stopped game with 1 GiB spare")


def migrate(old, new):
    defaults = json.loads((old / ".defaults.json").read_text())
    for src in files(old):
        rel = src.relative_to(old)
        if rel.parts[0] in CONFIG and defaults.get(str(rel)) == digest(src):
            continue  # Publisher can replace or retire an unchanged default.
        dst = new / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(src, dst)
    _move_sim_home(old, new)


def _move_sim_home(old, new):
    """Only a sealed, single-writer promotion moves the original. Ordinary copies stay guarded."""
    target = new / "world/data/exile_core_sim.dat"
    if not target.is_file():
        return
    if (old.parent.parent != new.parent.parent or old.parent == new.parent
            or not all((game.parent / ".managed").is_file() for game in (old, new))):
        raise ValueError("Simulation migration requires sibling managed generations")

    # SimData.home is a TAG_String. Only change that exact old absolute path in the
    # candidate. Preserve the token, outbox, turn, unknown fields and rollback bytes.
    def field(game):
        path = str(game.resolve() / "world").encode("ascii")
        return b"\x08\x00\x04home" + len(path).to_bytes(2, "big") + path

    limit = 32 * MIB
    with gzip.open(target, "rb") as stream:
        raw = stream.read(limit + 1)
    source = field(old)
    if len(raw) > limit or not raw.startswith(b"\x0a") or raw.count(source) != 1:
        raise ValueError("Cannot confirm the previous simulation home")
    with gzip.open(target, "wb") as stream:
        stream.write(raw.replace(source, field(new), 1))


class Store:
    def __init__(self, root):
        self.root = root.resolve()
        self.path = self.root / "state.json"
        self.pause = self.root / "pause"

    def initialize(self):
        self.root.mkdir(parents=True, exist_ok=True)
        if any(self.root.iterdir()):
            raise ValueError("Initialize a new, empty directory")
        (self.root / "eula.txt").write_text("eula=false\n")
        self.save(dict(active=None, previous=None, rejected=[], history=[]))

    def lock(self):
        lock = (self.root / "lock").open("a")
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except OSError:
            lock.close()
            raise RuntimeError("Another supervisor or JVM still owns this directory") from None
        return lock

    def read(self):
        return json.loads(self.path.read_text())

    def save(self, data):
        pending = self.root / "state.next"
        with pending.open("w") as stream:
            json.dump(data, stream, indent=2)
            stream.flush()
            os.fsync(stream.fileno())
        pending.replace(self.path)
        fd = os.open(self.root, os.O_RDONLY)
        try:
            os.fsync(fd)
        finally:
            os.close(fd)

    def game(self, record):
        return self.root / record["folder"] / "game"

    def new(self, sha):
        folder = Path(tempfile.mkdtemp(prefix="generation-", dir=self.root))
        (folder / ".managed").touch()
        return dict(folder=folder.name, sha=sha)

    def eligible(self, sha):
        data = self.read()
        return not self.pause.exists() and sha not in data["history"] + data["rejected"]

    def promote(self, record):
        data = self.read()
        data["previous"], data["active"] = data["active"], record
        data["history"].append(record["sha"])
        self.save(data)

    def reject(self, record):
        data = self.read()
        data["rejected"].append(record["sha"])
        self.save(data)

    def rollback(self):
        data = self.read()
        if not data["previous"]:
            raise ValueError("No previous game")
        self.pause.touch()
        data["active"], data["previous"] = data["previous"], data["active"]
        self.save(data)

    def clean(self):
        data = self.read()
        keep = {r["folder"] for r in (data["active"], data["previous"]) if r}
        for path in self.root.glob("generation-*"):
            if path.name not in keep and (path / ".managed").is_file():
                shutil.rmtree(path)
