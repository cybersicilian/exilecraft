package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FatalHitGameTest {
    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void oneFatalHitRecordsOneDeath(GameTestHelper h) {
        fatalHit(h, false);
    }

    @GameTest(template = "room7", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void onlyTheHitAfterRescueRecordsDeath(GameTestHelper h) {
        fatalHit(h, true);
    }

    private static void fatalHit(GameTestHelper h, boolean rescue) {
        var level = h.getLevel();
        var rule = level.getGameRules().getRule(RescuePolicy.SINGLE);
        boolean prior = rule.get();
        var p = MockPlayers.join(h, rescue ? "Life50" : "Plain50");
        int[] deaths = {0};
        Consumer<LivingDeathEvent> count = event -> {
            if (event.getEntity() == p && !event.isCanceled()) deaths[0]++;
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingDeathEvent.class, count);
        try {
            rule.set(rescue, p.getServer());
            var at = h.absolutePos(new BlockPos(3, 2, 3));
            level.setBlockAndUpdate(at.below(), Blocks.STONE.defaultBlockState());
            p.moveTo(at.getBottomCenter());
            p.setOnGround(true);
            var data = p.getData(Characters.DATA);
            data.verbs = rescue ? Set.of(CharacterVerbs.NINE_LIVES) : Set.of();
            var stat = Stats.CUSTOM.get(Stats.DEATHS);
            int before = p.getStats().getValue(stat);
            p.getInventory().clearContent();
            p.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 3));
            if (rescue) {
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
                p.hurt(p.damageSources().generic(), 50);
                h.assertTrue(p.isAlive() && data.livesSpent == 1 && p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)
                        && p.getInventory().countItem(Items.DIAMOND) == 3 && deaths[0] == 0
                        && p.getStats().getValue(stat) == before, "rescue must retain gear and record no death");
                p.invulnerableTime = 0;
            }
            p.hurt(p.damageSources().generic(), 50);
            h.assertTrue(!p.isAlive() && deaths[0] == 1 && p.getStats().getValue(stat) == before + 1,
                    "expected one death event and credit, got " + deaths[0] + " and " + (p.getStats().getValue(stat) - before));
        } finally {
            NeoForge.EVENT_BUS.unregister(count);
            rule.set(prior, p.getServer());
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
