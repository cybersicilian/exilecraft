package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.multiblock.form.SiteFrames;
import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import static com.cybersicilian.exile_core.defense.FortPlan.Effect.*;
import static com.cybersicilian.exile_core.defense.FortPlan.Job.*;
import com.cybersicilian.exile_core.multiblock.service.BatchFuel;
import com.cybersicilian.exile_core.progress.Acts;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.multiblock.MultiblockService;
import net.minecraft.world.phys.Vec3;

/** A commissioned turret keeps the identity of its site through damage, not on its item. */
public final class Fortification {
    /** Only surveying hardware scans at rest. A gate movement, a heard dig and a
     * charged support action have their own envelope, separate from turret recoil. */
    public record Display(FortPlan.Motion motion,BlockPos drive,int turn,boolean running,
                          Map<String,BlockPos> surfaces,long action,int duration,boolean supplied) {
        public float phase(double now) {
            double elapsed=now-action;
            if (!running || !supplied || duration<=0 || action<0 || !Double.isFinite(elapsed)
                    || elapsed<0 || elapsed>=duration) return 0;
            double p=elapsed/duration;
            return (float)(p*p*(3-2*p));
        }
        public boolean scanning() {
            return running && supplied && switch (motion) {
                case RADAR,DISH,SCOPE -> true;
                default -> false;
            };
        }
    }
    private long movement;
    private int duration;
    private ResourceLocation id;
    private int turn;
    private boolean framed;
    private final FrameRepairs repairs = new FrameRepairs();
    private final com.cybersicilian.exile_core.multiblock.SavedMaterials installed =
            new com.cybersicilian.exile_core.multiblock.SavedMaterials();
    private long nextSurvey, nextAction, burstUntil, nextSupport, nextAlarm;
    boolean raiseAlarm(long now) {
        if (now<nextAlarm) return false;
        nextAlarm=now+600;
        return true;
    }
    private FortPlan plan;
    private FortPlan.Survey survey;
    private Display display;
    private final List<GraveWarden> defenders=new ArrayList<>();
    void summon(Vec3 at, Mob target) { if (defenders.size()<8) defenders.add(new GraveWarden(at,target)); }
    final FortPanel.Readings readings=new FortPanel.Readings();
    final BatchFuel.Reserve reserve = new BatchFuel.Reserve();
    private boolean needsFuel;
    private boolean active;

