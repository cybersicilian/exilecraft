package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.units.EnergyUnits;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import com.cybersicilian.exile_core.greenhouse.GreenhouseStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Powered actions belong to one paid work panel. A click carries only a short
 * ticket and an action. Reacquire the exact, loaded mounting on every action.
 * Room controls operate their own two wired contacts, never a host machine. */
@EventBusSubscriber(modid=ExileCore.MODID)
public final class StationPanel {
    static final String CLEAN="exile_core:clean_room",GROW="exile_core:grow_room";
    static final String ORBIT="oritech:accelerator_controller",REACTOR="oritech:reactor_controller";
    static final String GREENHOUSE="exile_core:greenhouse";
    static final String RBMK="hbm:rbmk";
    private static final String[] ZONES={"Near Left","Near Right","Far Left","Far Right"};
    private static final Set<String> KINDS=Set.of(CLEAN,GROW,GREENHOUSE,ORBIT,REACTOR,RBMK);
    private static final Map<ServerPlayer,Ticket> sessions=new WeakHashMap<>();
    private static int serial;

    private StationPanel() {}
    private record Ticket(WeakReference<FormedPartBlockEntity> binding,Direction face,long version,NativeAccess.Target target,int id,long expiry) {}
    private record Reading(String text,int signal) {}

    static boolean supports(String key) { return KINDS.contains(key); }
    static boolean gardening(String key) { return GROW.equals(key) || GREENHOUSE.equals(key); }
    static boolean room(String key) { return CLEAN.equals(key) || gardening(key); }
    static boolean exteriorMarker(String key) { return GREENHOUSE.equals(key) || RBMK.equals(key); }

