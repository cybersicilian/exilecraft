#!/usr/bin/env python3
"""Unit tests for tools/progression/curve_graph.py (#3235): fluids, tech-mod stations, whole-pack uses,
and Curve certificate compaction soundness."""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import curve_graph as cg


def verify_like_curve(seed, uses, roads, parts, cert, mcert):
    """Exact Python mirror of curve/progression.curve's inputs_ready & parts_by_machine checks."""
    # certs_ok
    for n, (act, rank, how) in cert.items():
        if how is None:
            if seed.get(n, 99) > act:
                return False, f"bad seed cert for {n}: act {act} < seed {seed.get(n)}"
        else:
            if not (0 <= how < len(roads)):
                return False, f"road index out of range for {n}: {how}"
            _, out, _, ns = roads[how]
            if out != n:
                return False, f"road {how} outputs {out}, not {n}"
            for dep in ns:
                if dep not in cert:
                    return False, f"road {how} dep {dep} uncertified"
                da, dr, _ = cert[dep]
                if not (da <= act and dr < rank):
                    return False, f"road {how} dep {dep} ({da},{dr}) not below ({act},{rank})"
    # mcerts_ok
    for n, (act, k) in mcert.items():
        if not (0 <= k < len(roads)):
            return False, f"mcert road out of range for {n}: {k}"
        _, out, machine, ns = roads[k]
        if out != n or not machine:
            return False, f"mcert road {k} invalid for {n}: out={out}, machine={machine}"
        for dep in ns:
            if dep not in cert or cert[dep][0] > act:
                return False, f"mcert road {k} dep {dep} not certified by {act}"
    # uses_ok & parts_used_ok
    part_set = set(parts)
    for name, a, ns in uses:
        for dep in ns:
            if dep not in cert or cert[dep][0] > a:
                return False, f"use {name} (Act {a}) lacks {dep}"
            if dep in part_set and (dep not in mcert or mcert[dep][0] > a):
                return False, f"part {dep} has no machine road by Act {a} (use {name})"
    return True, "ok"


