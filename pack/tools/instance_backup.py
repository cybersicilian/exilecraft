"""Rotate only verified rollback archives belonging to successful installs.

Two per local calendar day, seven most recent install days. Create an adjacent
<archive>.keep file to pin a backup. Old-style and failed backups are unmanaged.
"""
import datetime
import fcntl
import os
from pathlib import Path
import re
import stat
import subprocess
import sys
import tempfile

NAME = re.compile(r"mods-config-(\d{4}-\d\d-\d\d)-\d{6}-\d{6}\.tgz")


def identity(path):
    s = path.lstat()
    if not stat.S_ISREG(s.st_mode) or s.st_nlink != 1 or s.st_uid != os.getuid():
        return None
    return f"{s.st_dev} {s.st_ino} {s.st_size} {s.st_mtime_ns}\n"


def prune(folder, current):
    days = {}
    for path in sorted(folder.glob("mods-config-*.tgz"), reverse=True):
        match = NAME.fullmatch(path.name)
        marker = path.with_suffix(".ok")
        if not match or not marker.is_file() or not identity(marker):
            continue
        record = identity(path)
        if not record or marker.read_text() != record:
            continue
        day = match[1]
        days[day] = days.get(day, 0) + 1
        if len(days) <= 7 and days[day] <= 2:
            continue
        if path == current or os.path.lexists(str(path) + ".keep"):
            continue
        if identity(path) == record:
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
        record = identity(target)
        action(stamp, fd)
        if not record or identity(target) != record:
            raise RuntimeError("backup changed while installing")
        with target.with_suffix(".ok").open("x") as marker:
            marker.write(record)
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
