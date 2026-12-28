#!/usr/bin/env python3
"""Retire old, reproducible Exo source bundles. Default to a read-only preview."""
from __future__ import annotations

import argparse
from collections import Counter
from contextlib import ExitStack, closing, contextmanager
from dataclasses import dataclass
from datetime import datetime, timezone
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import sqlite3
import stat
import subprocess
import sys
import tarfile
import time

PROJECTS = ("fg27-build", "friendsgiving-mc-27")
SOURCE_FILE = "composite-source.tar.gz"
SOURCE_STEP = [["git", "archive", "--format=tar.gz", f"--output={SOURCE_FILE}", "HEAD"]]
VERSION = re.compile(r"[0-9]{8}\.[0-9]{6}\.[0-9]{6}-[0-9a-f]{8}")
DAY = 86400
MIN_AGE = 7 * DAY
KEEP_LATEST = 3
BATCH = 16
MARKERS = (".keep", ".pin", ".lock", ".hold", ".rollback")


class Deferred(Exception):
    """A missing safety check or a busy publisher prevents this run."""


@dataclass(frozen=True)
class Build:
    project: str
    version: str
    run: str
    revision: str
    digest: str
    tag: str
    finished: str
    # Revalidate the inode as well as its path after the slow checksum pass.
    identity: tuple

    def path(self, home):
        return home / "releases" / self.project / (self.version + ".tar.gz")


def identity(s):
    return (s.st_dev, s.st_ino, s.st_size, s.st_mtime_ns, s.st_ctime_ns, s.st_mode, s.st_nlink)


def trusted(path, directory=False):
    s = path.lstat()
    kind = stat.S_ISDIR if directory else stat.S_ISREG
    if (not kind(s.st_mode) or path.resolve(strict=True) != path or s.st_uid != os.getuid()
            or (not directory and (s.st_nlink != 1 or getattr(s, "st_flags", 0)))):
        raise Deferred(f"unsafe path: {path}")
    return s


def pinned(path):
    for base in (path.parent, path.parent / path.name[:-7], path):
        for suffix in MARKERS:
            marker = base / suffix if base == path.parent else Path(str(base) + suffix)
            try:
                marker.lstat()  # Also honor dangling marker symlinks.
                return True
            except FileNotFoundError:
                pass
    return False


def local_hashes(home):
    """Read independent rollback receipts outside the database reservation."""
    result = set()
    for project in PROJECTS:
        folder = home / "local-releases" / project
        trusted(folder, True)
        for entry in folder.iterdir():
            if not VERSION.fullmatch(entry.name):
                continue
            receipt = entry / "receipt.json"
            trusted(receipt)
            record = json.loads(receipt.read_text())
            if (record["project"] != project or record["version"] != entry.name
                    or not re.fullmatch("[0-9a-f]{64}", record["sha256"])):
                raise Deferred("unrecognized local release receipt")
            result.add(record["sha256"])
    return result


def protections(db, home, repo, stored):
    versions, hashes, ids = set(), set(stored), set()
    for project in PROJECTS:
        contract = db.execute("SELECT root,build_steps,artifacts FROM release_pipelines WHERE project=?",
                              (project,)).fetchone()
        if (not contract or Path(contract[0]).resolve(strict=True) != repo
                or json.loads(contract[1]) != SOURCE_STEP or json.loads(contract[2]) != [SOURCE_FILE]):
            raise Deferred(f"unexpected source pipeline: {project}")
        for table in ("release_builds", "release_deployments", "release_test_runs"):
            if db.execute(f"SELECT 1 FROM {table} WHERE project=? AND status='running'", (project,)).fetchone():
                raise Deferred(f"active {table}: {project}")
        if db.execute("""SELECT 1 FROM release_deliveries WHERE project=? AND
                       (status IN ('queued','building','deploying','pending','dispatching')
                        OR (status='blocked' AND retry_auto=1))""", (project,)).fetchone():
            raise Deferred(f"queued delivery: {project}")
        last = db.execute("SELECT value FROM kv WHERE key=?", ("pipeline_automation:project:" + project,)).fetchone()
        if last:
            state = json.loads(last[0])
            versions.add(state.get("version"))
            ids.add(state.get("build_id"))

        # Local publications are an independent source of truth, including old
        # rollback slots that may have outlived their journal rows.
        directory = home / "local-releases" / project
        trusted(directory, True)
        current = directory / "current.json"
        trusted(current)
        receipt = json.loads(current.read_text())
        if (receipt["project"] != project or not VERSION.fullmatch(receipt["version"])
                or not re.fullmatch("[0-9a-f]{64}", receipt["sha256"])):
            raise Deferred(f"unrecognized current release: {project}")
        versions.update(p.name for p in directory.iterdir())
        versions.add(receipt["version"])
        hashes.add(receipt["sha256"])
        versions.update(v for (v,) in db.execute("""SELECT version FROM release_builds
            WHERE project=? AND status='built' AND artifact IS NOT NULL ORDER BY rowid DESC LIMIT ?""",
                                                 (project, KEEP_LATEST)))

    # Match across aliases, environments and states, even failed/partial deploys.
    for version, digest in db.execute("SELECT version,artifact_sha256 FROM release_deployments"):
        versions.add(version)
        hashes.add(digest)
    for table in ("release_deliveries", "release_reviews", "release_test_runs"):
        versions.update(v for (v,) in db.execute(f"SELECT version FROM {table}"))
    ids.update(i for (i,) in db.execute("SELECT build_id FROM release_test_runs"))
    return versions, hashes, ids