    /** Full environmental/assembly survey on commissioning and explicit access only. */
    static boolean valid(ServerLevel level,BlockPos root,NativeFrames.Layout layout) {
        var out=ServicePosts.outward(layout);
        return switch (layout.drawing().block()) {
            case CLEAN -> {
                var check=FilterStation.sample(level,root,out);
                yield check!=null && check.volume()>0;
            }
            case GREENHOUSE -> GreenhouseStation.valid(level,root,out);
            case GROW -> IrrigationStation.valid(level,root,out);
            case ORBIT -> OrbitStation.valid(level,root,out);
            case RBMK -> RbmkStation.valid(level,root,out);
            case REACTOR -> ContainmentStation.valid(level,root,out);
            default -> false;
        };
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("exile_station")
                .then(Commands.argument("ticket",IntegerArgumentType.integer())
                .then(Commands.argument("action",StringArgumentType.word()).executes(ctx->
                        apply(ctx.getSource().getPlayerOrException(),IntegerArgumentType.getInteger(ctx,"ticket"),
                                StringArgumentType.getString(ctx,"action"))?1:0))));
    }

    static int currentTicket(ServerPlayer player) {
        var ticket=sessions.get(player);
        return ticket==null?0:ticket.id();
    }

    static boolean apply(ServerPlayer player,int id,String action) {
        var t=sessions.get(player);
        if (t==null || id!=t.id() || t.expiry()<player.serverLevel().getGameTime()) return false;
        sessions.remove(player);
        var part=t.binding().get();
        if (part==null || part.isRemoved() || part.getLevel()!=player.serverLevel() || !part.fitted()
                || part.rack().revision(t.face())!=t.version()) return false;
        var access=NativeAccess.link(part,t.face());
        return t.target().matches(access) && interact(player,access,action);
    }
    static boolean open(ServerPlayer player,NativeAccess access) { return interact(player,access,"read"); }

    private static boolean interact(ServerPlayer player,NativeAccess a,String action) {
        var level=player.serverLevel();
        var part=a.part();
        var layout=a.design();
        var root=a.root();
        if (!player.isAlive() || player.isSpectator() || a.role()!=Role.PANEL || !layout.service() || a.level()!=level || !a.open()
                || !player.canInteractWithBlock(part.getBlockPos(),1) || !player.mayBuild()
                || !ServicePosts.permitted(player,root,layout) || !FrameSocket.clear(level,part.getBlockPos(),a.face()))
            return false;
        String key=layout.drawing().block();
        if (!supports(key)) return false;
        var local=part.supply;
        long now=level.getGameTime();
        var out=ServicePosts.outward(layout);
        boolean grow=gardening(key),clean=CLEAN.equals(key);
        if (!"read".equals(action) && !(grow && Set.of("zone","water","zones","lamps").contains(action))
                && !(clean && "flush".equals(action)) && !(room(key) && "vent".equals(action))) return false;
        if ("zone".equals(action)) {
            local.cycle();
            local.sample=-1;
            part.rack().dial(a.face(),-1);
            menu(player,a);
            return true;
        }
        // A Run contact only gates this station's paid actions. Zone selection, the
        // console and manual switch-off remain available when the cable goes dark.
        boolean run=StationSignal.permits(level,root,layout);
        if (!run && !"vent".equals(action) && !"lamps".equals(action))
            return fault(player,a,"Service paused. Check the Run contact on the Signal Interface.");
        boolean read="read".equals(action);
        int nominal=read ? (room(key)?8:24) : switch (action) {
            case "flush" -> 80;
            case "water" -> 16;
            default -> 4;
        };
        // One bounded, player-authorized service action. Never debit for an invalid target.
        if (local.lastPower>0 && now>=local.lastUse && now-local.lastUse<5) {
            menu(player,a);
            return true;
        }
        if ("zones".equals(action)) {
            var vessel=StationTools.pick(a,DockInterlock.FUEL);
            if (vessel==null) return fault(player,a,"Reconnect the Pressure Vessel.");
            int count=StationTools.irrigate(player,a,vessel,local.zone);
            if (count==0) return fault(player,a,"Check the selected beds, power, water and pressure line.");
            if (!a.open()) return true;
            local.record(a,16*count,now,15);
            part.rack().dial(a.face(),15);
            level.blockEvent(part.getBlockPos(),part.getBlockState().getBlock(),FaceRack.MOVE,a.face().get3DDataValue());
            player.sendSystemMessage(Component.literal("Watered "+count+" zone"+(count==1?"":"s")+" • "
                    +(250*count)+" mB • "+(16*count*EnergyUnits.JOULES_PER_FE)+" J used"));
            menu(player,a);
            return true;
        }
        var attachment=read?StationTools.pick(a,StationTools.REGULATOR)
                :"flush".equals(action)?StationTools.pick(a,StationTools.FAN):null;
        int base=read?StationTools.scanCost(level,attachment,nominal):nominal;
        var heat=read?StationHeat.inspect(a,base):null;
        int cost=heat==null?base:base-heat.saved();
        var supply=StationSupply.find(level,root,layout,Role.RECEIVER,s->s.getEnergyStored()>=cost);
        if (supply==null) return fault(player,a,"Supply "+cost*EnergyUnits.JOULES_PER_FE+" J at a Power Input.");
        var water="water".equals(action)?StationSupply.find(level,root,layout,Role.FLUID,s->s.water()>=250):null;
        if ("water".equals(action) && water==null) return fault(player,a,"Supply 250 mB of water to the Fluid Input.");
        Reading reading;
        if (read || "flush".equals(action)) {
            reading=observe(level,root,out,key,local,now,"flush".equals(action),StationTools.compression(attachment));
            if (reading==null) return fault(player,a,"Check the assembly, filters, openings and loaded area.");
            if (reading.signal()<0) return fault(player,a,reading.text());
        } else if ("water".equals(action)) {
            var target=GREENHOUSE.equals(key) ? GreenhouseStation.target(level,root,out,local.zone)
                    : IrrigationStation.irrigationTarget(level,root,out,local.zone);
            if (target==null || !level.hasChunkAt(target) || !level.mayInteract(player,target))
                return fault(player,a,"No accessible dry farmland in the selected zone.");
            var soil=level.getBlockState(target);
            if (!soil.is(Blocks.FARMLAND) || soil.getValue(FarmBlock.MOISTURE)>=7)
                return fault(player,a,"The selected bed is already wet.");
            supply.debit(cost,0);
            water.debit(0,250);
            if (!level.setBlock(target,soil.setValue(FarmBlock.MOISTURE,7),Block.UPDATE_CLIENTS)) {
                supply.receiveEnergy(cost,false);
                water.refill(250);
                return fault(player,a,"The bed did not accept water.");
            }
            reading=new Reading("Watered "+ZONES[local.zone]+" at "+target.toShortString()+" • 250 mB",15);
        } else {
            // Only the two floor-mounted service levers on the outer crossbar are eligible.
            if (!valid(level,root,layout)) return fault(player,a,"Check the room boundary.");
            var top=ServicePosts.isolator(root,layout);
            boolean vent="vent".equals(action);
            var at=top.relative(vent?out.getClockWise():out.getCounterClockWise());
            if (!level.hasChunkAt(at) || !level.mayInteract(player,at)) return false;
            var switchState=level.getBlockState(at);
            if (!switchState.is(Blocks.LEVER) || switchState.getValue(LeverBlock.FACE)!=AttachFace.FLOOR)
                return fault(player,a,"Fit a wired lever on the crossbar at "+at.toShortString()+".");
            if (!run && !switchState.getValue(LeverBlock.POWERED))
                return fault(player,a,"Service paused. Check the Run contact on the Signal Interface.");
            supply.debit(cost,0);
            var hit=new BlockHitResult(at.getCenter(),Direction.UP,at,false);
            if (!switchState.useWithoutItem(level,player,hit).consumesAction()) {
                supply.receiveEnergy(cost,false);
                return fault(player,a,"The contact is unavailable.");
            }
            boolean on=level.getBlockState(at).is(Blocks.LEVER) && level.getBlockState(at).getValue(LeverBlock.POWERED);
            if (vent) local.pressure=0;
            reading=new Reading((vent?"Ventilation":"Lighting")+" contact "+(on?"on":"off"),on?15:0);
        }
        if (read || "flush".equals(action)) supply.debit(cost,0);
        StationTools.paid(level,attachment,cost,read?nominal:0);
        local.record(a,cost,now,reading.signal());
        part.rack().dial(a.face(),reading.signal());
        level.blockEvent(part.getBlockPos(),part.getBlockState().getBlock(),FaceRack.MOVE,a.face().get3DDataValue());
        player.sendSystemMessage(Component.literal(reading.text()+(heat==null?"":heat.settle(level))+"\n⚡ "+cost*EnergyUnits.JOULES_PER_FE
                +" J used  •  "+supply.getEnergyStored()*EnergyUnits.JOULES_PER_FE+" J left"));
        menu(player,a);
        return true;
    }

    private static Reading observe(ServerLevel level,BlockPos root,Direction out,String key,
                                   StationSupply panel,long now,boolean pressurize,int pressureWork) {
        if (CLEAN.equals(key)) {
            var room=FilterStation.sample(level,root,out);
            // A failed or unavailable survey cannot preserve a former room's modeled head.
            if (room==null) {
                panel.pressure=0;
                panel.pressureTick=now;
                return null;
            }
            if (!room.ready()) {
                panel.pressure=0;
                panel.pressureTick=now;
            }
            long elapsed=now-panel.pressureTick;
            // This is the external fan's pressure model. It never grants the clean-room recipe condition.
            int stored=room.ready() && elapsed>=0 && elapsed<600
                    ? Math.max(0,panel.pressure-(int)(elapsed/20)):0;
            if (pressurize) {
                String problem=cleanPressureProblem(room,stored,pressureWork);
                if (problem!=null) return new Reading(problem,-1);
            }
            if (pressurize) {
                // 8 kJ per purge. The external fan changes conversion, never the room's filter limit.
                int raised=Math.min(10*room.filters(),pressureWork/Math.max(1,room.volume()));
                if (raised<=0) return null;
                stored=Math.min(30,stored+raised);
            }
            panel.pressure=stored;
            if (pressurize || elapsed<0 || elapsed>=600) panel.pressureTick=now;
            else panel.pressureTick+=elapsed/20*20;
            return new Reading(room.label()+"\nFiltered supply head "+stored+" Pa  •  "+room.volume()+" m³",
                    room.ready()?Math.max(1,stored/2):0);
        }
        if (GREENHOUSE.equals(key)) {
            var report=GreenhouseStation.report(level,root,out,panel.zone);
            return report==null?null:new Reading(report.text(),report.signal());
        }
        if (GROW.equals(key)) {
            var report=IrrigationStation.report(level,root,out,panel.zone);
            return report==null?null:new Reading(report.text(),report.signal());
        }
        if (ORBIT.equals(key)) {
            var report=OrbitStation.report(level,root,out);
            return report==null?null:new Reading(report.text(),report.signal());
        }
        if (RBMK.equals(key)) {
            var report=RbmkStation.report(level,root,out);
            return report==null?null:new Reading(report.text(),report.signal());
        }
        if (REACTOR.equals(key)) {
            var report=ContainmentStation.report(level,root,out);
            return report==null?null:new Reading(report.text(),report.signal());
        }
        return null;
    }

    // The failure is returned before debit; native room eligibility remains independent.
    static String cleanPressureProblem(FilterStation.Snapshot room,int stored,int pressureWork) {
        if (!room.ready() || room.filters()==0) return "Cannot pressurize: "+room.label();
        if (stored>=30) return "Filtered supply head is already at its 30 Pa limit.";
        if (pressureWork/Math.max(1,room.volume())<=0)
            return "The fan cannot raise head in this volume; increase compression or reduce the room volume.";
        return null;
    }

    private static boolean fault(ServerPlayer player,NativeAccess access,String problem) {
        access.part().supply.sample=-1;
        access.part().rack().dial(access.face(),-1);
        player.sendSystemMessage(Component.literal("⚠ "+problem).withStyle(ChatFormatting.GOLD));
        menu(player,access);
        return true;
    }
    private static MutableComponent button(int token,String key,String label) {
        return Component.literal("  ["+label+"]").withStyle(s->s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,"/exile_station "+token+" "+key)));
    }
    static String title(String key) {
        return switch(key) {
            case CLEAN -> "Clean Room";
            case GREENHOUSE -> "Greenhouse Services";
            case GROW -> "Grow Room";
            case RBMK -> "RBMK Service Monitor";
            case ORBIT -> "Beam Diagnostics";
            default -> "Reactor Monitor";
        };
    }
    private static void menu(ServerPlayer player,NativeAccess access) {
        var part=access.part();
        int id=++serial;
        sessions.put(player,new Ticket(new WeakReference<>(part),access.face(),access.revision(),access.target(),id,
                access.level().getGameTime()+400));
        String key=access.design().drawing().block();
        var actions=Component.literal(title(key)).withStyle(ChatFormatting.BOLD).append(button(id,"read","↻ Inspect"));
        if (CLEAN.equals(key)) actions.append(button(id,"flush","Filter and Pressurize"));
        if (gardening(key)) actions.append(button(id,"zone","Zone • "+ZONES[part.supply.zone]))
                .append(button(id,"water","Water Bed")).append(button(id,"lamps","Lights"));
        if (gardening(key) && StationTools.pick(access,DockInterlock.FUEL)!=null)
            actions.append(button(id,"zones","Water Zones"));
        if (room(key)) actions.append(button(id,"vent","Vent"));
        player.sendSystemMessage(actions);
    }
}
