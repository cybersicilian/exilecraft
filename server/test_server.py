"""Offline tests. The subprocess emulates console traffic, never starts Minecraft."""
import asyncio
import gzip
import hashlib
from io import BytesIO
from types import SimpleNamespace
import json
from pathlib import Path
import sys
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

from manage import Supervisor, serve, stage
import release
from runtime import Game, Gate, JVM, LOOPBACK
from storage import Store, migrate, privacy


FAKE = """
from pathlib import Path
import sys
prefix = '[12:34:56] [Server thread/INFO] [minecraft/DedicatedServer]: '
if Path('mods/exile_core.jar').read_bytes() == b'broken':
    Path('world/level.dat').write_bytes(b'upgraded and broken')
    sys.exit(1)
print(prefix+'Done (1.2s)! For help, type "help"', flush=True)
for line in sys.stdin:
    if line.strip() == 'list':
        n = Path('players').read_text() if Path('players').exists() else '0'
        print(prefix+'There are '+n+' of a max of 8 players online:', flush=True)
    if line.strip() == 'stop':
        if not Path('unclean').exists():
            print(prefix+'ThreadedAnvilChunkStorage: All dimensions are saved', flush=True)
        break
"""


class Fixture:
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.tmp = Path(temp.name)
        self.store = Store(self.tmp / "state")
        self.store.initialize()
        self.feed = self.tmp / "release.json"
        self.reuse = self.tmp / "source"
        (self.reuse / "mods").mkdir(parents=True)
        (self.reuse / "mods/shared.jar").write_bytes(b"data")
        self.index = dict(name="Exilecraft", versionId="alpha", game="minecraft", formatVersion=1,
                          dependencies=dict(minecraft=release.MC, neoforge=release.NEO),
                          files=[dict(path="mods/shared.jar", fileSize=4, downloads=[],
                                      hashes=dict(sha512=hashlib.sha512(b"data").hexdigest())),
                                 dict(env=dict(server="unsupported"), path="mods/unused.jar")])
        self.contents = {"overrides/mods/exile_core.jar": b"first",
                         "server-overrides/mods/exile_writer.jar": b"writer",
                         "client-overrides/mods/client.jar": b"client",
                         "overrides/config/pinned": b"base",
                         "overrides/config/tune": b"default",
                         "overrides/config/side": b"common",
                         "server-overrides/config/side": b"dedicated",
                         "server-overrides/server.properties": b"online-mode=false"}
        for name in release.PACKS:
            self.contents[f"overrides/moonlight-global-datapacks/{name}/pack.mcmeta"] = b"pack"
        self.lock = self.store.lock()
        self.addCleanup(self.lock.close)

    def publish(self, version=b"first"):
        pack = self.tmp / "release.mrpack"
        self.contents["overrides/mods/exile_core.jar"] = version
        with ZipFile(pack, "w") as z:
            z.writestr("modrinth.index.json", json.dumps(self.index))
            for name, data in self.contents.items():
                z.writestr(name, data)
        self.feed.write_text(json.dumps(dict(release="BC27", file=pack.name, sha256=release.digest(pack))))
        return release.channel(str(self.feed))

    def candidate(self, version=b"first"):
        pointer = self.publish(version)
        record = self.store.new(pointer[0])
        release.unpack(pointer, self.store.game(record), self.reuse)
        return record


