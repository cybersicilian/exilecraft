package com.cybersicilian.exile_core.multiblock.form;

import java.util.EnumMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static com.cybersicilian.exile_core.multiblock.form.FrameSocket.Role;

/** Only fitted members allocate this. A transfer window belongs to a face, so remounting a
 * module cannot reset it. Cached grips expire on edits to their face, never on a neighbour's. */
public final class FaceRack {
    private static final String KEY="facades";
    static final int MOVE=61, DIAL=62;
    private final FormedPartBlockEntity part;
    private final Map<Direction,Mount> mounts=new EnumMap<>(Direction.class);

    private final class Mount {
        ItemStack stack=ItemStack.EMPTY;
        final FrameRates rates;
        long revision;
        long motion=Long.MIN_VALUE;
        boolean demand;
        boolean enabled=true;
        boolean guarded;
        boolean carried;
        AssemblerCells.Consent pair;
        int priority=1;
        int channel=-1;
        long ready;
        long worked;
        int dial=-1, previous=-1;
        long adjusted=Long.MIN_VALUE;
        SignalPlate signal;
        Mount(Direction face) { rates=new FrameRates(part,face); }
    }

    private boolean annex;
    private BlockPos bound;
    private java.util.UUID builder;
    private java.lang.ref.WeakReference<ServerPlayer> installer;
    boolean annex() { return annex; }
    BlockPos binding() { return bound; }
    boolean canRefit(ServerPlayer actor,boolean removing) {
        if (bound==null) return builder==null || builder.equals(actor.getUUID());
        var level=actor.serverLevel();
        if (level.hasChunkAt(bound)) return ControllerRights.permits(actor,bound,ControllerRights.Action.FIT);
        // Never load a distant owner from a click. Allow the original builder
        // to take paid parts back from a dark branch, never to add benefits there.
        return removing && actor.getUUID().equals(builder);
    }
    void commission(ServerPlayer player) {
        if (!annex) {
            annex=true;
            builder=player.getUUID();
            installer=new java.lang.ref.WeakReference<>(player);
        }
    }

    /** Only the placer may initially lend this loose rack to a machine. A reconnect
     * must use the saved owner, even when the other half of a loop is unloaded. */
    boolean bind(ServerLevel level, BlockPos host) {
        if (!annex || bracket()==null) return false;
        if (bound!=null) return bound.equals(host);
        var player=builder==null ? null : level.getServer().getPlayerList().getPlayer(builder);
        if (player==null && installer!=null) player=installer.get();
        if (player==null || !player.isAlive() || player.isRemoved() || player.serverLevel()!=level || !player.mayBuild()
                || !ControllerRights.permits(player,host,ControllerRights.Action.FIT)
                || !level.mayInteract(player,part.getBlockPos())) return false;
        bound=host.immutable();
        installer=null;
        part.setChanged();
        return true;
    }
    FrameTool bracket() {
        for (var side:faces()) if (module(side) instanceof FrameTool tool && tool.rack()) return tool;
        return null;
    }
    boolean enabled(Direction side) {
        var m=mounts.get(side);
        return m!=null && m.enabled;
    }
    int priority(Direction side) { return mounts.containsKey(side) ? mounts.get(side).priority : 1; }
    int channel(Direction side) { return mounts.containsKey(side)?mounts.get(side).channel:-1; }
    boolean ready(Direction side,long tick) { return mounts.containsKey(side) && mounts.get(side).ready<=tick; }
    long worked(Direction side) { return mounts.containsKey(side)?mounts.get(side).worked:0; }
    void stroke(Direction side,long until,int units) {
        var mount=mounts.get(side);
        if (mount!=null && units>0) {
            mount.ready=until;
            mount.worked+=units;
            part.setChanged();
        }
    }
    boolean adjust(Direction side,long revision,boolean enabled,int priority,int channel) {
        var m=mounts.get(side);
        if (m==null || !(part.getLevel() instanceof ServerLevel) || revision!=m.revision
                || !(module(side) instanceof FrameTool tool) || tool.connector() || tool.rack()
                || priority<0 || priority>3 || channel< -1 || channel>7) return false;
        if (m.enabled==enabled && m.priority==priority && m.channel==channel) return true;
        m.channel=channel;
        m.enabled=enabled;
        m.priority=priority;
        m.revision++;
        part.setChanged();
        RackGrid.changed(part);
        return true;
    }

