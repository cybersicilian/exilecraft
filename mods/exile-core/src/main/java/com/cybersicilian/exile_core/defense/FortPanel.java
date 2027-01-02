package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.panel.BlockEntityHost;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel.*;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.MachineRecord;
import com.cybersicilian.exile_core.multiblock.panel.PanelSignals.Point;
import com.cybersicilian.exile_core.part.Turned;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Instrument the last inspection and launcher check. No rescan, simulated extraction,
 * target search or command ownership on panel open. Orders stay at the Command Post.
 */
final class FortPanel extends BlockEntityHost<TurretBlockEntity> implements MachineHost.Monitor {
    private static final String KEY="exile_core.machine.post.";
    private final FortPlan plan;
    private final FortPlan.Survey frame;
    private final int turn;
    private final boolean shortage;
    private final Readings readings;
    private final long now;

    /** These signals belong to the live mechanism. Only the history of completed actions is saved. */
    static final class Readings {
        int rounds=-1,period;
        boolean checked,aim,supplyChecked;
        long started;
        void clear() {
            rounds=-1;
            period=0;
            supplyChecked=checked=aim=false;
        }
        void load(boolean muzzle,int count) {
            rounds=count;
            aim=muzzle;
            checked=true;
        }
        void pulse(TurretBlockEntity be,int ticks) {
            var store=BlockEntityHost.store(be);
            MachineRecord.observe(store,1);
            if (be.fort().online()) com.cybersicilian.exile_core.progress.OperatorCredit.finish(be, be.fort().plan().definition().id().toString());
            store.changed();
            started=store.level().getGameTime();
            period=ticks;
        }
    }

    FortPanel(TurretBlockEntity be,FortPlan plan,FortPlan.Survey frame,int turn,boolean shortage,Readings readings) {
        super(be);
        this.plan=plan;
        this.frame=frame;
        this.turn=turn;
        this.shortage=shortage;
        this.readings=readings;
        this.now=level().getGameTime();
    }
    @Override public Component name() {
        String path=plan.definition().id().getPath();
        String key=path.substring(path.lastIndexOf('/')+1);
        return Component.translatableWithFallback(KEY+key,key.replace('_',' '));
    }
    @Override public Era era() { return Era.ofAct(plan.definition().act()); }

    private boolean gun() { return be.fort().gun() && readings.checked; }
    private boolean cycle() { return readings.period>0 && now>=readings.started && now-readings.started<readings.period; }
    private long elapsed() { return Math.clamp(now-readings.started,0,readings.period); }
    private boolean held() { return be.settings().stoodDown(); }
    private boolean clear() { return frame!=null && frame.works() && !held(); }
    private State problem(Kind kind,String key) {
        return State.of(kind,Component.translatable(KEY+key));
    }

    @Override public State state() {
        if (frame==null) return problem(Kind.IDLE,"waiting");
        if (frame.missing()>0 && frame.firstFault()!=null) {
            var fault=controllerPos().offset(frame.firstFault());
            var text=Component.translatable(KEY+"repair",frame.missing(),fault.toShortString());
            Kind kind=!frame.works()?Kind.BLOCKED:!held() && cycle()?Kind.WORKING:Kind.IDLE;
            return State.of(kind,text).pointing(fault,ItemStack.EMPTY);
        }
        if (held()) return problem(Kind.IDLE,"hold");
        if (gun() && !readings.aim) return problem(Kind.BLOCKED,"muzzle").pointing(controllerPos(),ItemStack.EMPTY);
        if (cycle()) return problem(Kind.WORKING,"recover");
        if (gun() && readings.rounds==0) return problem(Kind.STARVED,"empty").pointing(controllerPos().below(),ItemStack.EMPTY);
        if (shortage && plan.fuel()!=null)
            return State.of(Kind.STARVED,Component.translatable(KEY+"supply",plan.fuel().label()))
                    .pointing(controllerPos().below(),ItemStack.EMPTY);
        return problem(Kind.IDLE,"ready");
    }

