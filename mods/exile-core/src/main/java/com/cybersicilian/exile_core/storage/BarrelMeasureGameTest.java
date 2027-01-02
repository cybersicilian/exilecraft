package com.cybersicilian.exile_core.storage;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BarrelMeasureGameTest {
    @GameTest(template = "stockpile_ground")
    public static void barrelMeasureSurvivesReload(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, StorageRegistry.BARRELS.get("oak").get().defaultBlockState());
        var box = (StorageBoxBlockEntity) h.getBlockEntity(at);
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "cooper"));
        var pos = h.absolutePos(at);
        player.moveTo(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() - 1);
        var peg = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "wooden_peg"));
        ItemStack held = new ItemStack(peg, 8);
        h.assertTrue(!held.isEmpty(), "Wooden pegs must be registered");
        box.setItem(0, held.copyWithCount(2));
        box.setItem(1, held.copyWithCount(4));
        ItemStack named = held.copyWithCount(7);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Roof"));
        box.setItem(2, named);
        tap(player, pos, held, true, Direction.UP);
        h.assertTrue(held.getCount() == 8 && box.measureCount() == 8, "Teaching must copy the sample");
        var registries = h.getLevel().registryAccess();
        var saved = box.saveWithoutMetadata(registries);
        box.setMeasure(ItemStack.EMPTY);
        box.loadWithComponents(saved, registries);
        held.setCount(3);
        tap(player, pos, held, false, Direction.UP);
        h.assertTrue(held.getCount() == 8 && box.getItem(0).isEmpty() && box.getItem(1).getCount() == 1,
                "The barrel should top up by five across two slots");
        tap(player, pos, held, false, Direction.UP);
        h.assertTrue(held.getCount() == 8 && box.getItem(1).getCount() == 1, "A full measure must stay in hand");
        held.setCount(3);
        tap(player, pos, held, false, Direction.UP);
        h.assertTrue(held.getCount() == 4 && box.getItem(2).getCount() == 7, "Leave named pegs alone");
        tap(player, pos, held, false, Direction.NORTH);
        h.assertTrue(held.isEmpty(), "A side deposit should still work");
        tap(player, pos, ItemStack.EMPTY, true, Direction.UP);
        h.assertTrue(box.measureCount() == 0, "An empty hand should clear the measure");
        h.succeed();
    }

    private static void tap(FakePlayer player, BlockPos pos, ItemStack held, boolean sneak, Direction face) {
        player.setShiftKeyDown(sneak);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        Vec3 hit = Vec3.atCenterOf(pos).relative(face, 0.5);
        player.gameMode.useItemOn(player, player.level(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, face, pos, false));
    }
}
