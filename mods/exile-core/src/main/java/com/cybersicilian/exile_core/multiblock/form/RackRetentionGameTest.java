package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RackRetentionGameTest {
    @GameTest(template="empty",batch="exile_facade")
    public static void unknownRecordsSurviveEdits(GameTestHelper h) {
        var pos=BlockPos.ZERO;
        h.setBlock(pos,FormRegistry.PART.get());
        var part=(FormedPartBlockEntity)h.getBlockEntity(pos);
        var registries=h.getLevel().registryAccess();
        var saved=part.saveWithId(registries);
        var unknown=new CompoundTag();
        unknown.putString("id","missing_mod:installed_upgrade");
        unknown.putInt("count",1);
        var payload=new CompoundTag();
        payload.putString("future","preserve me");
        unknown.put("components",payload);
        var faces=new CompoundTag();
        faces.put("north",unknown.copy());
        faces.put("east",unknown.copy());
        faces.putString("future_face","opaque");
        saved.put("facades",faces);
        var controls=new CompoundTag();
        controls.putByte("north",(byte)13);
        saved.put("upgrade_controls",controls);
        for (int cycle=0;cycle<2;cycle++) {
            part.loadWithComponents(saved,registries);
            if (cycle==0) h.assertTrue(part.rack().role(Direction.NORTH)==FrameSocket.Role.FRAME,"unknown item became active");
            if (cycle==0) {
                part.rack().replace(Direction.SOUTH,FacadeItem.stack(FrameSocket.Role.RECEIVER,PanelGrade.BRONZE));
                part.rack().replace(Direction.NORTH,FacadeItem.stack(FrameSocket.Role.RECEIVER,PanelGrade.BRONZE));
            }
            saved=part.saveWithId(registries);
            h.assertTrue(saved.getCompound("unknown_facades").getCompound("north").equals(unknown),"displaced record lost");
            h.assertTrue(saved.getCompound("facades").getCompound("east").equals(unknown),"unknown record lost");
            h.assertTrue(saved.getCompound("facades").getString("future_face").equals("opaque"),"unknown key lost");
            h.assertTrue(saved.getCompound("upgrade_controls").equals(controls),"legacy controls lost");
            h.assertTrue(part.rack().role(Direction.SOUTH)==FrameSocket.Role.RECEIVER
                    && part.rack().role(Direction.NORTH)==FrameSocket.Role.RECEIVER,"known edit lost");
        }
        h.succeed();
    }
}
