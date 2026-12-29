"""Check the effective sky fish definitions against the source, Ledger and Bestiary."""
import gen_frontier_fish as frontier
from check_fathom_catches import reachable, read, CORE, WILD, TAGS


def main():
    spec = read(frontier.TABLE)["sky"]
    tag = spec["biomes"]
    biomes = read(WILD / "exile_wilderness/tags/worldgen/biome/sky_isles.json")["values"]
    assert tag == "#exile_wilderness:sky_isles" and spec["dimension"] == "exile_wilderness:welkin"
    assert len(biomes) == 4
    waters = {name: {e["id"] for e in read(TAGS / (name + ".json"))["values"]}
              for name in ("sky", "cave")}
    assert set(spec["fish"]) == waters["sky"] and not waters["sky"] & waters["cave"]
    legal = read(CORE / "exile_core/data_maps/item/legal_length.json")["values"]
    for fish in spec["fish"]:
        base = frontier.tide_file(fish)
        override = frontier.OUT / "tide/fishing/fish" / base.parent.name / base.name
        current = read(override)
        assert current == frontier.sky(read(base), spec), fish
        assert current["fish"] == fish and current["size"] == read(base)["size"]
        assert legal[fish]["value"] == current["size"]["typical_low_cm"]
        assert read(CORE / "tide/exile/bestiary" / base.name)["habitat"] == [tag]
        assert "location" not in current["journal_profile"]
        conditions = current["conditions"]
        place = next(c for c in conditions if c["type"] == "tide:exact_biome")
        assert place["biomes"] == [tag]
        place["biomes"] = biomes
        for biome in biomes:
            for y in (-8, 128):
                assert reachable(conditions, spec["dimension"], biome, y), fish
            assert not reachable(conditions, spec["dimension"], biome, 128, water=False)
            assert not reachable(conditions, "minecraft:overworld", biome, 10)
            assert not reachable(conditions, spec["dimension"], "minecraft:plains", 128, nearby=biome)
    print("Sky water checks passed for", len(spec["fish"]), "fish across", len(biomes), "biomes")


if __name__ == "__main__":
    main()
