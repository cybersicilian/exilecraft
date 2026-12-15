package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Every hostile mob's bead drop (#3487; Ian, 2026-12-14): a player's kill of an ordinary hostile pays its worth in
 * beads, inside the table's spread; a boss, a peaceful animal, a death no player dealt and a machine's kill pay
 * nothing here. The arithmetic is {@code BeadDropsTest} in libs/exile-rules.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BeadDropsGameTest {
    private BeadDropsGameTest() {}

    @GameTest(template = "empty", batch = "commons_bead_drops")
    public static void aPlayersKillPaysBeadsAndNothingElseDoes(GameTestHelper h) {
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        DamageSource blow = h.getLevel().damageSources().playerAttack(player);

        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 2, 2, 2);
        long least = CoinDrops.roll(zombie, 0), most = CoinDrops.roll(zombie, 1);
        h.assertTrue(least >= 1 && most >= least, "a zombie's worth is at least a garnet: " + least + " to " + most);
        long paid = paid(zombie, blow);
        h.assertTrue(paid >= least && paid <= most, "a player's kill pays inside the spread, " + least + " to " + most + ": " + paid);

        h.assertTrue(paid(zombie, h.getLevel().damageSources().fall()) == 0, "a fall mints no money");
        Player machine = FakePlayerFactory.getMinecraft(h.getLevel());
        h.assertTrue(paid(zombie, h.getLevel().damageSources().playerAttack(machine)) == 0, "a machine's fake player mints no money");

        Cow cow = h.spawnWithNoFreeWill(EntityType.COW, 3, 2, 3);
        h.assertTrue(paid(cow, blow) == 0, "a cow is no monster");

        WitherBoss wither = EntityType.WITHER.create(h.getLevel());
        h.assertTrue(wither != null && CoinDrops.paysItsOwn(wither.getType()), "the Wither's own table names its beads");
        h.assertTrue(paid(wither, blow) == 0, "a boss is not paid by the hook");
        h.succeed();
    }

    /** The garnets' worth of beads the hook adds to this death's drops. */
    private static long paid(LivingEntity dead, DamageSource source) {
        List<ItemEntity> drops = new ArrayList<>();
        CoinDrops.onDrops(new LivingDropsEvent(dead, source, drops, true));
        long garnets = 0;
        for (ItemEntity drop : drops) {
            if (!(drop.getItem().getItem() instanceof CoinItem coin)) {
                throw new IllegalStateException("the hook dropped something that is no bead: " + drop.getItem());
            }
            garnets += coin.kind.value * drop.getItem().getCount();
        }
        return garnets;
    }
}