    FaceRack(FormedPartBlockEntity part) { this.part=part; }
    public Set<Direction> faces() { return java.util.Collections.unmodifiableSet(mounts.keySet()); }

    public ItemStack item(Direction face) {
        var mount=mounts.get(face);
        return mount==null ? ItemStack.EMPTY : mount.stack.copy();
    }
    public FacadeItem module(Direction face) {
        var mount=mounts.get(face);
        return mount!=null && mount.stack.getItem() instanceof FacadeItem item ? item : null;
    }
    public Role role(Direction face) {
        var mount=mounts.get(face);
        return mount!=null && mount.stack.getItem() instanceof FacadeItem item ? item.role() : Role.FRAME;
    }
    public long revision(Direction face) { return mounts.containsKey(face)?mounts.get(face).revision:0; }
    FrameRates rates(Direction face) { return mounts.get(face).rates; }
    boolean demand(Direction face) { return mounts.containsKey(face) && mounts.get(face).demand; }
    void demand(Direction face,boolean value) {
        var mount=mounts.get(face);
        if (mount==null || mount.demand==value) return;
        mount.demand=value;
        part.getLevel().updateNeighbourForOutputSignal(part.getBlockPos(),part.getBlockState().getBlock());
    }

    SignalPlate signal(Direction face) {
        var mount=mounts.get(face);
        return mount==null?null:mount.signal;
    }

    boolean program(Direction face,com.cybersicilian.exile.rules.wiring.SignalProgram config) {
        var previous=signal(face);
        if (previous==null || !(part.getLevel() instanceof ServerLevel)
                || ServicePosts.is(part) && !StationSignal.supported(config))
            return false;
        if (!previous.invalid() && previous.program.equals(config)) return true;
        var mount=mounts.get(face);
        mount.signal=new SignalPlate(config);
        mount.revision++;
        demand(face,false);
        FrameSignals.changed(part);
        part.setChanged();
        return true;
    }

    boolean teach(Direction face,ItemStack held,boolean deny) {
        if (role(face)!=Role.INPUT && role(face)!=Role.OUTPUT || !(part.getLevel() instanceof ServerLevel)) return false;
        var old=rates(face).policy();
        var next=HatchPolicy.decode(role(face),module(face).grade(),deny?HatchPolicy.Mode.DENY:HatchPolicy.Mode.ALLOW,
                "@sample",old.rate(),old.batch(),old.reserve());
        return configure(face,next,held);
    }

    boolean configure(Direction face,HatchPolicy policy) { return configure(face,policy,ItemStack.EMPTY); }

    private boolean configure(Direction face,HatchPolicy policy,ItemStack held) {
        if (!role(face).rated() || !(part.getLevel() instanceof ServerLevel level)) return false;
        var mount=mounts.get(face);
        if (!held.isEmpty()) {
            if (!mount.rates.sample(held)) return false;
        } else if (mount.rates.policy().equals(policy)) return true;
        if (!mount.rates.policy(policy)) return false;
        mount.revision++;
        part.setChanged();
        level.invalidateCapabilities(part.getBlockPos());
        return true;
    }

    AssemblerCells.Consent pair(Direction side) {
        var m=mounts.get(side);
        return m==null?null:m.pair;
    }
    void pair(Direction side,AssemblerCells.Consent value) {
        var m=mounts.get(side);
        m.pair=value;
        m.revision++;
        part.setChanged();
        if (part.getLevel() instanceof ServerLevel level) level.invalidateCapabilities(part.getBlockPos());
    }

    // This receipt follows one uninterrupted installation. New fittings, including
    // a replacement of the same grade, can never acquire a receipt by saving.
    boolean paidBeforeChange(Direction face,Role role) {
        var mount=mounts.get(face);
        return mount!=null && mount.carried && !mount.stack.isEmpty() && role(face)==role;
    }

    boolean guarded(Direction face) { return mounts.containsKey(face) && mounts.get(face).guarded; }
    boolean toggleGuard(Direction face) {
        var mount=mounts.get(face);
        mount.guarded=!mount.guarded;
        mount.revision++;
        part.setChanged();
        if (part.getLevel() instanceof ServerLevel level) level.invalidateCapabilities(part.getBlockPos());
        return mount.guarded;
    }

