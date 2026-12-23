"""Rotate only verified rollback archives belonging to successful installs.

Two per local calendar day, seven most recent install days. Create an adjacent
<archive>.keep file to pin a backup. Old-style and failed backups are unmanaged.
New success markers bind the archive name, identity and a verified digest. Only a
matching digest can establish continuity if the mounted device number changes.
"""
from contextlib import contextmanager
import datetime
import gzip
import hashlib
import zlib
import fcntl
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import tempfile

NAME = re.compile(r"mods-config-(\d{4}-\d\d-\d\d)-\d{6}-\d{6}\.tgz")


def _identity(s):
    if not stat.S_ISREG(s.st_mode) or s.st_nlink != 1 or s.st_uid != os.getuid():
        return None
    return f"{s.st_dev} {s.st_ino} {s.st_size} {s.st_mtime_ns}\n"


def identity(path):
    return _identity(path.lstat())


def _stamp(s):
    return _identity(s), s.st_ctime_ns


@contextmanager
def _checked(path, stamp):
    """Read a single ordinary file, checking its identity on both sides of the read."""
    if not stamp[0] or _stamp(path.lstat()) != stamp:
        raise ValueError("invalid snapshot")
    fd = os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK)
    with os.fdopen(fd, "rb") as stream:
        if _stamp(os.fstat(fd)) != stamp:
            raise ValueError("snapshot changed before read")
        yield stream
        if _stamp(os.fstat(fd)) != stamp or _stamp(path.lstat()) != stamp:
            raise ValueError("snapshot changed during read")


def _digest(path, stamp):
    with _checked(path, stamp) as stream:
        h = hashlib.sha256()
        while chunk := stream.read(1024 * 1024):
            h.update(chunk)
        return h.hexdigest()


def _marker(path, stamp, digest):
    return f"v2 {path.name} {stamp[0].strip()} {stamp[1]} {digest}\n"


def _read_marker(path, stamp, marker, tag):
    with _checked(marker, tag) as stream:
        record = stream.read(513)
    if len(record) > 512:
        raise ValueError("invalid marker")
    record = record.decode("ascii")
    if record == stamp[0]:
        return None, False  # legacy markers require an exact device and file identity
    fields = record.split()
    if len(fields) != 8 or fields[:2] != ["v2", path.name] or not fields[2].isdigit():
        raise ValueError("unverified marker")
    digest = fields[-1]
    if not re.fullmatch("[0-9a-f]{64}", digest):
        raise ValueError("invalid digest")
    expected = _marker(path, stamp, digest)
    device = stamp[0].split()[0]
    if record != expected.replace(f"v2 {path.name} {device} ", f"v2 {path.name} {fields[2]} ", 1):
        raise ValueError("file metadata changed")
    changed_device = fields[2] != device
    if changed_device and _digest(path, stamp) != digest:
        raise ValueError("archive changed")
    return digest, changed_device


def _verify_rotation(path, stamp, digest, verified):
    if digest is None:
        # The old success record has no digest. At least check the full gzip stream.
        with _checked(path, stamp) as stream, gzip.GzipFile(fileobj=stream) as gz:
            if not gz.read(1):
                raise ValueError("empty legacy backup")
            while gz.read(1024 * 1024):
                pass
    elif not verified and _digest(path, stamp) != digest:
        raise ValueError("archive differs from verified install")


def prune(folder, current):
    days = {}
    for path in sorted(folder.glob("mods-config-*.tgz"), reverse=True):
        match = NAME.fullmatch(path.name)
        marker = path.with_suffix(".ok")
        if not match or not os.path.lexists(marker):
            continue
        try:
            stamp = _stamp(path.lstat())
            tag = _stamp(marker.lstat())
            if not stamp[0] or not tag[0]:
                raise ValueError("unsafe file")
            digest, verified = _read_marker(path, stamp, marker, tag)
            day = match[1]
            days[day] = days.get(day, 0) + 1
            if len(days) <= 7 and days[day] <= 2:
                continue
            if path == current or os.path.lexists(str(path) + ".keep"):
                continue
            _verify_rotation(path, stamp, digest, verified)
            if (_stamp(path.lstat()) != stamp or _stamp(marker.lstat()) != tag
                    or os.path.lexists(str(path) + ".keep")):
                raise ValueError("snapshot changed during verification")
        except (OSError, ValueError, EOFError, zlib.error):
            print(f"Retained {path.name} for review. Backup or success marker not verified.", file=sys.stderr)
            continue
        path.unlink()
        marker.unlink()
        print(f"Rotated {path.name}")


def install(game, action, now=datetime.datetime.now):
    folder = game / "backups"
    folder.mkdir(exist_ok=True)
    if folder.is_symlink() or not folder.is_dir():
        raise ValueError("expected local backups directory")
    # Lock the directory for the entire snapshot, mutation and rotation.
    fd = os.open(folder, os.O_RDONLY | os.O_DIRECTORY | os.O_NOFOLLOW)
    try:
        fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        stamp = now().strftime("%Y-%m-%d-%H%M%S-%f")
        target = folder / f"mods-config-{stamp}.tgz"
        names = ["mods", "config"]
        if (game / "moonlight-global-datapacks").is_dir():
            names.append("moonlight-global-datapacks")
        with tempfile.NamedTemporaryFile(dir=folder, suffix=".partial") as temp:
            subprocess.run(["tar", "-czf", temp.name, "-C", game, *names], check=True)
            subprocess.run(["gzip", "-t", temp.name], check=True)
            os.fsync(temp.fileno())
            os.link(temp.name, target)  # Atomic publication, never replace another point.
        record = _stamp(target.lstat())
        digest = _digest(target, record)
        action(stamp, fd)
        if _stamp(target.lstat()) != record:
            raise RuntimeError("backup changed while installing")
        with target.with_suffix(".ok").open("x") as marker:
            marker.write(_marker(target, record, digest))
            marker.flush()
            os.fsync(marker.fileno())
        prune(folder, target)
        return target
    finally:
        os.close(fd)


if __name__ == "__main__":
    game_dir, root = sys.argv[1:]
    script = sys.stdin.read()
    def stage(stamp, fd):
        subprocess.run(["bash", "-euo", "pipefail", "-c", script,
                        "install-instance", game_dir, root, stamp], pass_fds=(fd,), check=True)
    install(Path(game_dir), stage)
