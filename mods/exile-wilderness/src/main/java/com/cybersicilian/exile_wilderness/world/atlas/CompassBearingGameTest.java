package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_core.survey.Survey;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.rings.RingBiomeSource;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class CompassBearingGameTest {
    private CompassBearingGameTest() {}

    @GameTest(template = "empty")
    public static void oneCompassPerTraveller(GameTestHelper h) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "traveller"));
        var compass = Survey.BRASS_COMPASS.get();
        CompassBearing.supply(p, 1);
        h.assertTrue(p.getInventory().countItem(compass) == 0, "No gift in the Brass Age");
        CompassBearing.supply(p, 2);
        h.assertTrue(p.getInventory().countItem(compass) == 1, "A compass at Shards and Steam");
        p.getInventory().clearContent();
        CompassBearing.supply(p, 3);
        h.assertTrue(p.getInventory().countItem(compass) == 0, "Losing the gift cannot renew it");

        var other = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "surveyor"));
        other.getInventory().add(new ItemStack(compass));
        CompassBearing.supply(other, 2);
        h.assertTrue(other.getInventory().countItem(compass) == 1, "Keep the crafted compass without a duplicate");
        other.getInventory().clearContent();
        CompassBearing.supply(other, 2);
        h.assertTrue(other.getInventory().countItem(compass) == 0, "An existing compass counts as issued");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void noInventedBearingWithoutWorldData(GameTestHelper h) {
        var level = h.getLevel();
        if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof RingBiomeSource source)
                || source.layout() == null) {
            for (var target : CompassBearing.Target.values()) {
                h.assertTrue(CompassBearing.find(level, BlockPos.ZERO, target).isEmpty(), "No rings for " + target);
            }
        }
        h.succeed();
    }
}
