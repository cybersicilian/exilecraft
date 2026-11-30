package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #891: the Keeper's leash on the shared {@link BossArena}. Past its leash it drops its target and heals a hundredth
 * a second; inside it, it does neither; and its arena centre survives a save under the old {@code Arena} key.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BossArenaGameTest {
    private BossArenaGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "boss_arena")
    public static void keeperPastItsLeashWalksHomeAndHeals(GameTestHelper helper) {
        FoundryKeeperEntity far = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(1, 2, 1));
        FoundryKeeperEntity near = helper.spawn(FrontierRegistries.FOUNDRY_KEEPER.get(), new BlockPos(4, 2, 1));
        BlockPos home = helper.absolutePos(new BlockPos(1, 2, 1)).offset(40, 0, 0);
        far.setArena(home);
        near.setArena(helper.absolutePos(new BlockPos(4, 2, 1)));
        far.setHealth(far.getMaxHealth() / 2.0F);
        near.setHealth(near.getMaxHealth() / 2.0F);

        CompoundTag saved = far.saveWithoutId(new CompoundTag());
        helper.assertTrue(saved.getLong("Arena") == home.asLong(), "the arena centre is not saved under Arena");

        helper.runAtTickTime(45, () -> {
            helper.assertTrue(far.getHealth() > far.getMaxHealth() / 2.0F, "a Keeper past its leash did not heal");
            helper.assertTrue(far.getTarget() == null, "a Keeper past its leash kept its target");
            helper.assertTrue(near.getHealth() == near.getMaxHealth() / 2.0F, "a Keeper in its hall healed");
            far.discard();
            near.discard();
            helper.succeed();
        });
    }
}
