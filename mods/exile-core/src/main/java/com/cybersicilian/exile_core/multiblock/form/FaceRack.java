package com.cybersicilian.exile_core.multiblock.form;

import java.util.EnumMap;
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
    // Opaque records never participate in fitting, drops or machine effects.
    private CompoundTag unknownFaces=new CompoundTag();
    private CompoundTag legacyRack=new CompoundTag();

    private final class Mount {
        ItemStack stack=ItemStack.EMPTY;
        final FrameRates rates;
        long revision;
        long motion=Long.MIN_VALUE;
        boolean demand;
        int dial=-1, previous=-1;
        long adjusted=Long.MIN_VALUE;
        SignalPlate signal;
        Mount(Direction face) { rates=new FrameRates(part,face); }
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
        if (previous==null || !(part.getLevel() instanceof ServerLevel)) return false;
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

    void replace(Direction face, ItemStack stack) {
        var mount=mounts.computeIfAbsent(face,Mount::new);
        mount.stack=stack.copyWithCount(1);
        mount.rates.policy(HatchPolicy.OPEN);
        mount.signal=role(face)==Role.SIGNAL?new SignalPlate(com.cybersicilian.exile.rules.wiring.SignalProgram.DEFAULT):null;
        mount.revision++;
        mount.motion=Long.MIN_VALUE;
        mount.dial=mount.previous=-1;
        mount.adjusted=Long.MIN_VALUE;
        demand(face,false);
        part.refitted();
        FrameSignals.changed(part);
        FrameDrives.changed(part);
        NativeWork.changed(part);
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
        FrameDrives.forget(part);
        for (var mount:mounts.values()) {
            var item=FacadeItem.recovered(mount.stack);
            mount.stack=ItemStack.EMPTY;
            mount.signal=null;
            mount.revision++;
            if (!item.isEmpty()) Block.popResource(level,part.getBlockPos(),item);
        }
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
        var faces=client?new CompoundTag():unknownFaces.copy();
        var displaced=new CompoundTag();
        var usage=new CompoundTag();
        var programs=new CompoundTag();
        var settings=new CompoundTag();
        var pointers=new CompoundTag();
        var revisions=new CompoundTag();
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
            if (client && e.getValue().revision!=0) revisions.putLong(e.getKey().getName(),e.getValue().revision);
            var item=e.getValue().stack;
            if (!item.isEmpty()) {
                String name=e.getKey().getName();
                if (faces.contains(name)) displaced.put(name,faces.get(name).copy());
                faces.put(name,(client?new ItemStack(item.getItem()):item).save(registries));
            }
        }
        tag.put(KEY,faces);
        if (!client) {
            if (!displaced.isEmpty()) tag.put("unknown_facades",displaced);
            for (String key:legacyRack.getAllKeys()) tag.put(key,legacyRack.get(key).copy());
        }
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
        for (String key:new String[]{"upgrade_controls","rack_clock","upgrade_rack","rack_owner",
                "rack_builder","original_paid_faces"})
            if (tag.contains(key)) rack.legacyRack.put(key,tag.get(key).copy());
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
            rack.unknownFaces=faces.copy();
            var displaced=tag.getCompound("unknown_facades");
            for (String key:displaced.getAllKeys()) rack.unknownFaces.put(key,displaced.get(key).copy());
            var usage=tag.getCompound("face_usage");
            for (var side:Direction.Plane.HORIZONTAL) {
                if (usage.contains(side.getName()))
                    rack.mounts.computeIfAbsent(side,rack::newMount).rates.restore(usage.getCompound(side.getName()));
                if (!faces.contains(side.getName())) continue;
                var stack=ItemStack.parseOptional(registries,faces.getCompound(side.getName()));
                if (stack.getItem() instanceof FacadeItem) {
                    rack.mounts.computeIfAbsent(side,rack::newMount).stack=stack.copyWithCount(1);
                    if (!displaced.contains(side.getName())) rack.unknownFaces.remove(side.getName());
                }
            }
        }
        // The display copy carries only the needle, never a stored filter or a trusted command.
        if (part.getLevel()!=null && part.getLevel().isClientSide) {
            var pointers=tag.getCompound("dials");
            var revisions=tag.getCompound("mount_serial");
            for (var side:rack.faces()) rack.mounts.get(side).revision=revisions.getLong(side.getName());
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
        for (var side:rack.faces()) if (rack.role(side)==Role.SIGNAL)
            rack.mounts.get(side).signal=SignalPlate.restore(programs.getCompound(side.getName()));
        return rack;
    }
    private Mount newMount(Direction face) { return new Mount(face); }
}
