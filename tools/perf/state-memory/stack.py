"""Build a state-only Mixin replay from the .7 Compact operator control."""
import hashlib
import json
from pathlib import Path
import re
import sys
from zipfile import ZipFile

PIN = "5724fe596b2bd2c7b5c0f675cf9cd15566115b2a3f91c24a886ed312d4d33760"
ORDER = "73a218a2be357e2df8c8128ac7f94fbae582d4d9f86d85994cded0bdb9a12d23"
MIXING = re.compile(r"Mixing (\S+) from (\S+) into net\.minecraft\.world\.level\.block\.state\."
                    r"(BlockBehaviour\$BlockStateBase|BlockState|StateHolder)$", re.M)


def prepare(game, out):
    data = (game.parent / ".content.json").read_bytes()
    if hashlib.sha256(data).hexdigest() != PIN:
        raise ValueError("use the pinned .7 Compact control")
    manifest = json.loads(data)
    hashes = {entry["path"]: ("sha512", entry["hashes"]["sha512"]) for entry in manifest["files"]}
    hashes.update({name: ("sha256", digest) for name, digest, _ in manifest["overrides"]})
    matches = MIXING.findall((game / "logs/debug.log").read_text(errors="replace"))
    ordered = "\n".join(f"{target} {name} {config}" for name, config, target in matches)
    if hashlib.sha256(ordered.encode()).hexdigest() != ORDER:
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
            if jar.name in nested:
                child = nested[jar.name]
                [entry] = [n for n in archive.namelist() if n.endswith("/" + child)]
                (out / child).write_bytes(archive.read(entry))
                include(out / child)
        include(jar)

    groups = {}
    for name, config, _ in matches:
        groups.setdefault(providers[config], []).append(name)
    # Add only .8 hooks that touch this hierarchy. CheckTraits invokes the final layout pass.
    groups["com.cybersicilian.exile_core.mixin.compat"] = [
        "neoforge.StateIdMixin", "sable.SharedPhysicsMixin", "ferritecore.ShapeCacheMixin", "neoforge.StateSlotsMixin",
        "neoforge.StateTraitsMixin"]
    for i, (package, hooks) in enumerate(groups.items()):
        mini = dict(required=True, package=package, mixins=hooks, minVersion="0.8", compatibilityLevel="JAVA_21")
        (out / f"stack-{i:02}.json").write_text(json.dumps(mini))
    (out / "stack.cp").write_text(":".join(jars))
    print(f"Verified {len(matches)} installed state mixins and {len(jars)} dependency archives")


if __name__ == "__main__":
    prepare(Path(sys.argv[1]), Path(sys.argv[2]))