    void replace(Direction face, ItemStack stack) {
        var mount=mounts.computeIfAbsent(face,Mount::new);
        if (role(face)==Role.PANEL && ServicePosts.is(part)) {
            part.supply.sample=-1;
            part.supply.pressure=0;
        }
        mount.pair=null;
        mount.guarded=false;
        mount.carried=false;
        mount.stack=stack.copyWithCount(1);
        if (part.getLevel() instanceof ServerLevel level && !part.stationFamily().isEmpty()) {
            part.supply.recover(level,faces().stream().noneMatch(f->role(f)==Role.RECEIVER),
                    faces().stream().noneMatch(f->role(f)==Role.FLUID));
        }
        RackGrid.refit(part,face);
        mount.channel=-1;
        mount.worked=0;
        // A hot swap cannot reset this socket's previous work deadline.
        mount.enabled=true;
        mount.priority=1;
        mount.rates.policy(HatchPolicy.OPEN);
        mount.signal=role(face)==Role.SIGNAL?new SignalPlate(ServicePosts.is(part)
                ? ServiceReadings.DEFAULT:com.cybersicilian.exile.rules.wiring.SignalProgram.DEFAULT):null;
        mount.revision++;
        mount.motion=Long.MIN_VALUE;
        mount.dial=mount.previous=-1;
        mount.adjusted=Long.MIN_VALUE;
        demand(face,false);
        part.refitted();
        FrameSignals.changed(part);
        FrameDrives.changed(part);
        NativeWork.changed(part);
        RackGrid.changed(part);
        NativeSignals.refit(part);
        part.setChanged();
        var level=part.getLevel();
        var pos=part.getBlockPos();
        var state=part.getBlockState();
        level.invalidateCapabilities(pos);
        level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
        var adjacent=pos.relative(face);
        if (!level.isClientSide && level.isLoaded(adjacent)
                && level.getBlockEntity(adjacent) instanceof WireBundleBlockEntity wire
                && !wire.isRemoved() && wire.isSignal()) wire.relink();
        if (role(face)==Role.RELAY) level.scheduleTick(pos,state.getBlock(),1);
    }

    void drop(ServerLevel level) {
        part.supply.recover(level,true,true);
        FrameDrives.forget(part);
        RackGrid.forget(part);
        for (var mount:mounts.values()) {
            var item=FacadeItem.recovered(mount.stack);
            mount.carried=false;
            mount.stack=ItemStack.EMPTY;
            mount.signal=null;
            mount.revision++;
            if (!item.isEmpty()) Block.popResource(level,part.getBlockPos(),item);
        }
        NativeSignals.refit(part);
    }

    // Publish only changes to the visible detent. An unknown reading parks the pointer below zero.
    void dial(Direction face,int mark) {
        var mount=mounts.get(face);
        if (mount==null || mark< -1 || mark>15 || mount.dial==mark || part.getLevel()==null) return;
        mount.previous=mount.dial;
        mount.dial=mark;
        mount.adjusted=part.getLevel().getGameTime();
        if (part.getLevel() instanceof ServerLevel level)
            level.blockEvent(part.getBlockPos(),part.getBlockState().getBlock(),DIAL,(mark+1)*8+face.get3DDataValue());
    }

    public int lamp(Direction face) {
        var mount=mounts.get(face);
        return mount==null ? -1 : mount.dial;
    }

    public float pointer(Direction face,float partial) {
        var mount=mounts.get(face);
        if (mount==null || part.getLevel()==null) return -1;
        if (mount.adjusted==Long.MIN_VALUE) return mount.dial;
        long ticks=part.getLevel().getGameTime()-mount.adjusted;
        if (ticks>=4 || ticks<0) return mount.dial;
        return net.minecraft.util.Mth.lerp((ticks+partial)*.25f,mount.previous,mount.dial);
    }

    // A new cargo description can arrive in the same tick as a gate
    // event. Preserve a stroke only for the same physical fitting.
    void continueMotion(FaceRack previous) {
        mounts.forEach((face,mount)->{
            var before=previous.mounts.get(face);
            if (before!=null && before.revision==mount.revision && ItemStack.isSameItemSameComponents(before.stack,mount.stack))
                mount.motion=before.motion;
        });
    }