class Packaging(Fixture, unittest.TestCase):
    def add_city(self):
        source = Path(__file__).resolve().parents[1] / "datapacks/house-of-boul"
        prefix = "overrides/moonlight-global-datapacks/house-of-boul/"
        for path in source.rglob("*"):
            if path.is_file():
                self.contents[prefix + path.relative_to(source).as_posix()] = path.read_bytes()
        return prefix

    def test_house_discovery_and_managed_upgrade(self):
        marker = Path("world/datapacks/house-of-boul/data/exile_legends/house/city.json")
        legacy = self.store.game(self.candidate())
        self.assertFalse((legacy / marker).exists())
        saved = Path("world/data/exile_legends_house_of_boul.dat")
        (legacy / saved).parent.mkdir()
        (legacy / saved).write_bytes(b"existing visits, files and return positions")
        extra = Path("world/datapacks/local/pack.mcmeta")
        (legacy / extra).parent.mkdir()
        (legacy / extra).write_bytes(b"local")
        self.add_city()
        fresh = self.store.game(self.candidate(b"new"))
        self.assertEqual(json.loads((fresh / marker).read_bytes()), {})
        migrate(legacy, fresh)
        self.assertEqual((fresh / saved).read_bytes(), (legacy / saved).read_bytes())
        self.assertEqual((fresh / extra).read_bytes(), b"local")
        self.assertFalse((legacy / marker).exists())
        (fresh / marker).write_bytes(b"stale")
        reopened = self.store.game(self.candidate(b"next"))
        migrate(fresh, reopened)
        self.assertEqual(json.loads((reopened / marker).read_bytes()), {})
        self.assertEqual((fresh / marker).read_bytes(), b"stale")
        for name in list(self.contents):
            if name.startswith("overrides/moonlight-global-datapacks/house-of-boul/"):
                del self.contents[name]
        older = self.store.game(self.candidate(b"older"))
        migrate(reopened, older)
        self.assertFalse((older / marker).exists())
        self.assertEqual((older / extra).read_bytes(), b"local")
        self.assertEqual((older / saved).read_bytes(), (legacy / saved).read_bytes())

    def test_reject_partial_city_and_unknown_packs(self):
        prefix = self.add_city()
        for name, value in (("pack.mcmeta", None), ("pack.mcmeta", b'{"pack":{"pack_format":47}}'),
                            ("data/exile_legends/house/city.json", None),
                            ("data/exile_legends/house/city.json", b"null")):
            with self.subTest(name=name, value=value), self.assertRaisesRegex(ValueError, "House"):
                original = self.contents.pop(prefix + name)
                try:
                    if value is not None:
                        self.contents[prefix + name] = value
                    self.candidate()
                finally:
                    self.contents[prefix + name] = original
        self.contents["overrides/moonlight-global-datapacks/unknown/pack.mcmeta"] = b"{}"
        with self.assertRaisesRegex(ValueError, "Unknown data pack layout"):
            self.candidate()

    def test_nightly_ten_seattle(self):
        self.index["versionId"] = "0.1.0-alpha.20261227.10"
        with self.assertRaisesRegex(ValueError, "House of Boul"):
            self.candidate()
        self.add_city()
        game = self.store.game(self.candidate())
        self.assertEqual({p.name for p in (game / "world/datapacks").iterdir()}, release.MANAGED_PACKS)
        self.assertEqual([a for a in JVM if a.startswith(("-Xmx", "-XX:MaxHeapSize="))], ["-Xmx8G"])
        self.assertLess(JVM.index("-Xmx8G"), JVM.index("@" + release.ARGS))

    def test_chunky_backpressure(self):
        self.assertEqual([arg for arg in JVM if arg.startswith("-Dchunky.maxWorkingCount=")],
                         ["-Dchunky.maxWorkingCount=1"])
        self.assertLess(JVM.index("-Dchunky.maxWorkingCount=1"), JVM.index("@" + release.ARGS))

    def test_sim_home_moves_only_on_managed_promotion(self):
        old = self.store.game(self.candidate())
        new = self.store.game(self.candidate())
        path = Path("world/data/exile_core_sim.dat")
        (old / path).parent.mkdir(parents=True)
        def saved(home):
            value = str(home.resolve() / "world").encode("ascii")
            return (b"\x0a\0\0\x0a\0\x04data\x08\0\x04home" + len(value).to_bytes(2, "big")
                    + value + b"\x08\0\x05token\0\x03abc\x03\0\x05taken\0\0\0\x05\0\0")
        original = gzip.compress(saved(old))
        (old / path).write_bytes(original)
        migrate(old, new)
        self.assertEqual(gzip.decompress((new / path).read_bytes()), saved(new))
        self.assertEqual((old / path).read_bytes(), original)
        (old / path).write_bytes(gzip.compress(saved(self.tmp / "other")))
        with self.assertRaisesRegex(ValueError, "previous simulation home"):
            migrate(old, new)
        (old / path).write_bytes(original)
        (new.parent / ".managed").unlink()
        with self.assertRaisesRegex(ValueError, "sibling managed"):
            migrate(old, new)

    def test_local_channel_without_cloud_tools(self):
        sha, source = self.publish()
        mirror = self.tmp / "private"
        mirror.mkdir()
        cmd = [sys.executable, "-B", str(Path(__file__).with_name("manage.py")),
               "receive", sha, "--directory", str(mirror)]
        for _ in range(2):
            result = subprocess.check_output(cmd, input=Path(source).read_bytes(), env={"PATH": ""})
            self.assertEqual(json.loads(result), release.manifest(Path(source)))
        pointer = mirror / "release.json"
        archive = mirror / f"Exilecraft-{sha[:12]}.mrpack"
        self.assertEqual(release.channel(str(pointer)), (sha, str(archive)))
        self.assertEqual([p.stat().st_mode & 0o777 for p in (pointer, archive)], [0o640, 0o640])
        release.unpack(release.channel(str(pointer)), self.tmp / "trial", self.reuse)

    def test_mirror_preserves_last_pointer(self):
        mirror = self.tmp / "mirror"
        mirror.mkdir()
        sha, source = self.publish()
        release.receive(BytesIO(Path(source).read_bytes()), sha, mirror)
        pointer = mirror / "release.json"
        old = pointer.read_bytes()
        with self.assertRaisesRegex(ValueError, "SHA-256"):
            release.receive(BytesIO(b"incomplete"), sha, mirror)
        self.index["dependencies"]["neoforge"] = "unsupported"
        bad, source = self.publish(b"other")
        with self.assertRaises(ValueError):
            release.receive(BytesIO(Path(source).read_bytes()), bad, mirror)
        self.assertEqual(pointer.read_bytes(), old)
        self.assertEqual(len(list(mirror.iterdir())), 2)

    def test_full_export(self):
        game = self.store.game(self.candidate())
        self.assertEqual(sorted(p.name for p in (game / "mods").iterdir()),
                         ["exile_core.jar", "exile_writer.jar", "shared.jar"])
        self.assertEqual((game / "config/side").read_bytes(), b"dedicated")
        self.assertFalse((game / "server.properties").exists())
        self.assertFalse((game / "eula.txt").exists())

    def test_reject_invalid(self):
        for change in ("loader", "hash", "size", "path", "missing", "jar"):
            with self.subTest(change=change), tempfile.TemporaryDirectory() as tmp:
                self.index["dependencies"]["neoforge"] = "0" if change == "loader" else release.NEO
                self.index["files"][0]["fileSize"] = 3 if change == "size" else 4
                if change == "path":
                    self.contents["overrides/config/../../world"] = b"unsafe"
                if change == "missing":
                    del self.contents["server-overrides/mods/exile_writer.jar"]
                if change == "jar":
                    (self.reuse / "mods/shared.jar").write_bytes(b"nope")
                sha, url = self.publish()
                with self.assertRaises(ValueError):
                    release.unpack(("0"*64 if change == "hash" else sha, url), Path(tmp)/"new", self.reuse)
                self.contents.pop("overrides/config/../../world", None)
                self.contents["server-overrides/mods/exile_writer.jar"] = b"writer"

    def test_dependency_integrity_and_credential_isolation(self):
        item = self.index["files"][0]
        item["downloads"] = ["https://cdn.modrinth.com/mod.jar"]
        with patch("release.source", return_value=BytesIO(b"oops")) as fetch:
            with self.assertRaisesRegex(ValueError, "Bad dependency"):
                release.dependency(item, self.tmp / "jar", None)
            fetch.assert_called_once_with(item["downloads"][0])
        with patch("release.source", return_value=BytesIO(b"data")):
            release.dependency(item, self.tmp / "verified", None)
        self.assertEqual((self.tmp / "verified").read_bytes(), b"data")

    def test_no_space(self):
        record = self.candidate()
        self.store.promote(record)
        with patch("manage.shutil.disk_usage", return_value=SimpleNamespace(free=0)):
            with self.assertRaisesRegex(OSError, "14 GiB"):
                stage(self.store, self.publish(b"next"), None)
        self.assertEqual(self.store.read()["active"], record)

    def test_private_bucket(self):
        pointer = self.publish()
        with patch("release.subprocess.Popen") as popen:
            proc = popen.return_value.__enter__.return_value
            proc.stdout = BytesIO(self.feed.read_bytes())
            proc.wait.return_value = 0
            feed = "gs://private-bucket/approved/release.json"
            self.assertEqual(release.channel(feed), (pointer[0], "gs://private-bucket/approved/release.mrpack"))
            self.assertIn(feed, popen.call_args.args[0])
        with self.assertRaises(ValueError):
            release.channel("gs://private-bucket/*")

    def test_channel_limits(self):
        for url in ("http://example.org", "https://token@host/download", "https://host/path?key=x"):
            with self.assertRaises(ValueError):
                release.channel(url)
        self.feed.write_text(json.dumps(dict(file="../other.mrpack", sha256="a"*64)))
        with self.assertRaises(ValueError):
            release.channel(str(self.feed))

    def test_no_shared_mutable_paths(self):
        old = self.store.game(self.candidate())
        (old / "world/linked").symlink_to(self.tmp)
        with self.assertRaises(ValueError):
            migrate(old, self.store.game(self.candidate(b"new")))

    def test_lock_and_crash_cleanup(self):
        with self.assertRaises(RuntimeError):
            self.store.lock()
        a, b, c = self.candidate(), self.candidate(b"2"), self.candidate(b"3")
        self.store.promote(a)
        self.store.promote(b)
        self.store.clean()
        self.assertTrue(self.store.game(a).is_dir() and self.store.game(b).is_dir())
        self.assertFalse(self.store.game(c).exists())
        self.assertFalse(self.store.eligible(a["sha"]))
        self.assertTrue(self.store.eligible(c["sha"]))

    def test_offline_stage(self):
        self.store.promote(self.candidate())
        args = self.store.root / "loader" / release.ARGS
        args.parent.mkdir(parents=True)
        args.write_text("fake loader")
        with patch("manage.shutil.disk_usage", return_value=SimpleNamespace(free=1 << 40)):
            record = stage(self.store, self.publish(b"2"), None)
        self.assertTrue((self.store.game(record) / release.ARGS).exists())

    def test_authenticated_access_is_explicit_and_reversible(self):
        game = self.store.game(self.candidate())
        props = game / "server.properties"
        props.write_text("online-mode=false\nwhite-list=true\nenable-rcon=true\n")
        saved = game / "whitelist.json"
        saved.write_bytes(b'[{"name":"example"}]')
        for setting, flag in (("authenticated","false"), ("unknown","true"), ("authenticated","false")):
            with patch.dict("os.environ", {"EXILECRAFT_ACCESS":setting}):
                privacy(game)
            lines = props.read_text().splitlines()
            for key in ("white-list", "enforce-whitelist"):
                self.assertEqual([v for v in lines if v.startswith(key+"=")], [key+"="+flag])
            self.assertTrue({"online-mode=true","server-ip=127.0.0.1","enable-rcon=false",
                             "enable-query=false"}.issubset(lines))
            self.assertEqual(saved.read_bytes(), b'[{"name":"example"}]')

    def test_privacy(self):
        game = self.store.game(self.candidate())
        props = game / "server.properties"
        props.write_text("max-players=11\nserver-ip=0.0.0.0\nonline-mode=false\nenable-rcon=true\n")
        privacy(game)
        privacy(game)
        self.assertIn("max-players=11", props.read_text())
        self.assertNotIn("0.0.0.0", props.read_text())
        self.assertIn("online-mode=true", props.read_text())
        self.assertIn("server-ip=127.0.0.1", props.read_text())
        self.assertIn("white-list=true", props.read_text())
        self.assertIn("enable-rcon=false", props.read_text())
        self.assertIn("hostEnabled = false", (game / "config/e4mc/e4mc.toml").read_text())


