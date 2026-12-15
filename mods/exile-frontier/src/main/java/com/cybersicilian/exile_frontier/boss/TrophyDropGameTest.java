package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Tolling Ring's trophy goes by archetype (#2984): a Melee fighter (Warrior and Sentinel hold the most XP) takes
 * the Tolling hammer head, and once Ranged outweighs Melee the same fighter takes only the bellbronze. Rolled straight
 * from the loot table with the fighter beside the boss's stand-in.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrophyDropGameTest {
    /** Repeat kills rolled to see a one-in-ten drop at least once (all miss about once in 200). */
    private static final int REPEATS = 50;

    private TrophyDropGameTest() {
    }

    private static List<ItemStack> roll(ServerLevel level, Entity at) {
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, at)
                .withParameter(LootContextParams.ORIGIN, at.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "entities/tolling_ring"));
        return level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params);
    }

    private static int count(List<ItemStack> drops, String id) {
        int n = 0;
        for (ItemStack s : drops) if (BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(id)) n += s.getCount();
        return n;
    }

    /**
     * For a failed roll: what the table paid, and whether the loot function its trophy pools use is registered. The
     * table names {@code exile_tinkers:random_part}, which only Exile Tinkers registers: on a run without that mod the
     * whole table fails to parse and every roll is empty (2026-12-15).
     */
    private static String loaded(List<ItemStack> drops) {
        ResourceLocation part = ResourceLocation.fromNamespaceAndPath("exile_tinkers", "random_part");
        return ": rolled " + drops.stream().map(s -> s.getCount() + " " + BuiltInRegistries.ITEM.getKey(s.getItem())).toList()
                + "; loot function " + part + " registered " + BuiltInRegistries.LOOT_FUNCTION_TYPE.containsKey(part)
                + " (when it is not, entities/tolling_ring does not parse and pays nothing: put Exile Tinkers on this run)";
    }

    /** Hammer heads over {@code tries} kills (one for a first kill, {@link #REPEATS} for repeats); fails without bellbronze. */
    private static int heads(GameTestHelper helper, ServerLevel level, Entity at, int tries) {
        int heads = 0;
        for (int i = 0; i < tries; i++) {
            List<ItemStack> drops = roll(level, at);
            helper.assertTrue(count(drops, "exile_frontier:bellbronze_ingot") > 0, "every fighter still takes the material"
                    + loaded(drops));
            heads += count(drops, "tconstruct:hammer_head");
        }
        return heads;
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "trophy_drops")
    public static void theTollingHammerHeadGoesToMeleeFighters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Entity at = helper.spawn(EntityType.ARMOR_STAND, new BlockPos(1, 2, 1));
        // One of MockPlayers', logged out when the test ends: vanilla's mock player was never taken off the player
        // list, so it stood beside every later test's boss as one more fighter.
        ServerPlayer fighter = MockPlayers.join(helper, "ring_fighter");
        TestEnd.then(helper, () -> MockPlayers.leave(fighter));
        fighter.moveTo(at.getX(), at.getY(), at.getZ());
        boolean first = !FoundryData.get(level.getServer()).hasFlag(TollingRingEntity.FLAG);
        int tries = first ? 1 : REPEATS;

        ExileXp.of(fighter).progress().addXp(Skill.WARRIOR, 2000);
        int melee = heads(helper, level, at, tries);
        helper.assertTrue(melee > 0, "a Melee fighter took no Tolling hammer head");

        ExileXp.of(fighter).progress().addXp(Skill.ARCHERY, 5000);
        helper.assertTrue(heads(helper, level, at, tries) == 0 || level.players().size() > 1,
                "a Ranged fighter took the Melee trophy");
        helper.succeed();
    }
}
