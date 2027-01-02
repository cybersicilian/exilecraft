package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile.rules.multiblock.form.FormLayout;
import com.cybersicilian.exile.rules.multiblock.form.InterfacePlan;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import javax.annotation.Nullable;
import com.cybersicilian.exile_core.multiblock.LivePorts;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.IItemHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * A kept cell is still the one real inventory or tank. A modular pattern delegates
 * its outside automation to fitted faces. Remember the owner across chunk unloads
 * including when only the store is loaded. No item, rate or BE is copied here.
 */
public final class KeptStores extends SavedData {
    private static final Factory<KeptStores> FACTORY=new Factory<>(KeptStores::new,KeptStores::read);
    private final Long2LongOpenHashMap owner=new Long2LongOpenHashMap();
    private final Long2ObjectOpenHashMap<LongOpenHashSet> claims=new Long2ObjectOpenHashMap<>();

    private static KeptStores of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY,"exile_kept_stores");
    }

    static boolean available(ServerLevel level,BlockPos at,FormLayout layout,@Nullable InterfacePlan plan) {
        if (layout.kept().isEmpty()) return true;
        var index=of(level);
        for (var cell:layout.kept()) {
            var pos=at.offset(cell.dx(),cell.dy(),cell.dz());
            if (index.owner.containsKey(pos.asLong())) return false;
            if (plan!=null && plan.ports().containsValue(cell.part()) && !independent(level,pos)) return false;
        }
        return true;
    }

    // A double chest or joined tank could offer the same goods through an unrelated neighbor.
    private static boolean independent(ServerLevel level,BlockPos at) {
        if (!level.isLoaded(at)) return false;
        var state=level.getBlockState(at);
        if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE)!=ChestType.SINGLE) return false;
        var be=level.getBlockEntity(at);
        return be!=null && !be.isRemoved() &&
                (!(be instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank)
                || tank.isController() && tank.getWidth()==1 && tank.getHeight()==1);
    }

    static void reconcile(FormedMasterBlockEntity master) {
        if (!(master.level() instanceof ServerLevel server) || master.frameOffsets().isEmpty()) return;
        long controller=master.controllerPos().asLong();
        var index=of(server);
        var was=index.claims.get(controller);
        var next=new LongOpenHashSet();
        var plan=master.unforming() || !master.sealedStores()?null:FramePlans.get(master.definition(),master.spec());
        if (plan!=null) for (var cell:master.layout().kept())
            if (plan.ports().containsValue(cell.part())) next.add(master.worldPos(cell).asLong());
        if (plan!=null) HusbandryStations.claims(master,server,next);
        if (was==null && next.isEmpty() || next.equals(was)) return;
        var changed=new LongOpenHashSet();
        if (was!=null) for (long p:was) {
            if (!next.contains(p) && index.owner.remove(p,controller)) changed.add(p);
        }
        next.removeIf((long p)->index.owner.containsKey(p) && index.owner.get(p)!=controller);
        for (long p:next) if (!index.owner.containsKey(p)) {
            index.owner.put(p,controller);
            changed.add(p);
        }
        if (next.isEmpty()) index.claims.remove(controller);
        else index.claims.put(controller,next);
        index.setDirty();
        if (!master.unforming() && was!=null && !changed.isEmpty()) master.invalidateFaces();
        for (long p:changed) {
            var pos=BlockPos.of(p);
            if (server.isLoaded(pos)) server.invalidateCapabilities(pos);
        }
    }

    // A provider may query adjacent machines. Permit one specific lookup only,
    // and close it before returning the actual handler to its caller.
    private record Query(ServerLevel level,long address,BlockCapability<?,?> type) {}
    private static final ThreadLocal<Query> REQUEST=new ThreadLocal<>();

    public static boolean blocked(ServerLevel level,BlockPos pos,BlockCapability<?,?> kind) {
        if (kind!=Capabilities.ItemHandler.BLOCK && kind!=Capabilities.FluidHandler.BLOCK) return false;
        if (!of(level).owner.containsKey(pos.asLong())) return false;
        var permit=REQUEST.get();
        if (permit==null || permit.level()!=level || permit.address()!=pos.asLong() || permit.type()!=kind) return true;
        REQUEST.remove(); // Consume before any provider can make a re-entrant request.
        return false;
    }

    /** Also retire a previously returned plain heat handler on assembly.
     * Modded containers use the standard NeoForge invalidation contract. */
    public static IItemHandler exposed(BlockEntity be,IItemHandler handler) {
        if (!(be.getLevel() instanceof ServerLevel level)) return handler;
        var pos=be.getBlockPos();
        // The capability gate already rejected external calls on claimed cells.
        if (of(level).owner.containsKey(pos.asLong())) return handler;
        return new LivePorts.Items(new LivePorts.Bound<>(handler,
                ()->!be.isRemoved() && level.isLoaded(pos) && level.getBlockEntity(pos)==be
                        && !of(level).owner.containsKey(pos.asLong())));
    }

    @Nullable
    public static <T> T access(FormedMachine machine,BlockCapability<T,Direction> kind,BlockPos pos) {
        var level=machine.level();
        if (!(level instanceof ServerLevel server) || !server.isLoaded(pos)) return null;
        var index=of(server);
        long p=pos.asLong();
        boolean modular=machine instanceof FormedMasterBlockEntity master && master.sealedStores();
        if (!index.owner.containsKey(p)) {
            if (modular) return null;
            if (kind==Capabilities.ItemHandler.BLOCK &&
                    server.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.work.WorkCrateBlockEntity crate)
                return workingCrate(machine,pos,kind,crate);
            return server.getCapability(kind,pos,null);
        }
        if (!modular || !(machine instanceof FormedMasterBlockEntity host) || host.isRemoved() || host.unforming()
                || host.controllerPos().asLong()!=index.owner.get(p) || !server.isLoaded(host.controllerPos())
                || server.getBlockEntity(host.controllerPos())!=host || !independent(server,pos)) return null;
        if (kind==Capabilities.ItemHandler.BLOCK &&
                server.getBlockEntity(pos) instanceof com.cybersicilian.exile_core.work.WorkCrateBlockEntity crate)
            return workingCrate(machine,pos,kind,crate);
        var previous=REQUEST.get();
        REQUEST.set(new Query(server,p,kind));
        try {
            return server.getCapability(kind,pos,null);
        } finally {
            if (previous==null) REQUEST.remove(); else REQUEST.set(previous);
        }
    }

    private static <T> T workingCrate(FormedMachine m,BlockPos pos,BlockCapability<T,Direction> kind,
                                      com.cybersicilian.exile_core.work.WorkCrateBlockEntity crate) {
        if (!(m instanceof FormedMasterBlockEntity host) || host.isRemoved() || host.unforming()
                || !host.level().isLoaded(host.controllerPos()) || host.level().getBlockEntity(host.controllerPos())!=host)
            return null;
        for (var cell:host.layout().kept()) if (host.worldPos(cell).equals(pos)) return kind.typeClass().cast(crate.worker());
        return null;
    }

    public static boolean claimed(ServerLevel level,BlockPos pos) {
        return of(level).owner.containsKey(pos.asLong());
    }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider registry) {
        var pairs=new long[2*owner.size()];
        int cursor=0;
        for (var entry:owner.long2LongEntrySet()) {
            pairs[cursor++]=entry.getLongKey();
            pairs[cursor++]=entry.getLongValue();
        }
        tag.putLongArray("cells",pairs);
        return tag;
    }

    static KeptStores read(CompoundTag tag,HolderLookup.Provider registry) {
        var index=new KeptStores();
        var pairs=tag.getLongArray("cells");
        for (int i=0;i+1<pairs.length;i+=2) {
            if (index.owner.containsKey(pairs[i])) continue;
            index.owner.put(pairs[i],pairs[i+1]);
            index.claims.computeIfAbsent(pairs[i+1],k->new LongOpenHashSet()).add(pairs[i]);
        }
        return index;
    }
}
