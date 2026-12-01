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
 * basalt deltas and not one outside them; an overhang doesn't stop it, an enclosed room does, and so does a respirator. The dev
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
        helper.assertTrue(ash.where().room(), "only an enclosed room shelters from ash air");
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
            helper.assertTrue(AreaExposure.in(bare, s), "an overhang is no shelter");
            helper.setBlock(new BlockPos(1, 6, 1), Blocks.AIR);

            ServerPlayer housed = standing(helper, BARE);  // a fresh spot: the room scan is cached per spot
            BlockPos room = new BlockPos(4, 2, 4);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx != 0 || dz != 0 || dy == -1 || dy == 2) helper.setBlock(room.offset(dx, dy, dz), Blocks.STONE);
            }
            BlockPos in = helper.absolutePos(room);
            housed.moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 0, 0);
            helper.assertFalse(AreaExposure.in(housed, s), "an enclosed room keeps it off");

            ServerPlayer masked = standing(helper, MASKED);
            helper.assertTrue(SicknessSources.shielded(masked, SicknessSources.RESPIRATORS), "the mask counts");
            helper.assertTrue(dosed(masked, s) == 0, "a respirator stops the dose");
        });
        helper.succeed();
    }

    /**
     * #1172, sour rain over smog: the area source with a pollution line and {@code storm} doses a player under the open
     * sky while a thunderstorm is over a chunk past the line, and not under clear sky, in clean air or under glass.
     */
    @GameTest(template = "empty")
    public static void sourRainDosesUnderAnOpenStormOverSmog(GameTestHelper helper) {
        Source rain = ExposureTable.INSTANCE.sources(Trigger.AREA).stream()
                .filter(s -> s.where() != null && s.where().area().storm() && s.where().area().minPollution() > 0)
                .findFirst().orElse(null);
        helper.assertTrue(rain != null, "a sour-rain area source in the data");
        ServerPlayer bare = standing(helper, BARE);
        net.minecraft.server.level.ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(AT);
        var pollution = com.cybersicilian.exile_core.api.ExileServices.pollution();
        double added = 0;
        com.cybersicilian.exile_core.world.weather.Sky.summonThunder(level, at);
        // vanilla's sky fades a summoned storm in over ticks; this test reads it at once
        level.setRainLevel(1);
        level.setThunderLevel(1);
        helper.assertFalse(AreaExposure.in(bare, rain), "a storm over clean air is only rain");
        for (int i = 0; i < 64 && pollution.pressure(level, at, 0) < rain.where().area().minPollution() * 2; i++) {
            pollution.addAir(level, at, 1000);
            added += 1000;
        }
        try {
            helper.assertTrue(AreaExposure.in(bare, rain), "sour rain under an open storm over smog");
            helper.setBlock(new BlockPos(1, 5, 1), Blocks.GLASS);
            helper.assertFalse(AreaExposure.in(bare, rain), "glass overhead keeps it off");
            helper.setBlock(new BlockPos(1, 5, 1), Blocks.AIR);
            com.cybersicilian.exile_core.world.weather.Sky.clearStorms(level, at);
            level.setRainLevel(0);
            level.setThunderLevel(0);
            helper.assertFalse(AreaExposure.in(bare, rain), "no storm, no sour rain");
        } finally {
            pollution.addAir(level, at, -added);
            com.cybersicilian.exile_core.world.weather.Sky.clearStorms(level, at);
            level.setRainLevel(0);
            level.setThunderLevel(0);
        }
        helper.succeed();
    }
}
