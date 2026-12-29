from collections import Counter
from pathlib import Path
import re
import sys

entities = sys.argv[1] == "entities"
pieces = sys.argv[1] == "pieces"

stock, patch = [Path("targets-" + mode).read_text().splitlines() for mode in ("stock", "patch")]
assert stock == patch
names = {x.replace("/", ".") for x in stock}
eager = {x.replace("/", ".") for x in Path("eager").read_text().splitlines()}
if entities:
    links = Path("links-stock").read_text().splitlines()
    assert links == Path("links-patch").read_text().splitlines() and links
    linked = {x.replace("/", ".") for x in links}
    print("Early candidates", len(linked))
    living = Path("living-stock").read_text().splitlines()
    assert living == Path("living-patch").read_text().splitlines()
    assert linked == {x.replace("/", ".") for x in living} and len(linked) == 267
    assert eager == linked | {
        "com.hollingsworth.arsnouveau.common.entity.EntityWallSpell",
        "rbasamoyai.createbigcannons.cannon_control.carriage.CannonCarriageEntity",
        "rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity",
        "rbasamoyai.createbigcannons.munitions.autocannon.bullet.MachineGunProjectile",
        "vazkii.botania.common.entity.ManaPoolMinecartEntity",
    }
    assert len(names) == 480 and len(stock) == 484
elif pieces:
    assert len(names) == 195 and len(stock) == 195
    assert eager == {
        "com.aetherteam.aether.world.structurepiece.bronzedungeon.BronzeBossRoom",
        "twilightforest.world.components.structures.HollowHillComponent",
        "twilightforest.world.components.structures.courtyard.CourtyardMain",
        "twilightforest.world.components.structures.finalcastle.FinalCastleMainComponent",
        "twilightforest.world.components.structures.finalcastle.FinalCastleWreckedTowerComponent",
        "twilightforest.world.components.structures.lichtowerrevamp.LichTowerWingRoom",
        "twilightforest.world.components.structures.minotaurmaze.MinotaurMazeComponent",
        "twilightforest.world.components.structures.mushroomtower.MushroomTowerMainComponent",
    }
else:
    assert len(names) == len(stock) == 580 and len(eager) == 5 and eager < names
for mode in ("stock", "patch"):
    loaded = set()
    jigsaw = False
    stages = []
    for line in Path(mode + ".log").read_text().splitlines():
        match = re.search(r"\[class,load\]\s+(\S+)", line)
        if match and match[1] == "twilightforest.world.components.structures.TwilightJigsawPiece":
            jigsaw = True
        if match and match[1] in names:
            loaded.add(match[1])
        if line in ("BEGIN", "REGISTERED", "ATTRIBUTES", "END"):
            if pieces:
                assert jigsaw == (line != "BEGIN")
            print(mode, line, len(loaded))
            stages.append(line)
            if line == "BEGIN":
                assert not loaded
            elif line == "ATTRIBUTES" and mode == "patch":
                assert entities and linked <= loaded and len(loaded) == 331
            elif line == "REGISTERED" and mode == "patch":
                if pieces:
                    assert eager <= loaded
                    peers = loaded - eager
                    assert all(x.startswith("twilightforest.world.components.structures.") for x in peers)
                    assert Counter(x.split(".")[-2] for x in peers) == {
                        "minotaurmaze": 22, "finalcastle": 16, "courtyard": 14,
                        "lichtower": 14, "mushroomtower": 4, "lichtowerrevamp": 2,
                    }
                    print("Indirect piece classes", len(peers))
                    continue
                if entities:
                    assert eager <= loaded and len(loaded) == 331
                    continue
                # The pinned Minetorio factory pulls in 20 peers. Ars Additions links its Ars Nouveau base.
                peers = {x for x in names if x.startswith("com.projectreddog.minetorio.")}
                others = loaded - eager
                assert eager <= loaded and len(others & peers) == 20
                assert others - peers == {"com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile"}
            else:
                assert loaded == names, names - loaded
    assert stages == ["BEGIN", "REGISTERED"] + (["ATTRIBUTES"] if entities else []) + ["END"]