QUERY = """SELECT b.id, b.source_revision, b.artifact_sha256, t.tag, b.finished_at, b.artifact
 FROM release_builds b JOIN release_git_tags t
 ON t.project=b.project AND t.run_id=b.id AND t.revision=b.source_revision
 WHERE b.project=? AND b.version=? AND b.status='built' AND b.test_run_id IS NULL
 AND t.kind='build' AND t.status='published'
 AND NOT EXISTS (SELECT 1 FROM release_builds other
                 WHERE other.artifact=b.artifact AND other.id<>b.id)"""


def candidate(db, path, cutoff, protected, counts):
    versions, hashes, ids = protected
    project, version = path.parent.name, path.name[:-7]
    if project not in PROJECTS or not VERSION.fullmatch(version) or path.name != version + ".tar.gz":
        counts["unmanaged"] += 1
        return
    if version in versions:
        counts["referenced_or_latest"] += 1
        return
    rows = db.execute(QUERY, (project, version)).fetchall()
    if len(rows) != 1 or rows[0][-1] != str(path):
        counts["unverified_record"] += 1
        return
    run, revision, digest, tag, finished, _ = rows[0]
    if digest in hashes or run in ids:
        counts["referenced_or_latest"] += 1
        return
    if (not re.fullmatch(r"local-release-b[0-9]+", tag or "")
            or not re.fullmatch("[0-9a-f]{40}", revision or "")
            or not re.fullmatch("[0-9a-f]{64}", digest or "") or not finished):
        counts["unverified_record"] += 1
        return
    ended = datetime.fromisoformat(finished.replace("Z", "+00:00"))
    s = trusted(path)
    if ended.tzinfo is None or max(ended.timestamp(), s.st_mtime, s.st_ctime,
                                   getattr(s, "st_birthtime", 0)) >= cutoff:
        counts["recent"] += 1
        return
    if pinned(path):
        counts["pinned"] += 1
        return
    return Build(project, version, run, revision, digest, tag, finished, identity(s))


def published(repo, build):
    env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
    check = subprocess.run(["/usr/bin/git", "--no-optional-locks", "-C", str(repo), "rev-parse", "--verify",
                            "refs/tags/" + build.tag + "^{commit}"], capture_output=True, text=True, timeout=15, env=env)
    return check.returncode == 0 and check.stdout.strip() == build.revision


def idle(path):
    check = subprocess.run(["/usr/sbin/lsof", "-nP", "-t", str(path)],
                           capture_output=True, text=True, timeout=20)
    return (check.returncode == 0 and not check.stderr
            and set(check.stdout.split()) == {str(os.getpid())})


