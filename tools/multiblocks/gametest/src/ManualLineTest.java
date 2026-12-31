package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.api.MockPlayers;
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

/** A real player connection in a disposable level. Hands, automation and the drive share one bed and clock. */
@GameTestHolder("exile_qa")
@PrefixGameTestTemplate(false)
public final class ManualLineTest {
    private static final int END=196;
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("exile_core",path); }
    private static ItemStack item(String path) { return new ItemStack(BuiltInRegistries.ITEM.get(id(path))); }

    @GameTest(template="empty",batch="x_hand",timeoutTicks=260)
    public static void turn(GameTestHelper h) {
        var f=FormGameTest.build(h,id("gravel_riddle"),FormGameTest.hammer());
        var c=f.controller();
        var level=h.getLevel();
        var frame=BuiltInRegistries.BLOCK.get(id("primitive_machine_frame"));
        h.setBlock(c.west(),frame);
        h.setBlock(c.east(),frame);
        h.assertTrue(FormGameTest.strikeAt(h,c,f.hammer())==FormService.Outcome.FORMED,"unformed riddle");
        var m=(FormedMasterBlockEntity)h.getBlockEntity(c);
        var job=(HandProcess)FormBehaviours.of(m.definition()).orElseThrow();
        var left=h.absolutePos(c.west());
        var right=h.absolutePos(c.east());
        var front=Direction.SOUTH;
        h.assertTrue(FrameSocket.mount(m,left,Direction.WEST,item("wooden_input_hatch"))
                && FrameSocket.mount(m,right,Direction.EAST,item("wooden_output_hatch"))
                && FrameSocket.mount(m,right,front,item("wooden_operator_panel"))
                && FrameSocket.mount(m,left,front,item("hand_crank")),"wooden mounts");
        var actor=MockPlayers.join(h,"HandOperator");
        var hand=InteractionHand.MAIN_HAND;
        actor.getInventory().selected=8;
        actor.setItemInHand(hand,ItemStack.EMPTY);
        var hit=new BlockHitResult(left.getCenter().relative(front,.5),front,left,false);
        var cap=Capabilities.ItemHandler.BLOCK;
        long first=level.getGameTime();
        int[] moved={0,0,0};
        System.out.println("M3845-HAND-CONFIG "+first+","+job.cost()+","+job.recovery()+","+level.getGameRules().getBoolean(Stamina.RULE));
        for (int t=1;t<=END;t++) {
            int tick=t;
            h.runAfterDelay(tick,()->{
                try {
                    long now=level.getGameTime();
                    h.assertTrue(now-first==tick,"skipped hand tick "+tick);
                    if (tick==1 || tick==118) MockPlayers.trained(actor,left.south(2),Skill.ENGINEERING,tick==1?0:50);
                    actor.setPos(left.south(tick==24?12:2).getCenter());
                    if (tick==25 || tick==30) MachineSettings.set(m,MachineSettings.RUN,tick==25?1:0);
                    if (tick==99 || tick==118) h.assertTrue(FrameSocket.mount(m,left,front,
                            tick==99?ItemStack.EMPTY:item("hand_crank")),"detach or refit");
                    if (tick==2) {
                        var stale=level.getCapability(cap,left,Direction.WEST);
                        h.assertTrue(FrameSocket.mount(m,left,Direction.WEST,ItemStack.EMPTY)
                                && FrameSocket.mount(m,left,Direction.WEST,item("wooden_input_hatch"))
                                && stale.getSlots()==0,"old wooden handle survived");
                    }
                    var inlet=level.getCapability(cap,left,Direction.WEST);
                    var outlet=level.getCapability(cap,right,Direction.EAST);
                    if (moved[0]<12) {
                        var gravel=new ItemStack(Items.GRAVEL,12-moved[0]);
                        int peek=inlet.insertItem(0,gravel,true).getCount();
                        int sent=gravel.getCount()-inlet.insertItem(0,gravel,false).getCount();
                        h.assertTrue(peek==gravel.getCount()-sent && sent<=1,"wooden input quote");
                        moved[0]+=sent;
                    }
                    float before=Stamina.get(actor);
                    if (tick==2 || tick==24 || tick==25 || tick==30 || tick==31 || tick==70 || tick==106
                            || tick==118 || tick==154 || tick==186) {
                        if (actor.getMainHandItem().isEmpty()==false) {
                            System.out.println("M3845-GRIP select empty hand instead of "+actor.getMainHandItem());
                            actor.setItemInHand(hand,ItemStack.EMPTY);
                        }
                        for (int click=0;click<2;click++) {
                            var reply=level.getBlockState(left).useItemOn(actor.getMainHandItem(),level,actor,hand,hit);
                            if (click==0) System.out.println("M3845-GRIP "+tick+" "+reply+" "+actor.getGameProfile().getName()
                                    +" alive="+actor.isAlive()+" reach="+actor.canInteractWithBlock(left,1)
                                    +" build="+actor.mayBuild()+" stamina="+before+" clear="+FrameSocket.clear(level,left,front)
                                    +" shift="+actor.isShiftKeyDown()+" ok="+FrameSocket.allows(m,left,Role.CRANK,front));
                        }
                    }
                    int effort=Math.round(1000*(before-Stamina.get(actor)));
                    if (effort>0) moved[2]++;
                    if (tick>=120) {
                        var peek=outlet.extractItem(0,8,true);
                        var taken=outlet.extractItem(0,8,false);
                        h.assertTrue(peek.getCount()==taken.getCount() && (taken.isEmpty() || taken.is(Items.FLINT))
                                && taken.getCount()<=1,"wooden output quote");
                        moved[1]+=taken.getCount();
                    }
                    var stock=job.ports(m).read().get();
                    long wait=Math.max(0,m.data().getLong("stroke_ready")-now);
                    h.assertTrue(moved[0]==stock.count()+3*(stock.made()+moved[1]),"gravel conservation at "+tick);
                    var rack=((FormedPartBlockEntity)level.getBlockEntity(left)).rack();
                    System.out.println("M3845-HAND "+tick+","+moved[0]+","+stock.count()+","+stock.made()+","+moved[1]+","
                            +effort+","+wait+","+(rack.role(front)==Role.CRANK?1:0)+","+(MachineSettings.running(m)?1:0)
                            +","+job.state(m).kind().name());
                    if (tick==END) {
                        h.assertTrue(moved[0]==12 && moved[1]==4 && moved[2]==4 && wait==0,"manual recovery or effort");
                        h.assertTrue(m.originalAt(left.subtract(m.controllerPos())).is(frame),"missing original frame");
                        System.out.println("M3845-HAND-END OK");
                    }
                } catch (RuntimeException | Error e) {
                    MockPlayers.leave(actor);
                    throw e;
                }
                if (tick==END) {
                    MockPlayers.leave(actor);
                    FormGameTest.clear(h,f);
                    h.succeed();
                }
            });
        }
    }
}
