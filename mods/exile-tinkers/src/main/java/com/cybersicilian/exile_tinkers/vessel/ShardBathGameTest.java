package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile.rules.spellcraft.Vessel;
import com.cybersicilian.exile_core.chemistry.ShardBath;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * The shard bath (#1123): one shard doped per Act 1 and Act 2 school. Each soak recipe of the Chemist's lab gives a
 * shard carrying its element and school; the dope carries from the shard to the crystal cut from it and to the wand
 * built on that crystal, and the wand then takes that one school, whatever its crystal's material takes by default.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ShardBathGameTest {
    private record Soak(String shard, String material, School school, String element) {
    }

    /** Starglass is Act 1's shard (evocation, lightning); Shardglass Act 2's (ice, nature, holy). */
    private static final List<Soak> SOAKS = List.of(
            new Soak("starglass", "exile_tinkers:starglass", School.EVOCATION, "ca"),
            new Soak("starglass", "exile_tinkers:starglass", School.LIGHTNING, "cu"),
            new Soak("shardglass", "exile_tinkers:shardglass", School.ICE, "ag"),
            new Soak("shardglass", "exile_tinkers:shardglass", School.NATURE, "k"),
            new Soak("shardglass", "exile_tinkers:shardglass", School.HOLY, "na"));

    private ShardBathGameTest() {
    }

    @GameTest(template = "empty")
    public static void eachEarlySchoolDopesAShard(GameTestHelper h) {
        List<String> wrong = new ArrayList<>();
        for (Soak s : SOAKS) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("exile_core",
                    "lab/shard_bath/" + s.shard() + "_" + s.school().id());
            WorkshopRecipes.Recipe recipe = WorkshopRecipes.WORKSHOPS.get(id);
            if (recipe == null) {
                wrong.add("no soak recipe " + id);
                continue;
            }
            ItemStack shard = recipe.result();
            ShardBath.Doped dope = ShardBath.of(shard).orElse(null);
            if (dope == null || !dope.element().equals(s.element()) || dope.tunes().orElse(null) != s.school()) {
                wrong.add(id + " gave " + BuiltInRegistries.ITEM.getKey(shard.getItem()) + " doped " + dope);
                continue;
            }
            // shard to crystal, crystal to wand: the same carry the knapping surface and the assembly bench make
            ItemStack crystal = new ItemStack(Vessels.FOCUS_CRYSTAL.get());
            ItemStack wand = build(s.material(), "tconstruct:wood", "tconstruct:string");
            if (!ShardBath.carry(shard, crystal) || !ShardBath.carry(crystal, wand)) {
                wrong.add(id + ": the dope did not carry to the crystal and the wand");
                continue;
            }
            Vessel.Stats stats = Vessels.stats(wand, false);
            if (!stats.crystal().schools().equals(Set.of(s.school()))) {
                wrong.add(id + ": the wand takes " + stats.crystal().schools() + ", wanted only " + s.school());
            }
        }
        // an undoped wand keeps its material's schools
        Set<School> plain = Vessels.stats(build("exile_tinkers:starglass", "tconstruct:wood", "tconstruct:string"), false)
                .crystal().schools();
        if (!plain.equals(Set.of(School.LIGHTNING, School.EVOCATION))) {
            wrong.add("an undoped Starglass wand takes " + plain);
        }
        h.assertTrue(wrong.isEmpty(), String.join("; ", wrong));
        h.succeed();
    }

    private static ItemStack build(String... materials) {
        List<MaterialVariant> parts = new ArrayList<>();
        for (String m : materials) {
            parts.add(MaterialVariant.of(MaterialVariantId.parse(m)));
        }
        return ToolBuildHandler.buildItemFromMaterials(Vessels.WAND.get(), new MaterialNBT(parts));
    }
}
