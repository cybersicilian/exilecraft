from pathlib import Path
import re

a, b = [Path("targets-" + mode).read_text().splitlines() for mode in ("stock", "patch")]
assert a == b and len(a) == 303
screens = {name.replace("/", ".") for name in a}
eager = {"com.brandon3055.draconicevolution.client.gui.GeneratorGui$Screen",
         "com.aetherteam.aether.client.gui.screen.inventory.AetherAccessoriesScreen"}
assert len(screens) == 298 and not screens & eager
screens.update(eager)
for mode in ("stock", "patch"):
    seen = set()
    stages = []
    for line in Path(mode + ".log").read_text().splitlines():
        match = re.search(r"\[class,load\]\s+(\S+)", line)
        if match and match[1] in screens:
            seen.add(match[1])
        if line in ("BEGIN", "REGISTERED", "FIRST", "END"):
            stages.append(line)
            print(mode, line, len(seen))
            if line == "BEGIN":
                assert not seen
            elif line == "REGISTERED" and mode == "patch":
                assert seen == eager
            elif line == "FIRST":
                assert seen == eager | {a[0].replace("/", ".")}
            else:
                assert seen == screens, screens - seen
    assert stages == (["BEGIN", "REGISTERED", "FIRST", "END"] if mode == "patch" else ["BEGIN", "REGISTERED", "END"])
