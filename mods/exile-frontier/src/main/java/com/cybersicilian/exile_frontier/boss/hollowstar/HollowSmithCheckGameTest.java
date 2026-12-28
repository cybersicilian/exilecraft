package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HollowSmithCheckGameTest {
    private HollowSmithCheckGameTest() {}

    private static boolean used(ServerPlayer player, BlockPos at, InteractionHand hand) {
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        var event = new PlayerInteractEvent.RightClickBlock(player, hand, at, hit);
        NeoForge.EVENT_BUS.post(event);
        return event.isCanceled();
    }

    @GameTest(template = "empty", batch = "hollow_smith_check")
    public static void hostOnlyAndWrongSlots(GameTestHelper h) {
        var player = MockPlayers.join(h, "star_at_smith");
        var at = h.absolutePos(new BlockPos(1, 1, 1));
        var level = h.getLevel();
        var before = level.getBlockState(at);
        try {
            player.getInventory().clearContent();
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.parse("exile_frontier:tensium_ingot"))));
            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.parse("exile_frontier:pyrrhium_ore"))));
            var reading = HollowGear.protection(player);
            h.assertFalse(reading.draw() || reading.heat() || reading.arc() || reading.glare(),
                    "material names or wrong slots granted protection in the host-only resolver");
            player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_HELMET));
            reading = HollowGear.protection(player);
            h.assertFalse(reading.draw() || reading.heat(), "wrong-slot armour granted protection");
            level.setBlockAndUpdate(at, Blocks.SMITHING_TABLE.defaultBlockState());
            player.setShiftKeyDown(false);
            h.assertFalse(used(player, at, InteractionHand.MAIN_HAND), "ordinary smithing intercepted");
            player.setShiftKeyDown(true);
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STICK));
            h.assertFalse(used(player, at, InteractionHand.MAIN_HAND), "occupied hand intercepted");
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            h.assertFalse(used(player, at, InteractionHand.OFF_HAND), "duplicate offhand reading");
            h.assertTrue(used(player, at, InteractionHand.MAIN_HAND), "no registered smith inspection");
            h.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).is(Items.IRON_HELMET)
                    && level.getBlockState(at).is(Blocks.SMITHING_TABLE), "inspection changed the kit or table");
            h.succeed();
        } finally {
            level.setBlockAndUpdate(at, before);
            MockPlayers.leave(player);
        }
    }
}
