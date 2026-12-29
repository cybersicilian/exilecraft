"""Build a state-only Mixin replay from recorded Compact control and Light pilot orders."""
import hashlib
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

PIN = "5724fe596b2bd2c7b5c0f675cf9cd15566115b2a3f91c24a886ed312d4d33760"
ORDER = "73a218a2be357e2df8c8128ac7f94fbae582d4d9f86d85994cded0bdb9a12d23"
LIGHT = "99e7c49eea6e8bdc838b47be1a88255f60cc7042303c2e0398be74e5d75a8f62"
LIGHT_ORDER = "19d66a01f2959bbd3e9da92816367950abd305c408a05c69d09c0a36346cd56a"
MIXING = re.compile(r"Mixing (\S+) from (\S+) into net\.minecraft\.world\.level\.block\.state\."
                    r"(BlockBehaviour\$BlockStateBase|BlockState|StateHolder)$", re.M)


def read_pins(data):
    manifest = json.loads(data)
    pins = {entry["path"]: ("sha512", entry["hashes"]["sha512"]) for entry in manifest["files"]}
    pins.update({name: ("sha256", digest) for name, digest, _ in manifest["overrides"]})
    return pins


def published(directory, out):
    manifest = (directory / "manifest.json").read_bytes()
    if hashlib.sha256(manifest).hexdigest() != "69531844ea992b77a791329cb9f1b63aa7f716d536911a738040f20cad726aaa":
        raise ValueError("expected the published Nightly .8 client")
    pins = read_pins(manifest)
    with ZipFile(directory / "Nightly.mrpack") as pack:
        for name in ("exile_core.jar", "exile_compat.jar"):
            key = "mods/" + name
            blob = pack.read("overrides/" + key)
            if pins[key] != ("sha256", hashlib.sha256(blob).hexdigest()):
                raise ValueError(f"changed .8 archive {name}")
            (out / name).write_bytes(blob)
    return pins


def prepare(game, out, nightly=None):
    data = (game.parent / ".content.json").read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    light = digest == LIGHT
    if digest != PIN and not (light and nightly):
        raise ValueError("use the .7 Compact control or the Light pilot with the published .8 directory")
    hashes = read_pins(data)
    pins = published(nightly, out) if nightly else None
    swapped = set()
    matches = MIXING.findall((game / "logs/debug.log").read_text(errors="replace"))
    ordered = "\n".join(f"{target} {name} {config}" for name, config, target in matches)
    if hashlib.sha256(ordered.encode()).hexdigest() != (LIGHT_ORDER if light else ORDER):
        raise ValueError("different state mixins or load order, review the log before replaying")
    wanted = {config for _, config, _ in matches}
    providers = {}
    jars = []

    def include(jar):
        with ZipFile(jar) as source:
            for config in wanted.intersection(source.namelist()):
                if config in providers:
                    raise ValueError(f"duplicate config {config}")
                package = re.search(rb'"package"\s*:\s*"([^"]+)"', source.read(config))[1].decode()
                providers[config] = package
        jars.append(str(jar))

    nested = {"artifacts-neoforge-13.2.5.jar": "expandability-neoforge-12.0.0.jar",
              "l2library-3.0.10.jar": "l2core-3.0.9+1.jar"}
    for jar in sorted((game / "mods").glob("*.jar")):
        key = "mods/" + jar.name
        if key not in hashes:
            continue
        with ZipFile(jar) as archive:
            if jar.name not in nested and wanted.isdisjoint(archive.namelist()):
                continue
            algorithm, digest = hashes[key]
            with jar.open("rb") as stream:
                if hashlib.file_digest(stream, algorithm).hexdigest() != digest:
                    raise ValueError(f"changed dependency {key}")
            if pins is not None and hashes[key] != pins.get(key):
                if jar.name not in ("exile_core.jar", "exile_compat.jar"):
                    raise ValueError(f"unreviewed .8 provider {key}")
                # The log fixes .7 order. Require identical provider classes in the
                # two replacement archives before replaying this order on .8.
                replacement = out / jar.name
                with ZipFile(replacement) as newer:
                    for name, config, _ in matches:
                        if config not in archive.namelist():
                            continue
                        package = re.search(rb'"package"\s*:\s*"([^"]+)"', archive.read(config))[1].decode()
                        target = (package + "." + name).replace(".", "/") + ".class"
                        if archive.read(target) != newer.read(target):
                            raise ValueError(f"changed .8 mixin {target}")
                swapped.add(jar.name)
                jar = replacement
            if jar.name in nested:
                child = nested[jar.name]
                [entry] = [n for n in archive.namelist() if n.endswith("/" + child)]
                (out / child).write_bytes(archive.read(entry))
                include(out / child)
        include(jar)

    if nightly:
        if swapped != {"exile_core.jar", "exile_compat.jar"} or len(jars) != (27 if light else 28):
            raise ValueError("incomplete .8 state provider set")
        print("Pinned .8 providers, replaying", "Light pilot" if light else ".7", "order")
    groups = {}
    for name, config, _ in matches:
        groups.setdefault(providers[config], []).append(name)
    # The Light pilot already applied these three. Keep the logged order within
    # their package. CheckTraits invokes the final layout passes separately.
    compat = groups.setdefault("com.cybersicilian.exile_core.mixin.compat", [])
    hooks = ["neoforge.StateIdMixin", "sable.SharedPhysicsMixin", "ferritecore.ShapeCacheMixin"]
    if light:
        if sorted(compat) != sorted(hooks):
            raise ValueError("changed Light state hooks")
    else:
        compat.extend(hooks)
    compat.extend(["neoforge.StateSlotsMixin", "neoforge.StateTraitsMixin"])
    for i, (package, hooks) in enumerate(groups.items()):
        mini = dict(required=True, package=package, mixins=hooks, minVersion="0.8", compatibilityLevel="JAVA_21")
        (out / f"stack-{i:02}.json").write_text(json.dumps(mini))
    (out / "stack.cp").write_text(":".join(jars))
    print(f"Verified {len(matches)} installed state mixins and {len(jars)} dependency archives")


if __name__ == "__main__":
    prepare(Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]) if len(sys.argv) > 3 else None)