    void move(Direction face) {
        var mount=mounts.get(face);
        if (mount!=null && part.getLevel()!=null) mount.motion=part.getLevel().getGameTime();
    }
    public float turn(Direction face,float partial) {
        var mount=mounts.get(face);
        if (mount==null || mount.motion==Long.MIN_VALUE || part.getLevel()==null) return 0;
        long elapsed=part.getLevel().getGameTime()-mount.motion;
        if (elapsed<0 || elapsed>=16) return 0;
        float u=Math.clamp((elapsed+partial)/16,0f,1f);
        return u*u*(3-2*u);
    }
    public float progress(Direction face,float partial) {
        var mount=mounts.get(face);
        if (mount==null || mount.motion==Long.MIN_VALUE || part.getLevel()==null) return 0;
        long elapsed=part.getLevel().getGameTime()-mount.motion;
        return elapsed<0 || elapsed>=8 ? 0 : (float)Math.sin(Math.PI*(elapsed+partial)/8);
    }

    void write(CompoundTag tag,HolderLookup.Provider registries,boolean client) {
        var faces=new CompoundTag();
        var usage=new CompoundTag();
        var programs=new CompoundTag();
        var settings=new CompoundTag();
        var pointers=new CompoundTag();
        var revisions=new CompoundTag();
        var controls=new CompoundTag();
        var clock=new CompoundTag();
        if (annex) {
            tag.putBoolean("upgrade_rack",true);
            if (!client && bound!=null) tag.putLong("rack_owner",bound.asLong());
            if (!client && builder!=null) tag.putUUID("rack_builder",builder);
        }
        for (var e:mounts.entrySet()) {
            if (!client) {
                var policy=e.getValue().rates.policy();
                if (!policy.equals(HatchPolicy.OPEN)) {
                    var saved=policy.save();
                    if (policy.usesSample()) saved.put("sample",e.getValue().rates.sample().save(registries));
                    settings.put(e.getKey().getName(),saved);
                }
                if (e.getValue().signal!=null) programs.put(e.getKey().getName(),e.getValue().signal.save());
                var spent=new CompoundTag();
                e.getValue().rates.save(spent);
                if (!spent.isEmpty()) usage.put(e.getKey().getName(),spent);
            }
            if (client && e.getValue().dial>=0) pointers.putByte(e.getKey().getName(),(byte)e.getValue().dial);
            if (role(e.getKey())==Role.UPGRADE) {
                var m=e.getValue();
                controls.putByte(e.getKey().getName(),(byte)(m.priority | (m.enabled?4:0) | ((m.channel+1)<<3)));
                if (!client) {
                    clock.putLong(e.getKey().getName(),m.ready);
                    clock.putLong("n_"+e.getKey().getName(),m.worked);
                }
            }
            if (!client && e.getValue().pair!=null) {
                var pairing=e.getValue().pair;
                tag.putLong("cell_peer_"+e.getKey().getName(),pairing.root().asLong());
                tag.putUUID("cell_owner_"+e.getKey().getName(),pairing.builder());
            }
            if (e.getValue().guarded) tag.putBoolean("service_guard_"+e.getKey().getName(),true);
            if (e.getValue().revision!=0) revisions.putLong(e.getKey().getName(),e.getValue().revision);
            var item=e.getValue().stack;
            if (!item.isEmpty()) faces.put(e.getKey().getName(),(client?new ItemStack(item.getItem()):item).save(registries));
        }
        int carried=0;
        for (var e:mounts.entrySet()) {
            if (e.getValue().carried && !e.getValue().stack.isEmpty())
                carried|=1 << e.getKey().get3DDataValue();
        }
        // An explicit zero distinguishes newly built racks from old, unversioned saves.
        tag.putInt("original_paid_faces",carried);
        tag.put(KEY,faces);
        if (!controls.isEmpty()) tag.put("upgrade_controls",controls);
        if (!clock.isEmpty()) tag.put("rack_clock",clock);
        if (!pointers.isEmpty()) tag.put("dials",pointers);
        if (!revisions.isEmpty()) tag.put("mount_serial",revisions);
        if (!settings.isEmpty()) tag.put("hatch_settings",settings);
        if (!programs.isEmpty()) tag.put("signal_programs",programs);
        if (!usage.isEmpty()) tag.put("face_usage",usage);
    }

