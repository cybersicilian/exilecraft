package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FortMotionGameTest {
    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="fort_actuators")
    public static void supportEnvelope(GameTestHelper h) {
        for (var motion:FortPlan.Motion.values()) {
            for (int state=0;state<4;state++) {
                var view=new Fortification.Display(motion,BlockPos.ZERO,1,
                        (state&1)!=0,Map.of(),120,20,(state&2)!=0);
                boolean scan=switch (motion) {
                    case SCOPE,RADAR,DISH -> true;
                    default -> false;
                };
                h.assertTrue(view.scanning()==(state==3 && scan),"Wrong scan " + motion);
                h.assertTrue(view.phase(118)==0 && view.phase(140)==0 && view.phase(Double.NaN)==0,
                        "Replayed or invalid pulse " + motion);
                if (state!=3) h.assertTrue(view.phase(130)==0,"Moved without supply or while stood down");
                else h.assertTrue(view.phase(120)==0 && view.phase(125)>0 && view.phase(125)<.5f
                        && view.phase(130)==.5f && view.phase(135)>.5f && view.phase(139)<1,"Bad phase");
            }
        }
        var fuel=FortPlan.get(ResourceLocation.parse("exile_core:fortifications/grave_bell")).fuel();
        var supply=new net.neoforged.neoforge.items.ItemStackHandler(3);
        var named=new ItemStack(Items.ROTTEN_FLESH);
        named.set(DataComponents.CUSTOM_NAME,Component.literal("Talisman"));
        supply.setStackInSlot(0,named);
        supply.setStackInSlot(1,new ItemStack(Items.REDSTONE));
        h.assertFalse(FortActions.restocked(fuel,supply),"A keepsake cleared a shortage");
        supply.setStackInSlot(2,new ItemStack(Items.ROTTEN_FLESH,2));
        h.assertTrue(FortActions.restocked(fuel,supply) && supply.getStackInSlot(2).getCount()==2
                && supply.getStackInSlot(0)==named,"A supply check spent the reserve");
        var tag=new CompoundTag();
        tag.putString("motion","BELL");
        tag.putBoolean("running",true);
        var old=new Fortification();
        old.load(tag);
        h.assertTrue(old.display().supplied() && old.display().phase(1)==0,"Legacy save invented work");
        tag.putString("motion","UNKNOWN");
        old.load(tag);
        h.assertTrue(old.display()==null,"Unknown movement kept a stale model");
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace=ExileCore.MODID,batch="fort_actuators",timeoutTicks=400)
    public static void acceptedGateMovement(GameTestHelper h) {
        var centre=new BlockPos(10,8,10);
        Arena.whenLoaded(h,centre.offset(-5,-6,-5),centre.offset(5,4,5),() -> {
            Arena.clear(h,centre,23);
            var level=h.getLevel();
            var origin=h.absolutePos(centre);
            var plan=FortPlan.get(ResourceLocation.parse("exile_core:fortifications/gatehouse"));
            var pattern=plan.definition().pattern();
            for (var c:pattern.cells(1)) {
                var block=c.key()=='G'?Blocks.SPRUCE_FENCE_GATE:BuiltInRegistries.BLOCK.get(
                        ResourceLocation.parse(pattern.keys().get(c.key()).getFirst().value()));
                level.setBlock(origin.offset(c.dx(),c.dy(),c.dz()),block.defaultBlockState(),Block.UPDATE_CLIENTS);
            }
            var turret=(TurretBlockEntity)level.getBlockEntity(origin);
            var site=turret.fort();
            var builder=FakePlayerFactory.get(level,new GameProfile(
                    UUID.fromString("dae61527-4132-4816-9447-3d8ed06728e2"),"gate_test"));
            builder.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
            h.assertTrue(site.inspect(turret,level,builder) && site.online() && site.plan()==plan,"Gate did not form");
            var leaves=site.positions('G',origin);
            h.assertTrue(leaves.size()==3,"Expected three gate leaves");
            for (var p:leaves) level.setBlock(p,level.getBlockState(p).setValue(FenceGateBlock.POWERED,true),Block.UPDATE_CLIENTS);
            site.shot(turret,level.getGameTime());
            FortActions.run(level,turret,site);
            h.assertTrue(site.display().duration()==0,"A separate action wound a stationary winch");
            for (var p:leaves) {
                h.assertFalse(level.getBlockState(p).getValue(FenceGateBlock.OPEN),"Overrode a powered leaf");
                level.setBlock(p,level.getBlockState(p).setValue(FenceGateBlock.POWERED,false),Block.UPDATE_CLIENTS);
            }
            FortActions.run(level,turret,site);
            for (var p:leaves) h.assertTrue(level.getBlockState(p).getValue(FenceGateBlock.OPEN),"Palette gate stuck");
            var view=site.display();
            h.assertTrue(view.duration()>0 && view.action()==level.getGameTime(),"No gate drive");
            var received=new Fortification();
            received.load(turret.getUpdateTag(level.registryAccess()));
            h.assertTrue(view.equals(received.display()),"Drive did not reach the client view");
            var save=new CompoundTag();
            site.save(save);
            received.load(save);
            h.assertTrue(received.commissioned() && received.display()==null,"Replayed motion after reload");
            site.shortage(turret,true);
            h.assertTrue(!site.display().supplied() && site.display().duration()==0,"Shortage kept motion");
            site.shortage(turret,false);
            FortActions.run(level,turret,site);
            h.assertTrue(site.display().supplied() && site.display().duration()==0,"No-op move replayed");
            level.removeBlock(origin.offset(site.point('!')),false);
            site.inspect(turret,level,builder);
            h.assertTrue(site.display()==null && !site.online(),"Broken drive still visible");
            h.succeed();
        });
    }
}
