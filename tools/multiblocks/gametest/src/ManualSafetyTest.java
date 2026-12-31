package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Isolated server only. Reload and restore the real plan index synchronously, before advancing another game tick. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class ManualSafetyTest {
    @GameTest(template="empty",batch="z_drive_safety")
    public static void controls(GameTestHelper h) {
        var f=FormGameTest.build(h,ResourceLocation.parse("exile_core:gravel_riddle"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("exile_core:primitive_machine_frame"));
        h.setBlock(c.west(),frame);
        h.setBlock(c.east(),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"riddle missing");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var job=(HandProcess)FormBehaviours.of(m.definition()).orElseThrow();
        var at=h.absolutePos(c.west());
        var face=Direction.SOUTH;
        h.assertTrue(FrameSocket.mount(m,at,Direction.WEST,FacadeItem.stack(Role.INPUT,PanelGrade.COBALT))
                && FrameSocket.mount(m,at,face,FacadeItem.stack(Role.CRANK,PanelGrade.PRIMITIVE)),"drive assembly");
        var inlet=level.getCapability(Capabilities.ItemHandler.BLOCK,at,Direction.WEST);
        h.assertTrue(inlet.insertItem(0,new ItemStack(Items.GRAVEL,3),false).isEmpty(),"stock");
        var manager=level.getServer().getResourceManager();
        var table=MultiblockTable.INSTANCE;
        var definitions=table.ids().stream().collect(java.util.stream.Collectors.toMap(id->id,id->table.get(id).orElseThrow()));
        var snapshot=m.data().copy();
        h.assertTrue(snapshot.getBoolean("requires_drive"),"formation did not retain mode");
        try {
            FramePlans.reload(manager,java.util.Map.of());
            job.work(m,level);
            h.assertTrue(job.state(m).kind()==MachinePanel.Kind.BLOCKED && m.data().equals(snapshot),"automatic after reload");
            m.data().remove("requires_drive");
            job.work(m,level);
            h.assertTrue(job.ports(m).read().get().count()==3,"old framed save bypassed drive");
            m.data().putBoolean("requires_drive",true);
        } finally {
            FramePlans.reload(manager,definitions);
        }
        h.assertTrue(inlet.getSlots()==0,"pre-reload handle usable");
        var player=MockPlayers.join(h,"DriveSafety");
        var hand=InteractionHand.MAIN_HAND;
        var hit=new BlockHitResult(at.getCenter().relative(face,.5),face,at,false);
        Runnable click=()->level.getBlockState(at).useItemOn(ItemStack.EMPTY,level,player,hand,hit);
        try {
            player.setPos(at.south(2).getCenter());
            player.setItemInHand(hand,new ItemStack(Items.STICK));
            click.run();
            h.assertTrue(job.ports(m).read().get().count()==3,"client lied about hand");
            player.setItemInHand(hand,ItemStack.EMPTY);
            // Inject a measured half-turn at the process boundary. DriveLineTest supplies a real external shaft.
            for (int i=0;i<6;i++) h.assertTrue(job.rotate(m,level,100)==100,"rotation credit");
            MachineSettings.set(m,MachineSettings.RUN,1);
            click.run();
            h.assertTrue(m.data().getInt("shaft_rpm_ticks")==600,"Hold erased rotation");
            MachineSettings.set(m,MachineSettings.RUN,0);
            float initial=Stamina.get(player);
            click.run();
            var stock=job.ports(m).read().get();
            h.assertTrue(initial-Stamina.get(player)==2 && stock.count()==0 && stock.made()==1
                    && !m.data().contains("shaft_rpm_ticks"),"mixed payment duplicated or lost");
            h.assertTrue(Stamina.spend(player,Stamina.get(player)-1) && !Stamina.trySpend(player,4)
                    && Stamina.get(player)==1,"failed transaction drained stamina");
        } finally {
            MockPlayers.leave(player);
        }
        System.out.println("M3845-DRIVE-SAFETY OK");
        FormGameTest.clear(h,f);
        h.succeed();
    }
}
