package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.WildEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileWilderness.MODID)
@PrefixGameTestTemplate(false)
public final class WhaleSharkGameTest {
    private WhaleSharkGameTest() {}

    @GameTest(template = "empty")
    public static void emptyHandTakesFin(GameTestHelper h) {
        SeaCreature shark = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.WHALE_SHARK).get(), new BlockPos(2, 2, 2));
        Player player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        h.assertTrue(SeaVerbs.used(shark, player, InteractionHand.MAIN_HAND) == InteractionResult.PASS, "a held item does not take the fin");
        h.assertFalse(shark.isVehicle(), "a held item does not mount the shark");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        SeaVerbs.used(shark, player, InteractionHand.MAIN_HAND);
        h.assertTrue(player.getVehicle() == shark, "an empty hand takes the fin");
        player.stopRiding();
        h.assertFalse(shark.isVehicle(), "the rider can let go");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void seeksAndEatsKrill(GameTestHelper h) {
        SeaCreature shark = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.WHALE_SHARK).get(), new BlockPos(1, 2, 1));
        SeaCreature krill = h.spawn(WildEntities.SEA_CREATURES.get(SeaCreature.Kind.KRILL_SWARM).get(), new BlockPos(8, 2, 1));
        shark.tickCount = (20 - shark.getId() % 20) % 20;
        h.assertTrue(krill.blockPosition().equals(SeaVerbs.tick(shark, h.getLevel())), "the shark heads toward krill");
        krill.setPos(shark.getX() + 1, shark.getY(), shark.getZ());
        shark.setHealth(shark.getMaxHealth() - 8);
        SeaVerbs.tick(shark, h.getLevel());
        h.assertTrue(krill.isRemoved(), "nearby krill is eaten");
        h.assertTrue(shark.getHealth() == shark.getMaxHealth() - 4, "eating restores health");
        h.succeed();
    }
}
