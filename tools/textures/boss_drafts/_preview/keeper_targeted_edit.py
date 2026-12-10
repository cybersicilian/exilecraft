from pathlib import Path
p=Path('foundry_keeper_chatgpt_build.py')
s=p.read_text()
start=s.index('"""'); end=s.index('"""',start+3)+3
s=s[:start]+'''"""Foundry Keeper targeted sheet correction (2026-12-09).

Done: preserve all protected geometry and rig contracts; round the tiered pot,
expose two 2.5 px eyes and replace the hanger with capped, sloping shoulders;
220-320 cubes, mirror-adjusted sheet cost <30000, two painted review rounds.

Plan: save a preview-only baseline; edit only vessel, eye/socket and shoulder
geometry; run all checks; paint/compare round 1; refine and paint/compare round 2;
validate JSON and compare every protected bone against the saved baseline.
Only the build script, its two JSON outputs and _preview/ may be written.
"""'''+s[end:]
pos=s.index('\n\nclass Model:')
s=s[:pos]+'''

def pot_ring(y: float, width: float, height: float,
             thickness: float = 0.75) -> list[dict]:
    """Eight connected box walls; recessed corner facets leave a stepped octagon.

    Unlike stepped_ring (also used by the unchanged ladle), corner blocks are
    short bridges, not large squares extending almost to the bounding corners.
    All tiers share z=-5.5 and use a one-pixel outer corner step.
    """
    x, z, cut, step = -width / 2, -5.5 - width / 2, 2.5, 1
    bridge = cut - step + thickness
    return [box(x + cut, y, z, width - 2 * cut, height, thickness),
            box(x + cut, y, z + width - thickness,
                width - 2 * cut, height, thickness),
            box(x, y, z + cut, thickness, height, width - 2 * cut),
            box(x + width - thickness, y, z + cut,
                thickness, height, width - 2 * cut)] + [
        box(cx, y, cz, bridge, height, bridge)
        for cx in (x + step, x + width - step - bridge)
        for cz in (z + step, z + width - step - bridge)]
'''+s[pos:]
s=s.replace('''[box(9.75, 50.5, -0.5, 4, 1.5, 4),
                            box(10.25, 52, 0, 3, 1, 3),
                            box(10.75, 53, 0.5, 2, 0.5, 2)]''','''[box(9.75, 50.5, -1, 4.5, 2, 5),
                            box(10.25, 52.5, -0.5, 3.5, 1, 4)]''')
