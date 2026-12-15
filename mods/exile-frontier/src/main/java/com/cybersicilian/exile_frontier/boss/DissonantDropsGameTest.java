package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Act 1-3 bosses' Dissonant-only modifiers (#1019; DESIGN-CALLS bosses 11), rolled straight from each loot table:
 * no modifier crystal in Standard; in Dissonant the first Dissonant kill pays the boss's own crystal, and a repeat pays
 * it one time in five (the Slag Regent every time).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DissonantDropsGameTest {
    private record Drop(String table, String flag, String modifier, boolean everyKill) {}

    private static final List<Drop> DROPS = List.of(
            new Drop("tolling_ring", TollingRingEntity.FLAG, "exile_tinkers:afterring", false),
            new Drop("foundry_keeper", FoundryKeeperEntity.FLAG, "exile_tinkers:brittle_cast", false),
            new Drop("slag_regent", SlagRegentEntity.FLAG, "exile_tinkers:smother", true),
            new Drop("gale_orrery", GaleOrreryEntity.FLAG, "exile_tinkers:gale_step", false),
            new Drop("kaplan", "boss/kaplan", "exile_tinkers:smoulder", false), // #1942, Ian 2026-12-13; not compiled
            new Drop("vohr_ym_terat", com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity.FLAG,
                    "exile_tinkers:encore", false));
    /** Repeat kills rolled to see a one-in-five drop at least once (all miss about once in 70,000). */
    private static final int REPEATS = 50;

    private DissonantDropsGameTest() {
    }

    private static List<ItemStack> roll(ServerLevel level, Entity at, String table) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, at)
                .withParameter(LootContextParams.ORIGIN, at.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "entities/" + table));
        return level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
    }

    /**
     * For a failed roll: what the table paid. An empty roll means the table did not load: every Frontier boss table
     * names {@code tconstruct:} items, and the Tolling Ring's also the loot function {@code exile_tinkers:random_part},
     * which only Exile Tinkers registers (2026-12-15).
     */
    private static String rolled(List<ItemStack> drops) {
        ResourceLocation part = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "random_part");
        return ": rolled " + drops.stream().map(s -> s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem())).toList()
                + "; loot function " + part + " registered " + BuiltInRegistries.LOOT_FUNCTION_TYPE.containsKey(part)
                + ", tconstruct:modifier_crystal registered " + BuiltInRegistries.ITEM.containsKey(
                        ResourceLocation.fromNamespaceAndPath("tconstruct", "modifier_crystal"));
    }

    /** Modifier crystals in {@code drops}, and fails if any carries another modifier than {@code modifier}. */
    private static int crystals(GameTestHelper helper, List<ItemStack> drops, String modifier) {
        int n = 0;
        for (ItemStack s : drops) {
            if (!BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals("tconstruct:modifier_crystal")) continue;
            String held = s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("modifier");
            helper.assertTrue(held.equals(modifier), "crystal of " + held + ", wanted " + modifier);
            n += s.getCount();
        }
        return n;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "dissonant_drops")
    public static void eachBossPaysItsModifierOnlyInDissonant(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        Resonance.Mode was = Resonance.mode(server);
        TestEnd.then(helper, () -> Resonance.set(server, was));
        Entity at = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
        FoundryData data = FoundryData.get(server);
        if (Resonance.set(server, Resonance.Mode.STANDARD)) {
            for (Drop d : DROPS) {
                helper.assertTrue(crystals(helper, roll(level, at, d.table), d.modifier) == 0,
                        d.table + " paid its modifier in Standard");
            }
        }
        helper.assertTrue(Resonance.set(server, Resonance.Mode.DISSONANT), "Dissonant could not be set");
        for (Drop d : DROPS) {
            String dissonantKill = d.flag + Resonance.DISSONANT_KILL;
            if (!data.hasFlag(dissonantKill)) {
                List<ItemStack> first = roll(level, at, d.table);
                helper.assertTrue(crystals(helper, first, d.modifier) == 1,
                        d.table + ": its first Dissonant kill did not pay one crystal" + rolled(first));
                data.setFlag(dissonantKill);
            }
            int paid = 0;
            for (int i = 0; i < REPEATS; i++) {
                int n = crystals(helper, roll(level, at, d.table), d.modifier);
                helper.assertTrue(n <= 1, d.table + ": a repeat paid " + n + " crystals");
                paid += n;
            }
            helper.assertTrue(d.everyKill ? paid == REPEATS : paid > 0 && paid < REPEATS,
                    d.table + ": " + paid + " crystals in " + REPEATS + " repeat kills");
        }
        helper.succeed();
    }
}
