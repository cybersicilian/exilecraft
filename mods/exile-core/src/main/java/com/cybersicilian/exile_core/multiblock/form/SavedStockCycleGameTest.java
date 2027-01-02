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

/** A pre-facades fitted_machine_frame carries its detent through repeated saves. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SavedStockCycleGameTest {
    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="saved_sockets")
    public static void legacyMeterDoesNotRespawnAfterRecovery(GameTestHelper h) {
        var world=h.getLevel();
        var registries=world.registryAccess();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var original=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:primitive_machine_frame")).defaultBlockState();
        var state=FormRegistry.SOCKET.get().defaultBlockState()
                .setValue(FrameSocket.ROLE,FrameSocket.Role.METER)
                .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH);
        world.setBlock(pos,state,Block.UPDATE_CLIENTS);
        var part=(FormedPartBlockEntity)world.getBlockEntity(pos);
        part.set(pos.east(),original,null);
        var rack=FaceRack.read(part,new CompoundTag(),registries);
        h.assertTrue(rack.role(Direction.NORTH)==FrameSocket.Role.METER
                && rack.paidBeforeChange(Direction.NORTH,FrameSocket.Role.METER),"Legacy meter was not retained");
        for (int i=0;i<2;i++) {
            var saved=new CompoundTag();
            rack.write(saved,registries,false);
            rack=FaceRack.read(part,saved,registries);
            h.assertTrue(rack.role(Direction.NORTH)==FrameSocket.Role.METER
                    && rack.item(Direction.NORTH).getCount()==1
                    && rack.paidBeforeChange(Direction.NORTH,FrameSocket.Role.METER),"Reload lost legacy meter");
        }
        var returned=FacadeItem.recovered(rack.item(Direction.NORTH));
        h.assertTrue(returned.getItem() instanceof FacadeItem item && item.role()==FrameSocket.Role.PANEL,
                "Legacy meter recovery changed its documented conversion");
        rack.replace(Direction.NORTH,ItemStack.EMPTY);
        var stripped=new CompoundTag();
        rack.write(stripped,registries,false);
        var loaded=FaceRack.read(part,stripped,registries);
        h.assertTrue(loaded.item(Direction.NORTH).isEmpty()
                && !loaded.paidBeforeChange(Direction.NORTH,FrameSocket.Role.METER),"Removed meter respawned");
        h.succeed();
    }
}
