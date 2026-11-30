package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExposureTable.Source;
import com.cybersicilian.exile_core.body.ExposureTable.Trigger;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #1169: the pack's one {@code area} exposure source, ash air (exile/exposure/core.json), doses a player standing in
 * basalt deltas and not one outside them; a roof within its shelter reach stops it, and so does a respirator. The dev
 * run has no Create, so no helmet is in {@code #exile_core:respirators}; the masked player counts as wearing one
 * through {@link SicknessSources#shielding}, the hook Tinkers modifiers use.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AreaExposureGameTest {
    private static final GameProfile BARE =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000a169"), "ash_air_bare_test");
    private static final GameProfile MASKED =
            new GameProfile(UUID.fromString("f1e7c400-0000-4000-8000-00000000b169"), "ash_air_masked_test");
    private static final AtomicBoolean MASK = new AtomicBoolean();
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private AreaExposureGameTest() {}

    private static Source ashAir(GameTestHelper helper) {
        List<Source> sources = ExposureTable.INSTANCE.sources(Trigger.AREA);
        Source ash = sources.stream().filter(s -> s.where() != null && s.where().biomes() != null
                && s.where().biomes().location().getPath().equals("exposure/ash_air")).findFirst().orElse(null);
        helper.assertTrue(ash != null, "an ash-air area source in the data");
        helper.assertTrue(ash.where().area().shelter() > 2, "a roof three blocks up is within its shelter");
        return ash;
    }

    private static ServerPlayer standing(GameTestHelper helper, GameProfile profile) {
        for (int y = 2; y <= 12; y++) helper.setBlock(new BlockPos(1, y, 1), Blocks.AIR);
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), profile);
        BlockPos at = helper.absolutePos(AT);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    /** What one second of the source adds to the player's exposure. */
    private static double dosed(ServerPlayer player, Source s) {
        double before = ExileBody.data(player).sicknesses().exposure(s.sickness());
        if (AreaExposure.in(player, s)) SicknessSources.expose(player, s);
        return ExileBody.data(player).sicknesses().exposure(s.sickness()) - before;
    }

    @GameTest(template = "empty")
    public static void ashAirDosesInTheDeltasUnlessRoofedOrMasked(GameTestHelper helper) {
        Source s = ashAir(helper);
        if (MASK.compareAndSet(false, true)) {
            SicknessSources.shielding(SicknessSources.RESPIRATORS, p -> p.getUUID().equals(MASKED.getId()));
        }
        ServerPlayer bare = standing(helper, BARE);
        helper.assertFalse(AreaExposure.in(bare, s), "no ash air outside the deltas");
        Arena.inBiome(helper, Biomes.BASALT_DELTAS, 8, () -> {
            helper.assertTrue(AreaExposure.in(bare, s), "ash air in the deltas under no roof");
            double dose = dosed(bare, s);
            helper.assertTrue(Math.abs(dose - s.amount()) < 1e-9, "a second's dose: want " + s.amount() + ", got " + dose);

            helper.setBlock(new BlockPos(1, 6, 1), Blocks.STONE);
            helper.assertFalse(AreaExposure.in(bare, s), "a roof three blocks overhead keeps it off");
            helper.setBlock(new BlockPos(1, 6, 1), Blocks.AIR);

            ServerPlayer masked = standing(helper, MASKED);
            helper.assertTrue(SicknessSources.shielded(masked, SicknessSources.RESPIRATORS), "the mask counts");
            helper.assertTrue(dosed(masked, s) == 0, "a respirator stops the dose");
        });
        helper.succeed();
    }
}