    static FaceRack read(FormedPartBlockEntity part,CompoundTag tag,HolderLookup.Provider registries) {
        var state=part.getBlockState();
        if (!tag.contains(KEY) && !state.hasProperty(FrameSocket.ROLE)) return null;
        var rack=new FaceRack(part);
        if (!tag.contains(KEY)) {
            // Interpret one existing detent once. An explicitly empty rack must never respawn a stripped part.
            var role=state.getValue(FrameSocket.ROLE);
            if (role!=Role.FRAME && part.original().getBlock() instanceof MachineFrame frame) {
                int grade=frame.grade;
                var side=state.getValue(BlockStateProperties.HORIZONTAL_FACING);
                rack.mounts.computeIfAbsent(side,rack::newMount).stack=FacadeItem.stack(role,PanelGrade.legacy(role,grade));
            }
        } else {
            var faces=tag.getCompound(KEY);
            var usage=tag.getCompound("face_usage");
            for (var side:Direction.Plane.HORIZONTAL) {
                if (usage.contains(side.getName()))
                    rack.mounts.computeIfAbsent(side,rack::newMount).rates.restore(usage.getCompound(side.getName()));
                if (!faces.contains(side.getName())) continue;
                var stack=ItemStack.parseOptional(registries,faces.getCompound(side.getName()));
                if (stack.getItem() instanceof FacadeItem)
                    rack.mounts.computeIfAbsent(side,rack::newMount).stack=stack.copyWithCount(1);
            }
        }
        rack.annex=tag.getBoolean("upgrade_rack");
        if (!rack.annex && state.getBlock() instanceof FrameSocket && !MachineFrame.staged(state)
                && part.nativeDesign().isEmpty()) {
            int carried=tag.contains("original_paid_faces")?tag.getInt("original_paid_faces"):-1;
            for (var e:rack.mounts.entrySet()) {
                var mount=e.getValue();
                mount.carried=!mount.stack.isEmpty() && (carried & (1 << e.getKey().get3DDataValue()))!=0;
            }
        }
        if (rack.annex && tag.contains("rack_owner")) rack.bound=BlockPos.of(tag.getLong("rack_owner"));
        if (rack.annex && tag.hasUUID("rack_builder")) rack.builder=tag.getUUID("rack_builder");
        var controls=tag.getCompound("upgrade_controls");
        var revisions=tag.getCompound("mount_serial");
        for (var side:rack.faces()) {
            var mount=rack.mounts.get(side);
            mount.revision=revisions.getLong(side.getName());
            if (tag.hasUUID("cell_owner_"+side.getName()) && tag.contains("cell_peer_"+side.getName()))
                mount.pair=new AssemblerCells.Consent(tag.getUUID("cell_owner_"+side.getName()),
                        BlockPos.of(tag.getLong("cell_peer_"+side.getName())));
            mount.guarded=tag.getBoolean("service_guard_"+side.getName());
            if (rack.role(side)==Role.UPGRADE && controls.contains(side.getName())) {
                int flags=controls.getByte(side.getName());
                mount.enabled=(flags&4)!=0;
                mount.priority=flags&3;
                mount.channel=Math.clamp((flags>>>3)-1,-1,7);
                var clock=tag.getCompound("rack_clock");
                mount.ready=clock.getLong(side.getName());
                mount.worked=Math.max(0,clock.getLong("n_"+side.getName()));
            }
        }
        // The display copy carries only the needle, never a stored filter or a trusted command.
        if (part.getLevel()!=null && part.getLevel().isClientSide) {
            var pointers=tag.getCompound("dials");
            for (var side:rack.faces()) if (pointers.contains(side.getName()))
                rack.mounts.get(side).dial=Math.clamp(pointers.getByte(side.getName()),-1,15);
            return rack;
        }
        var settings=tag.getCompound("hatch_settings");
        for (var side:rack.faces()) if (rack.role(side).rated() && settings.contains(side.getName())) {
            var saved=settings.getCompound(side.getName());
            var policy=HatchPolicy.restore(rack.role(side),rack.module(side).grade(),saved);
            var rates=rack.rates(side);
            if (policy.usesSample() && !rates.sample(ItemStack.parseOptional(registries,saved.getCompound("sample"))))
                policy=HatchPolicy.CLOSED;
            rates.policy(policy);
        }
        var programs=tag.getCompound("signal_programs");
        for (var side:rack.faces()) if (rack.role(side)==Role.SIGNAL) {
            var device=SignalPlate.restore(programs.getCompound(side.getName()));
            if (ServicePosts.is(part) && !StationSignal.supported(device.program))
                device=SignalPlate.restore(new CompoundTag());
            rack.mounts.get(side).signal=device;
        }
        return rack;
    }
    private Mount newMount(Direction face) { return new Mount(face); }
}