    void refresh() { nextSurvey=0; }
    public Display display() { return display; }
    FortPlan plan() { return plan; }
    boolean has(FortPlan.Effect effect) { return survey != null && survey.has(effect); }
    boolean broken(char key) { return survey==null || survey.broken().contains(key); }
    boolean online() { return active && survey!=null && survey.works(); }
    boolean commissioned() { return id!=null; }
    boolean gun() { return plan!=null && plan.fuel()==null && plan.job()!=SEISMIC; }
    void shortage(TurretBlockEntity be,boolean empty) {
        if (needsFuel==empty) return;
        needsFuel=empty;
        if (empty) duration=0;
        if (be.getLevel() instanceof ServerLevel level) show(be,level);
    }
    void moved(TurretBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel level) || !online()) return;
        needsFuel=false;
        movement=level.getGameTime();
        duration=Math.clamp(interval(),4,40);
        show(be,level);
    }

    Optional<MachineHost> panel(TurretBlockEntity be) {
        return id==null || plan==null ? Optional.empty()
                : Optional.of(new FortPanel(be,plan,survey,turn,needsFuel,readings));
    }
    void shot(TurretBlockEntity be,long now) {
        readings.pulse(be,Math.clamp(nextAction-now,1,Integer.MAX_VALUE));
    }
    int radius() { return survey.range(plan.range()); }
    int interval() {
        return survey.interval(plan.interval());
    }
    boolean ready(long now) { return now >= nextAction; }
    void retry(long now) { nextAction=now+Math.min(10,interval()); }
    void fired(long now) {
        if (has(BARREL) && now >= burstUntil) {
            nextAction=now+4;
            burstUntil=now+interval()+4;
        } else nextAction=now+interval();
    }

    BlockPos point(char key) {
        var c = plan.rotations().get(turn).stream().filter(cell -> cell.key()==key).findFirst().orElseThrow();
        return new BlockPos(c.dx(),c.dy(),c.dz());
    }
    List<BlockPos> positions(char key, BlockPos origin) {
        return plan.rotations().get(turn).stream().filter(c -> c.key()==key)
                .map(c -> origin.offset(c.dx(),c.dy(),c.dz())).toList();
    }

    void save(CompoundTag tag) {
        if (id==null) return;
        var site = new CompoundTag();
        site.putString("id",id.toString());
        site.putInt("turn",turn);
        if (framed) site.putBoolean("machineFrames",true);
        reserve.save(site);
        repairs.save(site);
        installed.save(site);
        tag.put("fortification",site);
    }

    void sync(CompoundTag tag) {
        if (display==null) return;
        tag.putString("motion",display.motion().name());
        tag.putLong("drive",display.drive().asLong());
        tag.putInt("turn",display.turn());
        tag.putBoolean("running",display.running());
        tag.putLong("driveAction",display.action());
        tag.putInt("driveTicks",display.duration());
        tag.putBoolean("driveStarved",!display.supplied());
        var sources=new CompoundTag();
        display.surfaces().forEach((key,pos) -> sources.putLong(key,pos.asLong()));
        tag.put("surfaces",sources);
    }

    void load(CompoundTag tag) {
        var site=tag.getCompound("fortification");
        id=site.contains("id")?ResourceLocation.tryParse(site.getString("id")):null;
        turn=site.getInt("turn") & 3;
        framed=site.getBoolean("machineFrames");
        reserve.load(site);
        repairs.load(site);
        installed.load(site, id != null);
        plan=null;
        survey=null;
        active=false;
        nextSurvey=0;
        readings.clear();
        needsFuel=false;
        display=null;
        movement=0;
        duration=0;
        if (tag.contains("motion")) {
            var sources=tag.getCompound("surfaces");
            var offsets=new HashMap<String,BlockPos>();
            for (String key : sources.getAllKeys()) offsets.put(key,BlockPos.of(sources.getLong(key)));
            FortPlan.Motion motion;
            try { motion=FortPlan.Motion.valueOf(tag.getString("motion")); }
            catch (IllegalArgumentException badMotion) { return; }
            display=new Display(motion,
                    BlockPos.of(tag.getLong("drive")),tag.getInt("turn")&3,tag.getBoolean("running"),Map.copyOf(offsets),
                    tag.getLong("driveAction"),tag.contains("driveAction") ? Math.clamp(tag.getInt("driveTicks"),0,40) : 0,
                    !tag.getBoolean("driveStarved"));
        }
    }

    boolean inspect(TurretBlockEntity be, ServerLevel level, ServerPlayer player) {
        var pos=be.getBlockPos();
        if (id==null) {
            if (!player.mayBuild()) return false;
            // The drawing owns the magazine palette. Never require a retired block before it can match.
            var magazine=MultiblockService.info(level.getBlockState(pos.below()));
            for (var candidate:FortPlan.all()) {
                if (!candidate.accepts(be.getBlockState())) continue;
                if (!BlockMatcher.anyMatches(candidate.definition().pattern().keys().get('M'),magazine)) continue;
                for (int r=0;r<4;r++) {
                    var check=candidate.scan(level,pos,r);
                    if (check==null) continue;
                    boolean alternative=check.missing()!=0;
                    if (alternative) {
                        if (!SiteFrames.admitted(level,pos,candidate.definition().id(),r)) continue;
                        check=candidate.scan(level,pos,r,null,true);
                    }
                    if (check==null || check.missing()!=0) continue;
                    int act=candidate.definition().act();
                    if (!player.isCreative() && Acts.of(player)<act) {
                        player.displayClientMessage(Component.literal("Requires Act " + act),true);
                        return true;
                    }
                    id=candidate.definition().id();
                    turn=r;
                    framed=alternative;
                    be.setChanged();
                    break;
                }
                if (id!=null) break;
            }
            if (id==null) return false;
        }
        survey(be,level);
        var label=Component.translatableWithFallback(id.getNamespace()+".multiblock."+id.getPath(),
                id.getPath().substring(id.getPath().lastIndexOf('/')+1).replace('_',' '));
        String info;
        if (survey==null) info="Waiting for the full site";
        else if (survey.missing()>0) {
            var fault=pos.offset(survey.firstFault());
            info=survey.missing()+" missing · repair at "+fault.toShortString();
        } else {
            // A complete reinspection counts for shared posts and older saves too.
            com.cybersicilian.exile_core.hints.ExileHints.fire(player, "exile_core:commissioned", id.toString());
            com.cybersicilian.exile_core.progress.OperatorCredit.attend(be, player);
            var mode=be.settings().stoodDown()?Component.translatable("exile_core.machine.post.hold")
                    :needsFuel && plan.fuel()!=null?Component.translatable("exile_core.machine.post.supply",plan.fuel().label())
                    :Component.translatable("exile_core.machine.post.ready");
            if (reserve.left()>0) mode.append(" · ").append(Component.translatable("exile_core.machine.post.reserve"))
                    .append(" ×"+reserve.left());
            var upgrades=survey.effects().stream().map(e -> e.name().toLowerCase(Locale.ROOT)).sorted().toList();
            label.append(" · ").append(mode);
            info=radius()+" blocks"+(upgrades.isEmpty()?"":" · "+String.join(", ",upgrades));
        }
        player.displayClientMessage(label.append(" · "+info),true);
        return true;
    }

    /** A patch replaces a missing frame cell using the same material contract as the survey. */
    public boolean patch(TurretBlockEntity controller,ServerPlayer p,net.minecraft.world.item.ItemStack material){
        if(!p.mayBuild() || id==null || material.isEmpty() || material!=p.getMainHandItem())return false;
        var part=material.getItem() instanceof net.minecraft.world.item.BlockItem block ? block : null;
        var level=p.serverLevel();
        var origin=controller.getBlockPos();
        var raid=level.getRaidAt(origin);
        if(raid==null || raid.isOver())return false;
        survey(controller,level);
        if(survey==null || (survey.missing()==0 && (part==null || !repairs.braced())))return false;
        var keys=plan.construction(framed).pattern().keys();
        var actual=part==null ? null : MultiblockService.info(part.getBlock().defaultBlockState());
        for(var cell:plan.rotations().get(turn)){
            var at=origin.offset(cell.dx(),cell.dy(),cell.dz());
            if(!keys.containsKey(cell.key()) || !level.isEmptyBlock(at) || at.distSqr(origin)>256 || !level.mayInteract(p,at)
                    || !p.mayUseItemAt(at,net.minecraft.core.Direction.UP,material)
                    || com.cybersicilian.exile_core.lockpick.Locks.keepsOut(level,at,p))continue;
            if(part==null) {
                var brace=repairs.effective(cell,level.getBlockState(at));
                if(!brace.isAir() || !repairs.fitsPlan(cell,keys.get(cell.key()))
                        || !repairs.fit(cell,material,raid.getId()))continue;
                material.consume(1,p);
                survey(controller,level);
                p.displayClientMessage(Component.literal("Frame braced for this raid"),true);
                return true;
            }
            if(!BlockMatcher.anyMatches(keys.get(cell.key()),actual))continue;
            var hit=new net.minecraft.world.phys.BlockHitResult(at.getCenter(),net.minecraft.core.Direction.UP,at,false);
            var use=new net.minecraft.world.item.context.UseOnContext(p,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
            if(!part.place(new net.minecraft.world.item.context.BlockPlaceContext(use)).consumesAction())return false;
            survey(controller,level);
            return true;
        }
        return false;
    }

    private void survey(TurretBlockEntity be, ServerLevel level) {
        var current=FortPlan.get(id);
        if (plan!=current) {
            readings.clear();
            duration=0;
            needsFuel=false;
            if (current!=null && reserve.reconcile(current.fuel())) be.setChanged();
        }
        plan=current;
        if(repairs.braced()){
            var raid=level.getRaidAt(be.getBlockPos());
            repairs.checkRaid(raid==null || raid.isOver() ? -1 : raid.getId());
        }
        survey=plan!=null && plan.accepts(be.getBlockState()) ? plan.scan(level,be.getBlockPos(),turn,repairs,framed,installed,be::setChanged) : null;
        be.frameSite().select(framed && survey!=null && survey.works() ? id : null,turn);
        if(repairs.changed())be.setChanged();
        if (survey!=null && plan.job()==SEISMIC) ListeningDrums.register(level,be.getBlockPos());
        else ListeningDrums.forget(level,be.getBlockPos());
        if (needsFuel && survey!=null && FortActions.restocked(level,be,this)) needsFuel=false;
        nextSurvey=level.getGameTime()+20;
        show(be,level);
    }

    private void show(TurretBlockEntity be, ServerLevel level) {
        active=!be.settings().stoodDown();
        // Use this survey's result. The panel never scans a frame or a magazine by itself.
        if (MachinePlates.watched(level,be.getBlockPos()))
            panel(be).ifPresentOrElse(MachineHost::refreshPlate,()->BlockPlates.refresh(be,Optional.empty()));
        if (!online()) duration=0;
        var view=survey==null || broken('!') ? null : new Display(plan.motion(),point('!'),turn,online(),
                plan.surfaces().get(turn),movement,duration,!needsFuel);
        if (!Objects.equals(view,display)) {
            display=view;
            var state=be.getBlockState();
            level.sendBlockUpdated(be.getBlockPos(),state,state,Block.UPDATE_CLIENTS);
        }
    }

    /** Returns true when the special controller owns this tick, including during repairs. */
    boolean tick(TurretBlockEntity be, ServerLevel level, Launcher launcher) {
        if (id==null) return false;
        long now=level.getGameTime();
        if (now>=nextSurvey || plan!=FortPlan.get(id)) survey(be,level);
        if (active != (!be.settings().stoodDown())) show(be,level);
        if (!online()) {
            defenders.clear();
            launcher.idle(level,be.getBlockPos());
            return true;
        }
        if (!defenders.isEmpty()) defenders.removeIf(warden -> warden.finished(level));
        if (plan.job()==GATE || plan.job()==WATCH || (!gun() && plan.job()!=SEISMIC)) {
            if (now>=nextSupport) {
                nextSupport=now+interval();
                FortActions.run(level,be,this);
            }
        }
        if (!gun()) {
            launcher.idle(level,be.getBlockPos());
            return true;
        }
        return !ready(now);
    }

    Mob target(ServerLevel level, Vec3 muzzle, TurretBlockEntity be) {
        var priority=be.settings().priority();
        boolean flak=plan.job()==FLAK;
        var zone=com.cybersicilian.exile_core.skills.SentryOrders.zone(level,be);
        java.util.function.Predicate<Mob> eligible=m -> (!flak || TurretBlockEntity.flier(m))
                && (zone==null || m.blockPosition().closerThan(zone,8));
        if (has(LINK)) {
            var marked=TurretBlockEntity.target(level,muzzle,radius(),priority,
                    eligible.and(m -> FortActions.marked(m,level)));
            if (marked!=null) return marked;
        }
        return TurretBlockEntity.target(level,muzzle,radius(),priority,eligible);
    }
}
