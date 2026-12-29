"""Use real multipart selector counts and shared application groups from pinned resources."""
from collections import Counter
import hashlib
import json
from pathlib import Path
import sys
import tomllib
from zipfile import ZipFile

root, game, out = map(Path, sys.argv[1:])


def pinned(mod):
    pin = tomllib.loads((root / "pack/mods" / (mod + ".pw.toml")).read_text())
    path = game / "mods" / pin["filename"]
    with path.open("rb") as f:
        spec = pin["download"]
        if hashlib.file_digest(f, spec["hash-format"]).hexdigest() != spec["hash"]:
            raise ValueError("Changed dependency " + mod)
    return path


cfg = tomllib.loads((game / 'config/ferritecore-mixin.toml').read_text())
assert cfg['cacheMultipartPredicates'] and cfg['multipartDeduplication']
ferrite = pinned('ferrite-core')
assert ferrite.name == 'ferritecore-7.0.3-neoforge.jar'
assert pinned('modernfix').name == 'modernfix-neoforge-5.28.0+mc1.21.1.jar'
(out / 'jar').write_text(str(ferrite))
with ZipFile(ferrite) as z:
    config = json.loads(z.read('ferritecore.dedupmultipart.mixin.json'))
hooks = ['MixinMultipartBuilder', 'MixinMultipartModel']
assert config['client'] == hooks
(out / 'base.json').write_text(json.dumps(dict(required=True, package=config['package'],
                                             minVersion='0.8', compatibilityLevel='JAVA_21', mixins=hooks)))
core = json.loads(Path('mods/exile-core/src/main/resources/exile_core.compat.mixins.json').read_text())
hooks = ['ferritecore.MultipartIndexMixin', 'ferritecore.MultipartReloadMixin']
for hook in hooks:
    assert core["client"].count(hook) == 1 and hook not in core["mixins"]
data = {k: core[k] for k in ('required', 'minVersion', 'package', 'plugin', 'compatibilityLevel')}
(out / 'trial.json').write_text(json.dumps(dict(data, mixins=hooks)))

resources = root / 'mods/exile-core/build/moddev/artifacts'
vanilla = resources / 'neoforge-21.1.267-client-extra-aka-minecraft-resources.jar'
mods = ('amendments', 'chipped', 'create', 'framedblocks', 'macaws-fences-and-walls', 'supplementaries')
sources = [vanilla] + [pinned(mod) for mod in mods]
rows = []
children = {}
counts = Counter()
for source in sources:
    with ZipFile(source) as z:
        for name in sorted(z.namelist()):
            if not (name.startswith('assets/') and '/blockstates/' in name and name.endswith('.json')):
                continue
            raw = z.read(name)
            if b'"multipart"' not in raw:
                continue
            parts = json.loads(raw)['multipart']
            if not parts:
                continue
            row = []
            for part in parts:
                key = json.dumps(part['apply'], sort_keys=True, separators=(',', ':'))
                row.append(str(children.setdefault(key, len(children))))
            rows.append(' '.join(row))
            counts[source.name] += 1
payload = '\n'.join(rows) + '\n'
assert len(counts) == len(sources)
print('source counts', dict(counts))
digest = hashlib.sha256(payload.encode()).hexdigest()
assert digest == "0b61893423a15ef97953f9feb4af3c682ccc893289607e1439a5a157b1c34cab", digest
print('groups', len(rows), 'applications', len(children), 'digest', digest)
(out / 'models').write_text(payload)
