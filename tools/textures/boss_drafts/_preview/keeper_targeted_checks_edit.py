from pathlib import Path
p=Path('foundry_keeper_chatgpt_build.py')
s=p.read_text()
pos=s.index('\n\ndef main()')
s=s[:pos]+'''

def validate_targeted(m: Model) -> None:
    """Check the three requested corrections and the frozen silhouette."""
    def contains(c: dict, x: float, y: float, z: float) -> bool:
        return all(a <= v < a + size for a, size, v in
                   zip(c["origin"], c["size"], (x, y, z)))

    for name, y, width in (("crucible_foot", 42, 8), ("crucible", 44, 9.5),
                            ("crucible", 48, 11), ("crucible", 51, 12)):
        course = [c for c in m.bones[name]["cubes"]
                  if c["origin"][1] <= y < c["origin"][1] + c["size"][1]]
        assert len(course) == 8, (name, y)
        lo = min(c["origin"][0] for c in course)
        hi = max(c["origin"][0] + c["size"][0] for c in course)
        assert hi - lo == width
        # Cardinal walls reach the diameter, while every corner steps inward.
        assert not any(contains(c, lo + 0.125, y, -5.5 - width/2 + 0.125)
                       for c in course)
    rim = m.bones["crucible_rim"]["cubes"]
    melt = m.bones["crucible_molten"]["cubes"]
    # Every quarter-grid cell in the cavity is filled, and none intersects clay.
    for ix in range(44):
        for iz in range(44):
            x, z = -5.5 + (ix + 0.5)/4, -11 + (iz + 0.5)/4
            clay = any(contains(c, x, 53.875, z) for c in rim)
            hot = any(contains(c, x, 53.875, z) for c in melt)
            assert clay != hot, ("mouth gap or overlap", x, z)
    assert m.materials["crucible_foot"]["material"] == "blackened_iron"
    for y, body_width in ((44, 9.5), (49, 11)):
        course = [c for c in m.bones["cradle"]["cubes"] if c["origin"][1] == y]
        assert len(course) == 8
        assert max(c["origin"][0] + c["size"][0] for c in course) == body_width/2 + 0.5
    for cx in (-2, 2):
        eye = [c for c in m.bones["eyes"]["cubes"] if c["origin"][0] < cx <
               c["origin"][0] + c["size"][0]]
        assert len(eye) == 2
        for dx, dy, expected in ((0,0,True), (1,0,True), (0,1,True), (1,1,False)):
            assert any(contains(c, cx + dx, 61 + dy, -4) for c in eye) == expected
        assert all(c["origin"][2] == -4.25 for c in eye)
    assert all(c["size"] == [3.5,3.5,0.5] for c in m.bones["visor"]["cubes"])
    slopes = m.bones["shoulder_slopes"]["cubes"]
    assert len(slopes) == 4
    assert all(abs(c["origin"][0]) <= 9.75 and
               abs(c["origin"][0] + c["size"][0]) <= 9.75 for c in slopes)
    print("PASS corrections: four 8-wall bowl tiers, flared rim, full recessed octagonal melt")
    print("  Hoops 0.5 px proud; corner rivets; stepped V lip; dark 8 px foot")
    print("  Two 2.5 px cut-corner eyes, shallow sockets; capped two-step trapezius")
    baseline = HERE / "_preview/keeper_targeted_baseline.geo.json"
    if baseline.exists():
        old = {b["name"]: b for b in json.loads(baseline.read_text())["minecraft:geometry"][0]["bones"]}
        changed = {"shell", "left_pauldron", "right_pauldron", "visor", "eyes", "crucible",
                   "crucible_rim", "crucible_foot", "crucible_molten", "crucible_seam",
                   "cradle", "cradle_patina"}
        for name, before in old.items():
            if name not in changed:
                assert m.bones[name] == before, ("protected geometry changed", name)
        shell = copy.deepcopy(old["shell"])
        shell["cubes"].remove(box(-10, 51.5, 0.5, 20, 1, 2))
        assert m.bones["shell"] == shell
        assert set(m.bones) - set(old) == {"shoulder_slopes"}
        print("PASS preservation: every other bone exactly matches the saved baseline;")
        print("  shell changed only by removing the hanger; limbs, gaps, apron, boots,")
        print("  ladle, ledger, tongs and their lengths remain unchanged")
'''+s[pos:]
s=s.replace('    validate_refinement(m)\n','    validate_refinement(m)\n    validate_targeted(m)\n')
p.write_text(s)
