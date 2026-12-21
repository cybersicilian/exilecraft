package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class MorayGameTest {
    private MorayGameTest() {}

    @GameTest(template = "empty")
    public static void biteRestsAndReturnsToDen(GameTestHelper h) {
        SeaCreature moray = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.MORAY).get(), new BlockPos(2, 2, 2));
        moray.home = moray.blockPosition();
        Player swimmer = h.makeMockPlayer(GameType.SURVIVAL);
        swimmer.setPos(moray.getX() + 1, moray.getY(), moray.getZ());
        h.assertTrue(moray.bite(swimmer, 1.8, 80), "a swimmer in reach is bitten");
        float health = swimmer.getHealth();
        h.assertFalse(moray.bite(swimmer, 1.8, 80), "the moray cannot bite twice during its rest");
        h.assertTrue(swimmer.getHealth() == health, "the second bite does no damage");
        h.assertTrue(moray.home.equals(SeaVerbs.tick(moray, h.getLevel())), "after biting it heads home");
        moray.cooldown = 0;
        h.assertTrue(moray.home.equals(SeaVerbs.tick(moray, h.getLevel())), "without a swimmer it stays at home");
        h.succeed();
    }
}