    @Override public List<Gauge> gauges() {
        if (frame==null) return List.of();
        int count=frame.total()-frame.missing();
        var result=new ArrayList<Gauge>();
        result.add(new Gauge(Cue.Gauge.LIFE,Items.STONE_BRICKS,count/(float)Math.max(1,frame.total()),
                count+"/"+frame.total(),"",KEY+"frame"));
        if (gun() && readings.rounds>=0)
            result.add(new Gauge(Cue.Gauge.FILL,Items.CHEST,Math.min(1,readings.rounds/(float)TurretBlockEntity.FULL),
                    Integer.toString(readings.rounds),"",KEY+"rounds"));
        if (plan.fuel()!=null && plan.fuel().prepared()!=null) {
            var fuel=plan.fuel();
            int left=be.fort().reserve.left();
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(fuel.prepared()).ifPresent(item ->
                    result.add(new Gauge(Cue.Gauge.FILL,item,left/(float)fuel.uses(),
                            left+"/"+fuel.uses(),"",KEY+"reserve")));
        }
        // Last survey, before the live drum count, line-of-sight and targeting filters.
        int radius=frame.range(plan.range());
        result.add(new Gauge(Cue.Gauge.PROGRESS,Items.SPYGLASS,Math.min(1,radius/(float)Math.max(1,plan.range())),
                Integer.toString(radius),KEY+"blocks",KEY+"range"));
        return List.copyOf(result);
    }

    @Override public Flow flow() {
        return clear() && readings.period>0?new Flow(List.of(),elapsed()/(float)readings.period,List.of()):Flow.NONE;
    }

    private static Point gate(String name,boolean yes) {
        return new Point("gate."+name,yes?1:0,1,1,"",KEY+name);
    }
    @Override public List<Point> instruments() {
        var out=new ArrayList<Point>();
        out.add(gate("order",!held()));
        out.add(gate("frame",frame!=null && frame.works()));
        if (clear()) {
            if (gun()) {
                out.add(gate("aim",readings.aim));
                if (readings.rounds>=0) {
                    out.add(gate("rounds",readings.rounds>0));
                    out.add(new Point("load",readings.rounds,TurretBlockEntity.FULL,0,"",KEY+"rounds"));
                }
            }
            if (plan.fuel()!=null && readings.supplyChecked) out.add(gate("fuel",!shortage));
            if (readings.period>0) out.add(Point.cycle(elapsed(),readings.period));
        }
        return List.copyOf(out);
    }

    /** A base presents a short recessed face. On enclosed drawings the nearest exposed solid
     * frame cell can carry the face. Never attach to a neighbour outside this drawing. */
    @Override protected Optional<BlockPlates.Placing> plateAt() {
        var origin=controllerPos();
        var level=level();
        var front=Turned.facing(be.getBlockState());
        var order=List.of(front,front.getClockWise(),front.getCounterClockWise(),front.getOpposite());
        for (var side:order) {
            var cell=origin.relative(side);
            if (!level.isLoaded(cell) || !level.getBlockState(cell).isAir()) continue;
            boolean flush=front.getOpposite()==side && be.getBlockState().getBlock() instanceof TurretBlock t
                    && t.kind()==TurretBlock.Kind.CANNON;
            return Optional.of(new BlockPlates.Placing(BlockPos.ZERO,side,MachinePlates.Mount.ofTexels(.78f,4,flush?0:1)));
        }
        for (Direction side:order) {
            var cell=origin.relative(side);
            if (!level.isLoaded(cell) || !level.isLoaded(cell.relative(side))
                    || !level.getBlockState(cell.relative(side)).isAir()) continue;
            if (level.getBlockEntity(cell)!=null || !level.getBlockState(cell).isFaceSturdy(level,cell,side)) continue;
            for (var piece:plan.rotations().get(turn)) {
                if (piece.dy()==0 && piece.dx()==side.getStepX() && piece.dz()==side.getStepZ()
                        && plan.definition().pattern().keys().containsKey(piece.key()))
                    return Optional.of(new BlockPlates.Placing(cell.subtract(origin),side));
            }
        }
        return Optional.empty();
    }
}
