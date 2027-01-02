package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Saved gated-member rack recovery, without forming or operating the native machine. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class Fitted46GameTest {
    private static final String DESIGN = "oritech/tainted_refinery_block/tainted_refinery_block/horizontal/0";

    @GameTest(template="empty", templateNamespace=ExileCore.MODID, batch="fitted46_recovery")
    public static void gatedLegacyRackDoesNotCreateReceiptOrRespawn(GameTestHelper h) {
        var world = h.getLevel();
        var reg = world.registryAccess();
        var pos = h.absolutePos(new BlockPos(1, 1, 1));
        var original = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:" + MachineFrame.GRADES[0] + "_machine_frame"))
                .defaultBlockState();
        var state = FormRegistry.SOCKET.get().defaultBlockState()
                .setValue(FrameSocket.ROLE, FrameSocket.Role.RELAY)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        world.setBlock(pos, state, Block.UPDATE_CLIENTS);
        var part = (FormedPartBlockEntity) world.getBlockEntity(pos);
        part.set(pos.above(), original, null);
        var ordinary = FaceRack.read(part, new CompoundTag(), reg);
        h.assertTrue(ordinary != null && ordinary.paidBeforeChange(Direction.NORTH, FrameSocket.Role.RELAY),
                "ordinary legacy detent must carry a receipt before testing the native guard");
        part.nativeDesign(DESIGN);
        h.assertTrue(part.original().getBlock() instanceof MachineFrame && part.nativeDesign().equals(DESIGN),
                "legacy native member fixture unavailable");
        var rack = FaceRack.read(part, new CompoundTag(), reg);
        h.assertTrue(rack != null && rack.role(Direction.NORTH) == FrameSocket.Role.RELAY
                && !rack.paidBeforeChange(Direction.NORTH, FrameSocket.Role.RELAY),
                "native legacy detent gained a carried receipt");
        h.assertTrue(part.supply.getEnergyStored() == 0 && part.supply.water() == 0,
                "legacy recovery created service supplies");
        rack.replace(Direction.NORTH, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) {
            var saved = new CompoundTag();
            rack.write(saved, reg, false);
            rack = FaceRack.read(part, saved, reg);
            h.assertTrue(rack != null && rack.item(Direction.NORTH).isEmpty()
                    && !rack.paidBeforeChange(Direction.NORTH, FrameSocket.Role.RELAY)
                    && part.supply.getEnergyStored() == 0 && part.supply.water() == 0,
                    "stripped gated member regained a fitting, receipt or supplies");
        }
        h.succeed();
    }
}