@contextmanager
def publication_guard(db, home):
    # Match Exo's publisher locks. Never hold the journal reservation while
    # hashing, waiting for external commands or writing the audit log.
    with ExitStack() as stack:
        for project in PROJECTS:
            lock = home / "local-releases" / project / ".publish.lock"
            trusted(lock)
            handle = stack.enter_context(lock.open("rb"))
            fcntl.flock(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        try:
            yield
        finally:
            db.rollback()  # No journal mutations.


def audit(log, build, action):
    row = {"utc": datetime.now(timezone.utc).isoformat(), "action": action, "project": build.project,
           "version": build.version, "tag": build.tag, "revision": build.revision,
           "sha256": build.digest, "bytes": build.identity[2]}
    log.write(json.dumps(row, sort_keys=True) + "\n")
    log.flush()
    os.fsync(log.fileno())


def process(db, home, repo, build, cutoff, log, is_idle):
    path = build.path(home)
    if not published(repo, build):
        return "tag_changed"
    with os.fdopen(os.open(path, os.O_RDONLY | os.O_NOFOLLOW | os.O_NONBLOCK), "rb") as stream:
        if identity(os.fstat(stream.fileno())) != build.identity:
            return "changed"
        fcntl.flock(stream, fcntl.LOCK_EX | fcntl.LOCK_NB)
        digest = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
        if digest.hexdigest() != build.digest:
            return "checksum_mismatch"
        stream.seek(0)
        try:
            with tarfile.open(fileobj=stream, mode="r|gz", bufsize=128 * 1024) as archive:
                first = archive.next()
                if not first or not first.isfile() or first.name != SOURCE_FILE:
                    return "unexpected_bundle"
                manifest = archive.next()
                if (not manifest or manifest.name != "COMPOSITE-RELEASE.json"
                        or not manifest.isfile() or manifest.size > 1048576):
                    return "unexpected_bundle"
                data = json.load(archive.extractfile(manifest))
                if (data.get("project") != build.project or data.get("version") != build.version
                        or data.get("source_revision") != build.revision or "tests" in data
                        or archive.next() is not None):
                    return "unexpected_bundle"
        except (tarfile.TarError, ValueError):
            return "unexpected_bundle"
        if not is_idle(path):
            return "busy"
        if not published(repo, build):
            return "tag_changed"
        if log is not None:
            audit(log, build, "intent")
        guard = publication_guard(db, home) if log is not None else ExitStack()
        with guard:
            hashes = local_hashes(home)
            if log is not None:
                db.execute("BEGIN IMMEDIATE")
            protected = protections(db, home, repo, hashes)
            if candidate(db, path, cutoff, protected, Counter()) != build:
                return "changed"
            if identity(os.fstat(stream.fileno())) != build.identity:
                return "changed"
            if log is None:
                return "eligible"
            path.unlink()
        audit(log, build, "removed")
        return "removed"


def check_load():
    if os.getloadavg()[0] > max(24, 3 * (os.cpu_count() or 1)):
        raise Deferred("host busy, try again on the next scheduled run")


def run(home, repo, apply=False, *, clock=time.time, is_idle=idle, before_check=None):
    cutoff = clock() - MIN_AGE
    trusted(home, True)
    journal = home / "journal.db"
    trusted(journal)
    counts = Counter()
    result = {"mode": "apply" if apply else "preview", "counts": counts, "bytes": 0, "versions": []}
    with ExitStack() as stack:
        mode = "rw" if apply else "ro"
        db = stack.enter_context(closing(sqlite3.connect(journal.as_uri() + "?mode=" + mode, uri=True,
                                                        timeout=0.5, isolation_level=None)))
        protected = protections(db, home, repo, local_hashes(home))
        queue = []
        for project in PROJECTS:
            folder = home / "releases" / project
            trusted(folder, True)
            for path in sorted(folder.iterdir()):
                if path.name.endswith(".tar.gz"):
                    item = candidate(db, path, cutoff, protected, counts)
                    if item:
                        queue.append(item)
        log = None
        if apply and queue:
            log_path = home / "exilecraft-archive-retention.jsonl"
            fd = os.open(log_path, os.O_APPEND | os.O_WRONLY | os.O_CREAT | os.O_NOFOLLOW | os.O_NONBLOCK, 0o600)
            log = stack.enter_context(os.fdopen(fd, "a"))
            trusted(log_path)
            fcntl.flock(log, fcntl.LOCK_EX | fcntl.LOCK_NB)
        for build in sorted(queue, key=lambda b: b.version):
            if len(result["versions"]) >= BATCH:
                counts["over_limit"] += 1
                continue
            if before_check:
                before_check()
            outcome = process(db, home, repo, build, cutoff, log, is_idle)
            counts[outcome] += 1
            if outcome in ("eligible", "removed"):
                result["bytes"] += build.identity[2]
                result["versions"].append([build.project, build.version])
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apply", action="store_true", help="remove verified candidates and record receipts")
    args = parser.parse_args()
    home = Path.home()
    try:
        result = run(home / ".eng-journal", home / "Documents/Projects/exilecraft", args.apply,
                     before_check=check_load)
    except (Deferred, OSError, sqlite3.Error, ValueError, KeyError, subprocess.SubprocessError) as exc:
        print(json.dumps({"deferred": str(exc)}), file=sys.stderr)
        return 1
    print(json.dumps(result, sort_keys=True))
    return int(any(result["counts"][key] for key in ("checksum_mismatch", "tag_changed", "unexpected_bundle")))


if __name__ == "__main__":
    sys.exit(main())
