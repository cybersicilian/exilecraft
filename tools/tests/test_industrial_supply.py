"""Act 7 production balances at 20 TPS, before speed or jobs upgrades."""
import json
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "datapacks/exile-progression/data"
CORE = ROOT / "mods/exile-core/src/main/resources/data/exile_core/exile"
sys.path.insert(0, str(ROOT / "tools/progression"))
import curve_graph
import recipe_rules


def read(path):
    return json.loads(path.read_text(encoding="utf-8"))


def spec(machine):
    return read(CORE / f"multiblocks/{machine}.json")["properties"]


ROUTES = {r["sample"]: r for r in spec("catalytic_plant")["catalysis"]["routes"]}


def demand(route, resource):
    """Include upstream plant batches for every unit consumed by the final plant."""
    total = route["mb"] if resource == "resonance" else 0
    feed = route["feed"]
    if feed == resource:
        total += route["units"]
    elif feed in ROUTES:
        upstream = ROUTES[feed]
        total += demand(upstream, resource) * route["units"] / upstream["amount"]
    return total


def peak(resource):
    return max(demand(r, resource) * 1200 / r["ticks"] for r in ROUTES.values())


class IndustrialSupply(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rules = recipe_rules.load()

    def recipe(self, path, machine):
        file = DATA / f"oritech/recipe/{path}.json"
        r = read(file)
        self.assertFalse(self.rules.removes(recipe_rules.recipe_id(file, DATA), r))
        self.assertEqual(curve_graph.station_of(r["type"]), (["oritech:" + machine + "_block"], True))
        ids = curve_graph.needs_of(r) + curve_graph.results(r)
        mods = {i.removeprefix("fluid:").split(":")[0] for i in ids} | {"oritech"}
        self.assertCountEqual(r["neoforge:conditions"], [
            {"type": "neoforge:mod_loaded", "modid": mod} for mod in mods - {"minecraft"}])
        return r

    def test_act_seven_machines(self):
        gates = {r["id"]: r for r in read(CORE / "progression/late-tech.json")["entries"]}
        for name in ("foundry_block", "fragment_forge_block", "centrifuge_block", "machine_fluid_addon"):
            gate = gates["oritech:" + name]
            self.assertEqual((gate["act"], gate["change"], gate["skill"], gate["level"]),
                             (7, "gate", "engineering", 46))

    def test_resonance_covers_the_entire_largest_chain(self):
        extract = self.recipe("centrifuge/fluid/liquid_resonance", "centrifuge")
        chill = read(DATA / "oritech/recipe/cooler/resonium_dust.json")
        self.assertEqual(extract["ingredients"], [{"item": "ars_nouveau:sourceberry_bush"}])
        self.assertEqual(extract["fluidInput"], {"fluid": "createdieselgenerators:ethanol", "amount": 50})
        self.assertEqual(extract["results"], [{"id": "createbiomass:biomass_mush", "count": 1}])
        self.assertEqual(extract["fluidOutputs"], [{"fluid": chill["fluidInput"]["fluid"], "amount": 500}])
        supply = 1200 / extract["time"] * extract["fluidOutputs"][0]["amount"]
        self.assertEqual((supply, peak("resonance")), (15000, 11250))

    def test_steel_and_bore_balance(self):
        wash = self.recipe("centrifuge/fluid/washed_coke", "centrifuge")
        steel = self.recipe("foundry/alloy/bulk_steel", "foundry")
        press = read(DATA / "exile_core/recipe/pressing/minecraft/iron_block.json")
        self.assertEqual(wash["ingredients"], [{"item": "oritech:coal_dust"}])
        self.assertEqual(wash["fluidInput"], {"fluid": "minecraft:water", "amount": 250})
        self.assertEqual(wash["results"], [{"id": "tfmg:coal_coke_dust", "count": 1},
                                           {"id": "chemlib:sulfur_dust", "count": 1}])
        self.assertEqual(steel["ingredients"], [{"item": press["results"][0]["id"]},
                                               {"item": wash["results"][0]["id"]}])
        self.assertEqual(press["ingredients"], [{"item": "minecraft:iron_ingot"}] * 9)
        self.assertEqual(steel["results"], [{"id": "alloyed:steel_ingot", "count": 9}])
        batches = 1200 / steel["time"]
        supply = batches * steel["results"][0]["count"]
        self.assertEqual((supply, peak("#c:ingots/steel")), (54, 48))
        combined = sum(demand(r, "#c:ingots/steel") * 1200 / r["ticks"] for r in ROUTES.values())
        self.assertEqual(supply * 2, combined)
        self.assertGreaterEqual(1200 / wash["time"], batches * 2)

        bore = spec("deep_bore")["deep_bore"]
        cuts = 1200 / 40  # DeepBoreGameTest checks the stock period and beam budget.
        solids = cuts * bore["ore_share"]
        self.assertEqual(solids, 15)
        self.assertTrue({"minecraft:raw_iron", "minecraft:coal", "tconstruct:raw_cobalt",
                         "create:crushed_raw_nickel", "minecraft:ancient_debris"}
                        <= {lens.get("spoil") for lens in bore["lenses"]})
        self.assertGreaterEqual(solids * spec("gas_wash_plant")["gas_wash"]["acid_yield"], supply)
        self.assertGreaterEqual(solids, max(batches * 2, peak("tconstruct:raw_cobalt"),
                                            peak("oritech:nickel_gem"), peak("minecraft:netherite_scrap")))
        oil = next(lens for lens in bore["lenses"] if lens.get("fluid") == "oritech:still_oil")
        self.assertEqual(cuts * oil["mb"], 7500)


if __name__ == "__main__":
    unittest.main()
