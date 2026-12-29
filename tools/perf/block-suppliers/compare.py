from pathlib import Path
import re

stock, patch = [Path("targets-" + mode).read_text().splitlines() for mode in ("stock", "patch")]
assert stock == patch
names = {x.replace("/", ".") for x in stock}
eager = {x.replace("/", ".") for x in Path("eager").read_text().splitlines()}
assert len(names) == len(stock) == 580 and len(eager) == 5 and eager < names
for mode in ("stock", "patch"):
    loaded = set()
    stages = []
    for line in Path(mode + ".log").read_text().splitlines():
        match = re.search(r"\[class,load\]\s+(\S+)", line)
        if match and match[1] in names:
            loaded.add(match[1])
        if line in ("BEGIN", "REGISTERED", "END"):
            print(mode, line, len(loaded))
            stages.append(line)
            if line == "BEGIN":
                assert not loaded
            elif line == "REGISTERED" and mode == "patch":
                # The pinned Minetorio factory pulls in 20 peers. Ars Additions links its Ars Nouveau base.
                peers = {x for x in names if x.startswith("com.projectreddog.minetorio.")}
                others = loaded - eager
                assert eager <= loaded and len(others & peers) == 20
                assert others - peers == {"com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile"}
            else:
                assert loaded == names, names - loaded
    assert stages == ["BEGIN", "REGISTERED", "END"]
