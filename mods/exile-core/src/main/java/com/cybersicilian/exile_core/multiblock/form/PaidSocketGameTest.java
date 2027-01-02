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
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PaidSocketGameTest {
    private static final String ID="exile_core:gravel_riddle";

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="saved_sockets")
    public static void oneReceiptOnePosition(GameTestHelper h) {
        var side=Direction.NORTH;
        var at=new BlockPos(-1,0,0);
        for (int n=0;n<4;n++) {
            h.assertTrue(PaidSocketHistory.covered(ID,at,n,"crank",side),"Paid crank failed to turn with frame");
            h.assertFalse(PaidSocketHistory.covered(ID,at,n,"receiver",side),"Invented receiver");
            h.assertFalse(PaidSocketHistory.covered(ID,at,n,"upgrade",side),"Invented extension");
            h.assertFalse(PaidSocketHistory.covered(ID,at,n,"crank",side.getOpposite()),"Face mismatch");
            h.assertFalse(PaidSocketHistory.covered(ID,at.above(),n,"crank",side),"Cell mismatch");
            h.assertFalse(PaidSocketHistory.covered("exile_core:millstone_basin",at,n,"crank",side),"Other host");
            at=new BlockPos(-at.getZ(),at.getY(),at.getX());
            side=side.getClockWise();
        }
        var world=h.getLevel();
        var registries=world.registryAccess();
        var pos=h.absolutePos(new BlockPos(1,1,1));
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:primitive_machine_frame")).defaultBlockState();
        world.setBlock(pos,frame.setValue(MachineFrame.BOUND,true),Block.UPDATE_CLIENTS);
        var part=(FormedPartBlockEntity)world.getBlockEntity(pos);
        part.set(pos.east(),frame,null);
        var role=FrameSocket.Role.CRANK;
        var crank=FacadeItem.stack(role,PanelGrade.PRIMITIVE);
        var old=new CompoundTag();
        var items=new CompoundTag();
        items.put("north",crank.save(registries));
        old.put("facades",items);
        var paid=FaceRack.read(part,old,registries);
        h.assertTrue(paid.paidBeforeChange(side,role) && !paid.paidBeforeChange(side,FrameSocket.Role.INPUT),
                "Paid crank failed to migrate or accepted another role");
        var saved=new CompoundTag();
        paid.write(saved,registries,false);
        var loaded=FaceRack.read(part,saved,registries);
        h.assertTrue(loaded.paidBeforeChange(side,role) && loaded.item(side).getCount()==1,"Reload lost paid stock");
        var recovered=FacadeItem.recovered(loaded.item(side));
        loaded.replace(side,ItemStack.EMPTY);
        h.assertTrue(ItemStack.isSameItemSameComponents(crank,recovered) && !loaded.paidBeforeChange(side,role),
                "Removing the crank lost the item or left a grant");
        loaded.replace(side,recovered);
        var revised=new CompoundTag();
        loaded.write(revised,registries,false);
        h.assertFalse(FaceRack.read(part,revised,registries).paidBeforeChange(side,role),"Refit recreated the old right");
        var annex=old.copy();
        annex.putBoolean("upgrade_rack",true);
        h.assertFalse(FaceRack.read(part,annex,registries).paidBeforeChange(side,role),"Rack became old machinery");
        h.succeed();
    }
}