class CurveGraphTests(unittest.TestCase):
    def test_fluid_extraction_create_filling_and_mixing(self):
        filling = {
            "type": "create:filling",
            "ingredients": [
                {"item": "minecraft:glass_bottle"},
                {"type": "neoforge:single", "fluid": "oritech:still_diesel", "amount": 250},
            ],
            "results": [{"id": "test:diesel_bottle"}],
        }
        self.assertEqual(cg.results(filling), ["test:diesel_bottle"])
        self.assertEqual(
            cg.needs_of(filling, cg.station_of(filling["type"])[0]),
            ["create:spout", "fluid:oritech:still_diesel", "minecraft:glass_bottle"],
        )

        mixing = {
            "type": "create:mixing",
            "ingredients": [
                {"item": "garnished:peanut"},
                {"type": "fluid_stack", "fluid": "minecraft:water", "amount": 250},
            ],
            "results": [{"id": "createdieselgenerators:plant_oil", "amount": 250}],
        }
        self.assertEqual(cg.results(mixing), ["fluid:createdieselgenerators:plant_oil"])
        self.assertIn("fluid:minecraft:water", cg.needs_of(mixing))

    def test_fluid_extraction_oritech_tinkers_celestech(self):
        refinery = {
            "type": "oritech:refinery",
            "fluidInput": {"fluid": "#c:crude_oil"},
            "fluidOutputs": [
                {"fluid": "oritech:still_diesel", "amount": 500},
                {"fluid": "oritech:still_naphtha", "amount": 500},
            ],
            "ingredients": [{"item": "oritech:clay_catalyst_beads"}],
            "results": [],
        }
        self.assertEqual(cg.results(refinery), ["fluid:oritech:still_diesel", "fluid:oritech:still_naphtha"])
        needs = cg.needs_of(refinery, cg.station_of(refinery["type"])[0])
        self.assertEqual(needs, ["#fluid:c:crude_oil", "oritech:clay_catalyst_beads", "oritech:refinery_block"])

        casting = {
            "type": "tconstruct:casting_table",
            "cast": {"tag": "tconstruct:casts/multi_use/plate"},
            "fluid": {"tag": "tconstruct:molten_iron", "amount": 90},
            "result": {"tag": "c:plates/iron"},
        }
        self.assertIn("#fluid:tconstruct:molten_iron", cg.needs_of(casting, cg.station_of(casting["type"])[0]))

        pem = {
            "type": "celestech:pem_electrolyzer",
            "fluidos_entrada": [{"fluid": "minecraft:water", "amount": 100}],
            "fluidos_salida": [{"id": "chemlib:hydrogen_fluid", "amount": 100}],
        }
        self.assertEqual(cg.results(pem), ["fluid:chemlib:hydrogen_fluid"])
        self.assertEqual(
            cg.needs_of(pem, cg.station_of(pem["type"])[0]),
            ["celestech:pem_electrolyzer", "fluid:minecraft:water"],
        )

    def test_tech_mod_stations_not_act_0(self):
        self.assertEqual(cg.station_of("oritech:assembler"), (["oritech:assembler_block"], True))
        self.assertEqual(cg.station_of("immersiveengineering:blast_furnace"), (["immersiveengineering:blast_furnace"], True))
        self.assertEqual(cg.station_of("ae2:inscriber"), (["ae2:inscriber"], True))
        self.assertEqual(cg.station_of("celestech:plasma_arc_furnace"), (["celestech:plasma_arc_furnace"], True))
        # Unknown recipe type on a tech mod falls back to a mod station, never silent Act 0.
        st, mach = cg.station_of("oritech:some_future_machine")
        self.assertTrue(mach and st == ["oritech:assembler_block"])

    def test_fluid_chain_certification_and_compaction_soundness(self):
        seed = {
            "minecraft:glass_bottle": 0,
            "create:spout": 0,
            "oritech:refinery_block": 7,
            "oritech:clay_catalyst_beads": 7,
            "#fluid:c:crude_oil": 7,
            "create:mechanical_press": 1,
            "minecraft:iron_ingot": 1,
        }
        roads = [
            ("r_unused", "unused:junk", False, ("minecraft:iron_ingot",)),
            ("r_press_plate", "#c:plates/iron", True, ("create:mechanical_press", "minecraft:iron_ingot")),
            ("r_refine", "fluid:oritech:still_diesel", True,
             ("#fluid:c:crude_oil", "oritech:clay_catalyst_beads", "oritech:refinery_block")),
            ("r_fill", "test:diesel_bottle", True,
             ("create:spout", "fluid:oritech:still_diesel", "minecraft:glass_bottle")),
        ]
        uses_ok = [
            ("u_diesel", 7, ["create:spout", "fluid:oritech:still_diesel", "minecraft:glass_bottle"]),
            ("u_plate", 1, ["#c:plates/iron"]),
        ]
        parts = ["#c:plates/iron"]
        all_names = sorted(
            set(seed) | {n for _, _, ns in uses_ok for n in ns}
            | {o for _, o, _, _ in roads} | {n for *_, ns in roads for n in ns} | set(parts)
        )
        cert, mcert = cg.certify(seed, roads, all_names)
        # Diesel fluid must not certify before Act 7 (refinery + crude oil)
        self.assertEqual(cert["fluid:oritech:still_diesel"][0], 7)
        self.assertEqual(cert["test:diesel_bottle"][0], 7)
        self.assertEqual(mcert["#c:plates/iron"][0], 1)

        # Compact must drop unused road and still pass Curve's verification rules
        names, c_roads, c_cert, c_mcert = cg.compact(seed, uses_ok, roads, parts, cert, mcert)
        self.assertNotIn("unused:junk", names)
        self.assertLess(len(c_roads), len(roads))
        ok, msg = verify_like_curve(seed, uses_ok, c_roads, parts, c_cert, c_mcert)
        self.assertTrue(ok, msg)

        # Trying to use diesel at Act 6 must fail Curve's check
        uses_too_early = [("u_diesel_early", 6, ["create:spout", "fluid:oritech:still_diesel", "minecraft:glass_bottle"])]
        ok_early, _ = verify_like_curve(seed, uses_too_early, c_roads, parts, c_cert, c_mcert)
        self.assertFalse(ok_early)


if __name__ == "__main__":
    unittest.main()
