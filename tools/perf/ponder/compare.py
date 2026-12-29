from pathlib import Path
import sys

profile = sys.argv[1]
eager = {
    "com.github.ysbbbbbb.kaleidoscopecookery.compat.ponder.scenes.MillstoneScenes",
    "com.github.ysbbbbbb.kaleidoscopecookery.compat.ponder.scenes.RecipeItemScenes",
    "com.pedrorok.hypertube.ponder.scenes.SplitterScenes",
    "com.railwayteam.railways.ponder.scenes.ConductorScenes",
    "com.railwayteam.railways.ponder.scenes.TrainScenes",
    "com.simibubi.create.infrastructure.ponder.scenes.DeployerScenes",
    "com.simibubi.create.infrastructure.ponder.scenes.KineticsScenes",
    "com.simibubi.create.infrastructure.ponder.scenes.ProcessingScenes",
    "petrolpark.mc.library.compat.create.shared.content.kinetics.horseMill.ponder.HorseMillScenes",
    "petrolpark.mc.library.compat.create.shared.content.processing.blender.BlenderScenes",
    "petrolpark.mc.petrolsparts.content.kinetics.PetrolsPartsKineticsScenes",
    "rbasamoyai.createbigcannons.ponder.CannonCraftingScenes",
}
for mode in ("stock", "patch"):
    names = set(Path("classes-" + mode).read_text().splitlines())
    assert len(names) == 129
    log = Path(profile + "-" + mode + ".log").read_text()
    for step in ("BEGIN", "LINKED", "RESOLVED"):
        prefix, tail = log.split("\n" + step + "\n")
        seen = {line.split("] ")[-1].split(" source: ")[0] for line in prefix.splitlines() if " source: " in line}
        expected = names if step == "RESOLVED" or (step == "LINKED" and mode == "stock") else set()
        if mode == "patch" and step == "LINKED":
            expected = eager
        print(profile, mode, step, len(names & seen), "/", len(names))
        assert names & seen == expected, (names & seen) ^ expected
assert Path("classes-stock").read_bytes() == Path("classes-patch").read_bytes()