class Operation(Fixture, unittest.IsolatedAsyncioTestCase):
    async def asyncSetUp(self):
        # The Linux harness uses a 64 MiB tmpfs. Low-space rejection has separate coverage.
        self.enterContext(patch("storage.shutil.disk_usage", return_value=SimpleNamespace(free=1 << 40)))
        async def fake(folder, lock, shutdown):
            return await Game.launch(folder, lock, shutdown, 0, [sys.executable, "-u", "-c", FAKE])
        self.s = Supervisor(self.store, self.lock, asyncio.Event(), fake)
        self.first = self.candidate()
        self.old = self.store.game(self.first)
        (self.old / "world/datapacks/extra.zip").write_bytes(b"extra")
        (self.old / "world/datapacks/exile-world/deleted").touch()
        (self.old / "world/level.dat").write_bytes(b"original")
        (self.old / "config/tune").write_bytes(b"local")
        (self.old / "whitelist.json").write_bytes(b'[{"name":"player"}]')
        (self.old / "ops.json").write_bytes(b"[]")
        self.store.promote(self.first)
        await self.s.start_active()

    async def asyncTearDown(self):
        if self.s.live:
            await self.s.live.stop()

    async def test_eula(self):
        self.assertEqual((self.store.root / "eula.txt").read_text().strip(), "eula=false")
        with self.assertRaisesRegex(ValueError,"EULA"):
            await serve(self.store, None, self.lock)

    async def test_first_probe_has_its_own_deadline(self):
        calls = []
        original = Game.players

        async def record(game, *args, **kwargs):
            calls.append(kwargs.get("timeout"))
            return await original(game, *args, **kwargs)

        with patch.object(Game, "players", record):
            await self.s.live.stop()
            await self.s.start_active()
            self.assertEqual(await self.s.live.players(), 0)
        self.assertEqual(calls, [180, None, None])

    async def test_success_and_manual_restore(self):
        self.contents["overrides/config/pinned"] = b"new"
        self.contents["overrides/config/tune"] = b"publisher"
        new = self.candidate(b"next")
        self.assertTrue(await self.s.switch(new, 0))
        self.assertTrue(self.s.gate.open)
        game = self.store.game(new)
        for name in ("world/level.dat", "whitelist.json", "ops.json", "config/tune"):
            self.assertEqual((game/name).read_bytes(), (self.old/name).read_bytes())
        self.assertTrue((game / "world/datapacks/extra.zip").exists())
        self.assertFalse((game / "world/datapacks/exile-world/deleted").exists())
        self.assertEqual((game / "config/pinned").read_bytes(), b"new")
        (game / "world/level.dat").write_bytes(b"later")
        await self.s.live.stop()
        self.s.live = None
        self.store.rollback()
        self.assertEqual(self.store.read()["active"], self.first)
        self.assertTrue(self.store.pause.exists())
        self.assertEqual((self.old / "world/level.dat").read_bytes(), b"original")

    async def test_failed_world_upgrade(self):
        broken = self.candidate(b"broken")
        await self.s.switch(broken, 0)
        self.assertEqual((self.store.game(broken) / "world/level.dat").read_bytes(), b"upgraded and broken")
        self.assertFalse(self.store.eligible(broken["sha"]))
        self.assertEqual(self.store.read()["active"], self.first)
        self.assertEqual((self.old / "world/level.dat").read_bytes(), b"original")
        self.assertEqual(await self.s.live.players(), 0)
        self.assertTrue(self.s.gate.open)

    async def test_no_save(self):
        (self.old / "unclean").touch()
        with self.assertRaisesRegex(RuntimeError, "Unconfirmed"):
            await self.s.switch(self.candidate(b"next"), 0)
        self.assertEqual(self.store.read()["active"], self.first)
        self.assertTrue(self.store.pause.exists())

    async def test_busy_unknown_join_or_paused(self):
        candidate = self.candidate(b"next")
        before = self.s.live
        (self.old / "players").write_text("1")
        self.assertFalse(await self.s.switch(candidate, 0))
        for answers in ([None], [0,1], [0,None]):
            with patch.object(before, "players", side_effect=answers):
                self.assertFalse(await self.s.switch(candidate, 0))
                self.assertTrue(self.s.gate.open)
        (self.old / "players").write_text("0")
        self.store.pause.touch()
        self.assertFalse(await self.s.switch(candidate, 0))
        self.assertIs(self.s.live, before)

    async def test_poll_applies_and_restarts_from_disk(self):
        await self.s.live.stop()
        self.s.live = None
        args = self.store.root / "loader" / release.ARGS
        args.parent.mkdir(parents=True)
        args.write_text("fake loader")
        sha, _ = self.publish(b"autoupdate")
        async def wait_for_switch():
            while self.store.read()["active"]["sha"] != sha:
                await asyncio.sleep(0.05)
            self.s.shutdown.set()
        async with asyncio.timeout(10):
            await asyncio.gather(self.s.run(str(self.feed), None, 60, 0), wait_for_switch())
        self.assertFalse(self.store.eligible(sha))
        self.assertEqual(self.store.read()["previous"], self.first)
        self.s.shutdown.clear()
        await self.s.start_active()
        self.assertEqual(await self.s.live.players(), 0)

    async def test_loopback_admission(self):
        async def echo(reader, writer):
            writer.write(await reader.read(4))
            await writer.drain()
            await reader.read()
            writer.close()
        async with await asyncio.start_server(echo, LOOPBACK, 0) as backend:
            gate = Gate(backend.sockets[0].getsockname()[1])
            async with await asyncio.start_server(gate.accept, LOOPBACK, 0) as listener:
                port = listener.sockets[0].getsockname()[1]
                reader, writer = await asyncio.open_connection(LOOPBACK, port)
                self.assertEqual(await asyncio.wait_for(reader.read(), 2), b"")
                writer.close()
                gate.open = True
                reader, writer = await asyncio.open_connection(LOOPBACK, port)
                writer.write(b"ping")
                self.assertEqual(await asyncio.wait_for(reader.readexactly(4), 2), b"ping")
                self.assertFalse(await gate.seal_if_idle(self.s.live, 0))
                writer.close()
                await writer.wait_closed()
                await asyncio.sleep(0.05)
                self.assertFalse(await gate.seal_if_idle(self.s.live, 300))
                self.assertTrue(await gate.seal_if_idle(self.s.live, 0))


if __name__ == "__main__":
    unittest.main()
