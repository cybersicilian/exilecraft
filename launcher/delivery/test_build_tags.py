"""Exercise tag creation, readback and refusal against a disposable bare remote."""
import contextlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import build_tags as tags


class BuildTags(unittest.TestCase):
    def setUp(self):
        tmp=self.enterContext(tempfile.TemporaryDirectory())
        self.enterContext(contextlib.chdir(tmp))
        self.enterContext(patch.object(tags,"REMOTE",str(Path(tmp)/"remote.git")))
        tags.git("init","-q","--bare",tags.REMOTE)
        tags.git("init","-q")
        for key,value in [("user.name","Builder"),("user.email","builder@example.invalid"),
                          ("commit.gpgsign","false"),("tag.gpgsign","false")]:
            tags.git("config",key,value)
        tags.git("commit","-q","--allow-empty","-m","fixture")
        self.sha=tags.git("rev-parse","HEAD")

    def test_pack(self):
        args=("0.1.0-alpha.1","a"*64,["Watch the tide."])
        with self.assertRaises(ValueError):
            tags.ensure_tag(*args,manifest="b"*64)
        name=tags.ensure_tag(*args,manifest="b"*64,source=self.sha)
        self.assertEqual(name,"modpack-v0.1.0-alpha.1")
        self.assertEqual(tags.ensure_tag(*args,manifest="b"*64),name)
        for archive,manifest in [("c","b"),("a","c")]:
            with self.assertRaises(ValueError):
                tags.ensure_tag(args[0],archive*64,[],manifest=manifest*64,source=self.sha)
        self.assertEqual(tags.git("rev-parse",name+"^{commit}"),self.sha)

    def test_launcher(self):
        args=("1.2.0","b"*64,["Open the new menu."])
        tag=tags.ensure_tag(*args,build=108,source=self.sha)
        self.assertEqual(tag,"launcher-v1.2.0-b108")
        tags.git("commit","-q","--allow-empty","-m","unrelated")
        with self.assertRaises(ValueError):
            tags.ensure_tag(*args,build=108,source=tags.git("rev-parse","HEAD"))
        with self.assertRaises(ValueError):
            tags.ensure_tag(*args,build=109,source="HEAD")
        with self.assertRaises(ValueError):
            tags.name("../main",108)

    def test_lightweight(self):
        tags.git("tag","launcher-v1.1.1-b12")
        with self.assertRaises(ValueError):
            tags.ensure_tag("1.1.1","b"*64,["Try the launcher."],build=12,source=self.sha)


if __name__=="__main__":
    unittest.main()