s=s.replace('''                     box(-10, 51.5, 0.5, 20, 1, 2),''','')
needle='''    m.detail("chest_ribs", "shell",'''
s=s.replace(needle,'''    # Short trapezius steps meet the caps' inner faces; no through-bar.
    m.detail("shoulder_slopes", "shell", [
        box(x, y, 0.5, w, h, 2)
        for sign in (-1, 1)
        for a, y, w, h in ((1, 52.5, 4.5, 1.5), (5.5, 51.5, 4.25, 1.5))
        for x in (a if sign > 0 else -a - w,)], "cast_iron", "heat", "seams")
'''+needle)
a=s.index('def vessel(m: Model) -> None:');b=s.index('\n\ndef face_and_ladle',a)
s=s[:a]+'''def vessel(m: Model) -> None:
    # Three pale wall courses over the dark fourth tier: 8 -> 9.5 -> 11 -> 12.
    # The 13 px flared rim has 0.5 px overhang on the widest belly.
    pot = [box(-2.5, 41, -8, 5, 0.75, 5)]
    for y, width, height in ((43, 9.5, 3.5), (46.5, 11, 3.5), (50, 12, 3)):
        pot += pot_ring(y, width, height)
    m.fill("crucible", pot, "raw_clay")
    rim = pot_ring(53, 13, 1.5, 1)
    # Replace the front wall by two raised lip halves and its low notch bed.
    # Their projection is 0.5 px ahead of the rim's front at z=-12.
    rim[:1] = [box(-4, 53, -12, 3.5, 1.5, 1),
               box(0.5, 53, -12, 3.5, 1.5, 1),
               box(-0.5, 53, -12.5, 1, 0.5, 1.5)]
    m.detail("crucible_rim", "crucible", rim, "raw_clay", "chipped")
    m.detail("crucible_foot", "crucible", pot_ring(41, 8, 2, 1),
             "fired_clay", "soot")
    # A cross fills the octagonal cavity, stopping 0.5 px below the rim.
    m.fill("crucible_molten", [box(-2, 53.75, -11, 4, 0.25, 11),
                              box(-5.5, 53.75, -7.5, 11, 0.25, 4)], "ember", "glow")
    m.fill("spout_glow", [box(-0.5, 53.5, -12.25, 1, 0.25, 1.5),
                           box(-0.5, 53, -12.5, 1, 0.75, 0.25)], "ember", "glow")
    m.fill("crucible_seam", [box(2.75, 45.5, -10.5, 0.25, 1, 0.25),
                             box(3, 46.5, -11.25, 0.25, 2, 0.25),
                             box(3.25, 48.5, -11.25, 0.25, 1.5, 0.25),
                             box(3, 50, -11.75, 0.25, 1, 0.25)], "ember", "glow")
    hoops = []
    for y, width in ((44, 10.5), (49, 12)):
        hoops += pot_ring(y, width, 1, 0.75)
        # One rivet on each recessed corner, mirrored front and back.
        hoops += [box(x, y + 0.25, z, 0.5, 0.5, 0.5)
                  for x in (-width / 2 + 1, width / 2 - 1.5)
                  for z in (-5.5 - width / 2 + 0.5, -5.5 + width / 2 - 1)]
    m.fill("cradle", hoops, "copper", "rivets")
    m.detail("cradle_patina", "cradle", [box(-2, 44, -11, 1, 0.5, 0.25),
             box(1.5, 49, -11.75, 1, 0.5, 0.25)], "verdigris")
'''+s[b:]
a=s.index('    m.fill("visor",');b=s.index('    handle = ',a)
s=s[:a]+'''    # Shallow dark sockets sit on the face; the luminous plus is 0.25 proud.
    m.fill("visor", [box(x - 1.75, 59.25, -4, 3.5, 3.5, 0.5)
                     for x in (-2, 2)], "blackened_iron", "soot")
    m.fill("eyes", [box(x + dx, y, -4.25, w, h, 0.5)
                    for x in (-2, 2)
                    for dx, y, w, h in ((-0.75, 59.75, 1.5, 2.5),
                                        (-1.25, 60.25, 2.5, 1.5))], "ember", "glow")
'''+s[b:]
s=s.replace('assert span("left_pauldron") == [4, 3, 4]','assert span("left_pauldron") == [4.5, 3, 5]')
a=s.index('    assert span("crucible_rim")[0]');b=s.index('    inner = ',a)
s=s[:a]+'''    assert span("crucible_rim")[0] == 13
    assert span("crucible_foot")[0] == 8
    hoops = m.bones["cradle"]["cubes"]
    assert len(hoops) == 24 and {c["origin"][1] for c in hoops if c["size"][1] == 1} == {44, 49}
    assert bounds(m.bones["crucible_rim"]["cubes"])[1][1] == 54.5
    assert bounds(m.bones["crucible_foot"]["cubes"])[0][1] == 41
    molten = m.bones["crucible_molten"]["cubes"]
    assert len(molten) == 2 and all(c["size"][1] == 0.25 for c in molten)
    assert all(sum((c["origin"][1], c["size"][1])) == 54 for c in molten)
'''+s[b:]
s=s.replace('PASS details: 8x10x7 helmet, 12 px mouth, 11 px pot, raised molten surface','PASS details: 8x10x7 helmet, 13 px flared mouth, 8 px foot at y41, recessed melt')
p.write_text(s)
