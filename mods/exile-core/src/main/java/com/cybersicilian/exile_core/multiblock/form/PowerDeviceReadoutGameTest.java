package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.Diagnose;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Calls the live diagnostic entry point as a real test player, not the reader alone. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PowerDeviceReadoutGameTest {
    private PowerDeviceReadoutGameTest() {}

    @GameTest(template="empty", batch="equipment_readout")
    public static void diagnosticBoundary(GameTestHelper h) {
        var world=h.getLevel();
        var at=h.absolutePos(new BlockPos(3,2,3));
        var player=MockPlayers.join(h,"power_device_readout");
        try {
            player.setPos(at.getX()+.5,at.getY(),at.getZ()+1.5);
            player.setShiftKeyDown(true);
            var wrench=BuiltInRegistries.ITEM.getTag(Tags.Items.TOOLS_WRENCH)
                    .flatMap(t -> t.stream().findFirst()).orElseThrow();
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(wrench));
            var hit=new BlockHitResult(Vec3.atCenterOf(at),Direction.SOUTH,at,false);
            var ids=new String[]{"electric_heater","electrolysis_cell","geothermal_crucible","leyline_tap"};
            for (String id:ids) {
                var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:"+id)).defaultBlockState();
                h.assertTrue(!state.isAir(),"missing "+id);
                world.setBlock(at,state,2);
                h.assertTrue(MachineReadout.at(player,hit,8).isEmpty(),"untrained read "+id);
            }
            ExileXp.of(player).progress().addXp(Skill.ENGINEERING,XpCurve.xpForLevel(Diagnose.LEVEL));
            h.assertTrue(Diagnose.reads(player),"fixture lacks diagnostic unlock");
            for (String id:ids) {
                var state=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:"+id)).defaultBlockState();
                world.setBlock(at,state,2);
                var owner=world.getBlockEntity(at);
                h.assertTrue(owner!=null,"missing owner "+id);
                var before=owner.saveWithoutMetadata(world.registryAccess());
                h.assertTrue(!MachineReadout.at(player,hit,8).isEmpty(),"authorized read missing "+id);
                h.assertTrue(before.equals(owner.saveWithoutMetadata(world.registryAccess())),"read changed "+id);
                player.setShiftKeyDown(false);
                h.assertTrue(MachineReadout.at(player,hit,8).isEmpty(),"standing read "+id);
                player.setShiftKeyDown(true);
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                h.assertTrue(MachineReadout.at(player,hit,8).isEmpty(),"unarmed read "+id);
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(wrench));
                player.setPos(at.getX()+100.5,at.getY(),at.getZ()+.5);
                h.assertTrue(MachineReadout.at(player,hit,8).isEmpty(),"remote read "+id);
                player.setPos(at.getX()+.5,at.getY(),at.getZ()+1.5);
                world.setBlock(at,Blocks.STONE.defaultBlockState(),2);
                h.assertTrue(MachineReadout.at(player,hit,8).isEmpty(),"stale read "+id);
            }
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }
}
