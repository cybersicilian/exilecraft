package com.cybersicilian.exile_frontier.boss.ooze;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ooze Regent's drops by kill (#2730; docs/bosses/02-ooze-regent.md § Drops), rolled straight from its loot table:
 * the world's first kill gives the nucleus (one per player in the fight, here none, so one), the crown and 6-10 sky
 * slime; a repeat kill 4-8 slime and at most one nucleus; every kill a cured slime binding, and Clotted Gel only in
 * Dissonant (#2732); the earth skin drops earth slime and 2-4 sky on top.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OozeLootGameTest {
    private static final ResourceKey<LootTable> TABLE = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "entities/ooze_regent"));

    private OozeLootGameTest() {
    }

    private static List<ItemStack> roll(ServerLevel level, OozeRegentEntity regent) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, regent)
                .withParameter(LootContextParams.ORIGIN, regent.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        return level.getServer().reloadableRegistries().getLootTable(TABLE).getRandomItems(params);
    }

    private static int count(List<ItemStack> drops, String id) {
        int n = 0;
        for (ItemStack s : drops) if (BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(id)) n += s.getCount();
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "ooze_loot")
    public static void theFirstKillPaysMore(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        OozeRegentEntity regent = OozeGameTest.standUp(helper, 4);
        FoundryData data = FoundryData.get(level.getServer());
        if (!data.hasFlag(OozeRegentEntity.FLAG)) { // a world that has not seen it fall
            List<ItemStack> first = roll(level, regent);
            helper.assertTrue(count(first, "exile_frontier:regents_nucleus") == 1, "first kill: nucleus " + first);
            helper.assertTrue(count(first, "exile_frontier:crystal_crown") == 1, "first kill: crown " + first);
            int sky = count(first, "tconstruct:sky_congealed_slime");
            helper.assertTrue(sky == 0 || sky >= 6 && sky <= 10, "first kill: sky slime " + sky); // 0 without Tinkers
            data.setFlag(OozeRegentEntity.FLAG);
        }
        List<ItemStack> repeat = roll(level, regent);
        helper.assertTrue(count(repeat, "exile_frontier:regents_nucleus") <= 1, "repeat: nucleus " + repeat);
        int sky = count(repeat, "tconstruct:sky_congealed_slime");
        helper.assertTrue(sky == 0 || sky >= 4 && sky <= 8, "repeat: sky slime " + sky);
        helper.assertTrue(count(repeat, "exile_frontier:cured_slime_binding") == 1, "every kill: binding " + repeat);
        if (!com.cybersicilian.exile_frontier.boss.Resonance.dissonant(level.getServer())) { // Gummed is Dissonant's
            helper.assertTrue(count(repeat, "exile_frontier:clotted_gel") == 0, "clotted gel outside Dissonant " + repeat);
        }
        regent.sound(regent.blockPosition(), OozeRegentEntity.RIM, OozeRegentEntity.Variant.EARTH);
        List<ItemStack> earth = roll(level, regent);
        int dirt = count(earth, "tconstruct:earth_congealed_slime");
        int top = count(earth, "tconstruct:sky_congealed_slime");
        helper.assertTrue(dirt == 0 && top == 0 || dirt >= 4 && dirt <= 8 && top >= 2 && top <= 4,
                "earth skin: earth " + dirt + ", sky " + top);
        helper.succeed();
    }
}
