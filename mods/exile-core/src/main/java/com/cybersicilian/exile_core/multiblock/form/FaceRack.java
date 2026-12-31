package com.cybersicilian.exile_core.multiblock.form;

import java.util.EnumMap;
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
    static final int MOVE=61;
    private final FormedPartBlockEntity part;
    private final Map<Direction,Mount> mounts=new EnumMap<>(Direction.class);

    private final class Mount {
        ItemStack stack=ItemStack.EMPTY;
        final FrameRates rates;
        long revision;
        long motion=Long.MIN_VALUE;
        boolean demand;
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
        return mount!=null && mount.stack.getItem() instanceof FacadeItem item ? item.role : Role.FRAME;
    }
    public int units(Direction face) {
        var mount=mounts.get(face);
        return mount!=null && mount.stack.getItem() instanceof FacadeItem item ? item.units : 0;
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

    void replace(Direction face, ItemStack stack) {
        var mount=mounts.computeIfAbsent(face,Mount::new);
        mount.stack=stack.copyWithCount(1);
        mount.revision++;
        mount.motion=Long.MIN_VALUE;
        demand(face,false);
        part.refitted();
        part.setChanged();
        var level=part.getLevel();
        var pos=part.getBlockPos();
        var state=part.getBlockState();
        level.invalidateCapabilities(pos);
        level.sendBlockUpdated(pos,state,state,Block.UPDATE_CLIENTS);
        if (role(face)==Role.RELAY) level.scheduleTick(pos,state.getBlock(),1);
    }

    void drop(ServerLevel level) {
        for (var mount:mounts.values()) {
            var item=mount.stack;
            mount.stack=ItemStack.EMPTY;
            mount.revision++;
            if (!item.isEmpty()) Block.popResource(level,part.getBlockPos(),item);
        }
    }

    void move(Direction face) {
        var mount=mounts.get(face);
        if (mount!=null && part.getLevel()!=null) mount.motion=part.getLevel().getGameTime();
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
        for (var e:mounts.entrySet()) {
            if (!client) {
                var spent=new CompoundTag();
                e.getValue().rates.save(spent);
                if (!spent.isEmpty()) usage.put(e.getKey().getName(),spent);
            }
            var item=e.getValue().stack;
            if (!item.isEmpty()) faces.put(e.getKey().getName(),(client?new ItemStack(item.getItem()):item).save(registries));
        }
        tag.put(KEY,faces);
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
                rack.mounts.computeIfAbsent(side,rack::newMount).stack=FacadeItem.stack(role,role.rated()?Math.clamp(grade,1,3):1);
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
        return rack;
    }
    private Mount newMount(Direction face) { return new Mount(face); }
}
