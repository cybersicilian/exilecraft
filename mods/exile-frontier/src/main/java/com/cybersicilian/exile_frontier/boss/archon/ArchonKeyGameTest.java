package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.ColdRoom;
import com.cybersicilian.exile_frontier.foundry.CryoData;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Archon's Key against the Wake Hall the server built (#3223, #3224): a prototype pod in the Cold Room refuses it,
 * a hall pod takes it and the world's pods are set to the Recurrence, and a second key is refused. The flag is cleared
 * again behind the test, for the tests that share the world.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ArchonKeyGameTest {
    private ArchonKeyGameTest() {
    }

    private static void use(TestPlayer player, ServerLevel level, BlockPos pod) {
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        held.getItem().onItemUseFirst(held, new UseOnContext(level, player, InteractionHand.MAIN_HAND, held,
                new BlockHitResult(Vec3.atCenterOf(pod), Direction.UP, pod, false)));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theKeySetsTheHallsPodsOnce(GameTestHelper helper) {
        var protectedItems = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("trashslot", "cannot_delete"));
        helper.assertTrue(new ItemStack(ArchonRegistry.ARCHON_KEY.get()).is(protectedItems),
                "the only key to the Wake Hall pods must be protected from discard");
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        FoundryData town = FoundryData.get(server);
        boolean was = ArchonKeyItem.podsSet(server);
        town.clearFlag(ArchonKeyItem.PODS_SET);
        BlockPos hallPod = CryoData.get(server).pods().get(0).at();
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(hallPod.south(2)), "archon_key_test");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ArchonRegistry.ARCHON_KEY.get()));

        BlockPos centre = ColdRoom.centre(server);
        if (centre != null) {
            use(player, level, ColdRoom.pod(centre, 0));
            helper.assertTrue(!ArchonKeyItem.podsSet(server), "a Cold Room prototype took the key");
            helper.assertTrue(!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "a prototype spent the key");
        }
        use(player, level, hallPod.above()); // either half of the pod
        helper.assertTrue(ArchonKeyItem.podsSet(server), "a Wake Hall pod did not take the key");
        helper.assertTrue(player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "the key was not spent");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ArchonRegistry.ARCHON_KEY.get()));
        use(player, level, hallPod);
        helper.assertTrue(!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty(), "pods already set spent a second key");

        if (!was) town.clearFlag(ArchonKeyItem.PODS_SET);
        TestPlayers.remove(player);
        helper.succeed();
    }
}
