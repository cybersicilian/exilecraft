#!/usr/bin/env python3
"""Compare guide and machine units and exercise measurement mixins offline with Java 21 and the pinned client jars.

Run python3 -B tools/lang/check_readouts.py [path/to/mods] after the normal moddev setup.
Reuses the frame checks' isolated Mixin service. No client, world, Gradle job or jar changes.
"""
import argparse
import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

import physical_units

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/progression"))
from repo_paths import PACK_RUN  # noqa: E402

CORE = ROOT / "mods/exile-core"
JAVA = CORE / "src/main/java/com/cybersicilian/exile_core"
DEV = CORE / "build/moddev"
UNITS = ROOT / "libs/exile-rules/src/main/java/com/cybersicilian/exile/rules/units"
# Only run the named measurement hooks. Loading the pack's normal plugin would require FML.
HOOKS = {
    "core": ("ui.MeasuredComponentMixin", "ui.MeasuredStringMixin"),
    "mods": (
        "MeasuredLabelsMixin", "ae2.PowerFormatMixin", "ae2.PowerToolbarMixin",
        "ae2.EnergyThresholdMixin", "ae2.ThresholdStepsMixin", "advanced.CircuitUnitsMixin",
        "brandonscore.ItemChargeMixin", "brandonscore.ChargeBarMixin",
        "celestech.WikiMeasurementsMixin", "celestech.FoundryTemperatureMixin",
        "create.GeneratorPowerReadoutMixin", "create.ShaftReadoutMixin", "create.DisplayPowerMixin",
        "draconicevolution.client.CoreStorageView", "draconicevolution.client.CoreDisplayMixin",
        "draconicevolution.client.ModuleEnergyMixin", "draconicevolution.client.ShieldPowerMixin",
        "jade.EnergyViewMixin", "oritech.AddonEnergyMixin", "oritech.BoilerRateMixin",
        "propulsion.FuelYieldMixin", "superbwarfare.VehicleSpeedMixin", "vitae.RoutingEnergyMixin",
        "voltaic.VoltaicUnitsMixin",
    ),
}


def sources(out):
    yield ROOT / "tools/perf/frames/OfflineMixin.java"
    yield ROOT / "mods/oritech/common/src/main/java/rearth/oritech/util/EnergyUnits.java"
    yield Path(__file__).with_name("CheckReadouts.java").resolve()
    for name in ("EnergyUnits", "PhysicalUnits", "FluidFuel"):
        yield UNITS / f"{name}.java"
    for name in ("EnginePower", "TravelSpeed", "ae2/NetworkEnergy", "MeasuredLabels", "MonitorCaptions"):
        yield JAVA / "compat" / f"{name}.java"
    for name in ("MeasuredTranslation", "MeasuredLiterals", "JoinedReadout", "RoutingEntry"):
        yield JAVA / "ui/client" / f"{name}.java"
    for side, file in (("core", "exile_core"), ("mods", "exile_core.compat")):
        config = json.loads((CORE / f"src/main/resources/{file}.mixins.json").read_text())
        small = {k: config[k] for k in ("required", "package", "minVersion", "compatibilityLevel")}
        for hook in HOOKS[side]:
            group = "mixins" if hook in ("create.ShaftReadoutMixin", "create.GeneratorPowerReadoutMixin") else "client"
            if config[group].count(hook) != 1:
                raise ValueError(f"Missing or misplaced {hook} in {file}")
            name = config["package"] + "." + hook
            yield CORE / "src/main/java" / (name.replace(".", "/") + ".java")
        (out / f"readout-{side}.json").write_text(json.dumps(dict(small, mixins=HOOKS[side])))


def guide_scales():
    """Include the neighbouring integers where floating-point conversion can change a prefix."""
    units = ("FE", "FE/t", "SU", "mB/t", "items/t", "ticks")
    points = set(range(101)) | {2**63 - 1}
    boundaries = {2**i for i in range(1, 63)} | {10**i for i in range(1, 19)}
    watts = physical_units.JOULES_PER_FE * physical_units.TICKS_PER_SECOND
    boundaries.update(1000**i // watts for i in range(2, len(physical_units.PREFIXES)))
    for boundary in boundaries:
        points.update(boundary + step for step in (-1, 0, 1))
    for n in sorted(points):
        yield "\t".join([str(n), *(physical_units.display(f"{n} {unit}") for unit in units)])


def check(mods, out):
    (out / "scales.tsv").write_text("\n".join(guide_scales()) + "\n", encoding="utf-8")
    services = out / "META-INF/services"
    services.mkdir(parents=True)
    for name, impl in (("IMixinService", "OfflineMixin"), ("IGlobalPropertyService", "OfflineMixin$Properties")):
        (services / f"org.spongepowered.asm.service.{name}").write_text(impl + "\n")
    gradle = Path(os.environ.get("GRADLE_USER_HOME", Path.home() / ".gradle")) / "caches/modules-2/files-2.1"
    paths = [out, *sorted((DEV / "artifacts").glob("*-merged.jar")), *sorted((CORE / "build").glob("create-*/*.jar"))]
    paths.extend((DEV / "gameTestServerLegacyClasspath.txt").read_text().splitlines())
    paths.extend(gradle.glob("io.github.llamalad7/mixinextras-neoforge/0.5.5/*/mixinextras-neoforge-0.5.5.jar"))
    paths.extend(sorted(mods.resolve().glob("*.jar")))
    classpath = os.pathsep.join(map(str, paths))
    subprocess.run(["javac", "-J-Xmx1024m", "--release", "21", "-proc:none", "-processorpath", out,
                    "-sourcepath", out, "-d", out, "-cp", classpath, *sources(out)], cwd=out, check=True)
    java = ["java", "-Xmx1400m", "-cp"]
    subprocess.run([*java, classpath, "CheckReadouts", "weave"], cwd=out, check=True)
    subprocess.run([*java, "woven" + os.pathsep + classpath, "CheckReadouts", "display"], cwd=out, check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mods", type=Path, nargs="?", default=Path(PACK_RUN) / "client/mods")
    with TemporaryDirectory(prefix="exile-readouts-") as temp:
        check(parser.parse_args().mods, Path(temp))
