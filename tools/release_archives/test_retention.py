"""Integration tests use two disposable pipelines, a simulated tag registry and a SQLite journal."""
import fcntl
import hashlib
import io
import json
from pathlib import Path
import sqlite3
import tarfile
import tempfile
import time
import unittest
from unittest.mock import patch

import retention as policy

A, B = policy.PROJECTS
SCHEMA = """
CREATE TABLE release_pipelines(project,root,build_steps,artifacts);
CREATE TABLE release_builds(id,project,version,source_revision,artifact_sha256,finished_at,artifact,status,test_run_id);
CREATE TABLE release_git_tags(project,run_id,revision,tag,kind,status);
CREATE TABLE release_deployments(project,version,artifact_sha256,status);
CREATE TABLE release_deliveries(project,version,status,retry_auto);
CREATE TABLE release_reviews(project,version);
CREATE TABLE release_test_runs(project,version,build_id,status);
CREATE TABLE kv(key,value);
"""


class Retention(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.home = Path(tmp.name).resolve()
        self.repo = self.home / "repo"
        self.repo.mkdir()
        self.rev = "1" * 40
        self.tags = set()
        tags = patch.object(policy, "published", lambda repo, b: b.tag in self.tags and b.revision == self.rev)
        tags.start()
        self.addCleanup(tags.stop)
        self.db = sqlite3.connect(self.home / "journal.db", isolation_level=None)
        self.addCleanup(self.db.close)
        self.db.executescript(SCHEMA)
        for project in policy.PROJECTS:
            (self.home / "releases" / project).mkdir(parents=True)
            folder = self.home / "local-releases" / project
            folder.mkdir(parents=True)
            (folder / ".publish.lock").touch()
            (folder / "current.json").write_text(json.dumps(
                dict(project=project, version="20260101.000000.000000-aaaaaaaa", sha256="a"*64)))
            self.db.execute("INSERT INTO release_pipelines VALUES (?,?,?,?)",
                            (project, str(self.repo), json.dumps(policy.SOURCE_STEP), '["composite-source.tar.gz"]'))

    def add(self, i, project=A, *, extra=False):
        version = f"20260101.000000.{i:06d}-1234abcd"
        path = self.home / "releases" / project / (version + ".tar.gz")
        tag = "local-release-b" + str(i)
        self.tags.add(tag)
        manifest = dict(project=project, version=version, source_revision=self.rev)
        with tarfile.open(path, "w:gz") as archive:
            entries = [(policy.SOURCE_FILE, b"source"), ("COMPOSITE-RELEASE.json", json.dumps(manifest).encode())]
            if extra:
                entries.append(("saves.tar", b"unique"))
            for name, data in entries:
                entry = tarfile.TarInfo(name)
                entry.size = len(data)
                archive.addfile(entry, io.BytesIO(data))
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        self.db.execute("INSERT INTO release_builds VALUES (?,?,?,?,?,?,?,'built',NULL)",
                        (i, project, version, self.rev, digest, "2026-01-01T00:00:00Z", str(path)))
        self.db.execute("INSERT INTO release_git_tags VALUES (?,?,?,?,'build','published')",
                        (project, i, self.rev, tag))
        return path

    def run_policy(self, apply=True, idle=lambda _: True):
        return policy.run(self.home, self.repo, apply, clock=lambda: time.time()+8*policy.DAY, is_idle=idle)

    def older(self):
        path = self.add(1)
        for i in range(2, 5):
            self.add(i)
        return path

    def test_both_aliases_preview_apply_repeat_and_retained_bytes(self):
        paths = [self.add(i, A if i <= 5 else B) for i in range(1, 11)]
        before = {p: p.read_bytes() for p in paths}
        journal = (self.home / "journal.db").read_bytes()
        self.assertEqual(policy.run(self.home, self.repo, True)["bytes"], 0)
        self.assertEqual(self.run_policy(False)["counts"]["eligible"], 4)
        self.assertTrue(all(p.exists() for p in paths))
        self.assertEqual(self.run_policy()["counts"]["removed"], 4)
        self.assertEqual(self.run_policy()["bytes"], 0)
        for i, path in enumerate(paths, 1):
            if i in (1, 2, 6, 7):
                self.assertFalse(path.exists())
            else:
                self.assertEqual(path.read_bytes(), before[path])
        self.assertEqual((self.home / "journal.db").read_bytes(), journal)
        rows = (self.home / "exilecraft-archive-retention.jsonl").read_text().splitlines()
        self.assertEqual([json.loads(x)["action"] for x in rows], ["intent", "removed"]*4)

    def test_deployments_rollbacks_pins_and_evidence(self):
        paths = {i: self.add(i) for i in range(1, 16)}
        v = lambda i: paths[i].name[:-7]
        digest = lambda i: hashlib.sha256(paths[i].read_bytes()).hexdigest()
        self.db.execute("INSERT INTO release_deployments VALUES (?,?,NULL,'deployed')", (A, v(1)))
        self.db.execute("INSERT INTO release_deployments VALUES (?,NULL,?,'failed')", (B, digest(2)))
        self.db.execute("INSERT INTO release_reviews VALUES (?,?)", (A, v(3)))
        self.db.execute("INSERT INTO release_deliveries VALUES (?,?,'blocked',0)", (A, v(4)))
        self.db.execute("INSERT INTO release_test_runs VALUES (?,NULL,5,'passed')", (A,))
        self.db.execute("INSERT INTO kv VALUES (?,?)", ("pipeline_automation:project:"+A, '{"build_id":6}'))
        folder = self.home / "local-releases" / A
        (folder / "current.json").write_text(json.dumps(dict(project=A, version=v(7), sha256=digest(7))))
        old = folder / v(8)
        old.mkdir()
        (old / "receipt.json").write_text(json.dumps(dict(project=A, version=v(8), sha256=digest(8))))
        (old / "bundle.tar.gz").write_bytes(paths[8].read_bytes())
        Path(str(paths[9])+".keep").touch()
        (paths[10].parent / (v(10)+".rollback")).touch()
        self.db.execute("UPDATE release_builds SET test_run_id='suite' WHERE id=11")
        self.db.execute("UPDATE release_builds SET finished_at='2099-01-01T00:00:00Z' WHERE id=12")
        self.assertEqual(self.run_policy()["bytes"], 0)
        self.assertTrue(all(p.exists() for p in paths.values()))
        self.assertEqual((old / "bundle.tar.gz").read_bytes(), paths[8].read_bytes())

    def test_unknown_or_modified(self):
        path = self.add(1, extra=True)
        self.add(2).write_bytes(b"changed")
        self.add(3)
        self.tags.remove("local-release-b3")
        self.add(4)
        self.db.execute("DELETE FROM release_git_tags WHERE run_id=4")
        self.add(5)
        self.db.execute("UPDATE release_builds SET status='failed' WHERE id=5")
        for i in range(6, 9):
            self.add(i)
        (path.parent / "manual.tar.gz").write_bytes(b"manual")
        counts = self.run_policy()["counts"]
        self.assertEqual(counts["checksum_mismatch"], 1)
        self.assertEqual(counts["unexpected_bundle"], 1)
        self.assertEqual(counts["tag_changed"], 1)
        self.assertEqual(counts["removed"], 0)
        self.assertEqual(len(list(path.parent.iterdir())), 9)

    def test_deployment_between_hash_and_unlink(self):
        path = self.older()
        def reserve(_):
            self.db.execute("INSERT INTO release_deployments VALUES (?,?,NULL,'deployed')", (A, path.name[:-7]))
            return True
        self.assertEqual(self.run_policy(idle=reserve)["counts"]["changed"], 1)
        self.assertTrue(path.exists())

    def test_replaced_after_check(self):
        path = self.older()
        def replace(_):
            path.rename(path.with_suffix(".other"))
            path.write_bytes(b"replacement")
            return True
        self.assertEqual(self.run_policy(idle=replace)["bytes"], 0)
        self.assertEqual(path.read_bytes(), b"replacement")

    def test_busy_lock_and_release_queue(self):
        path = self.older()
        self.assertEqual(self.run_policy(idle=lambda _: False)["counts"]["busy"], 1)
        with (self.home / "local-releases" / B / ".publish.lock").open("rb") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX)
            with self.assertRaises(BlockingIOError):
                self.run_policy()
        self.db.execute("INSERT INTO release_deliveries VALUES (?,NULL,'queued',0)", (B,))
        with self.assertRaises(policy.Deferred):
            self.run_policy()
        self.assertTrue(path.exists())

    def test_load_guard(self):
        path = self.older()
        with patch.object(policy.os, "getloadavg", return_value=(1e4, 1e4, 1e4)):
            with self.assertRaises(policy.Deferred):
                policy.check_load()
        self.assertTrue(path.exists())

    def test_unsafe_link(self):
        path = self.older()
        target = self.home / "valuable"
        path.rename(target)
        path.symlink_to(target)
        with self.assertRaises(policy.Deferred):
            self.run_policy()
        self.assertTrue(target.is_file())

    def test_batch_limit_and_schema_drift(self):
        self.older()
        self.add(5)
        with patch.object(policy, "BATCH", 1):
            self.assertEqual(self.run_policy()["counts"]["over_limit"], 1)
        self.db.execute("DROP TABLE release_reviews")
        with self.assertRaises(sqlite3.OperationalError):
            self.run_policy()
        self.assertEqual(len(list((self.home / "releases" / A).iterdir())), 4)


if __name__ == "__main__":
    unittest.main()
