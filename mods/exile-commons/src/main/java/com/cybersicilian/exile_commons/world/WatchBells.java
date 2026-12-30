package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.OddJobsWaveTenPerks;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A working tripwire hook at the perimeter can signal one actual bell in the same settlement. */
final class WatchBells extends SavedData {
    private static final String LINK="exile_watch_bell";
    private final Map<Long,Long> bells=new HashMap<>();

    private static WatchBells get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(WatchBells::new,WatchBells::load,null),"exile_watch_bells");
    }

    private static WatchBells load(CompoundTag data,HolderLookup.Provider lookup) {
        var lines=new WatchBells();
        long[] pairs=data.getLongArray("links");
        for (int i=0;i+1<pairs.length;i+=2) lines.bells.put(pairs[i],pairs[i+1]);
        return lines;
    }

    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
        long[] pairs=new long[2*bells.size()];
        int i=0;
        for (var entry:bells.entrySet()) {
            pairs[i++]=entry.getKey();
            pairs[i++]=entry.getValue();
        }
        tag.putLongArray("links",pairs);
        return tag;
    }

    static void bind(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getHand()!=InteractionHand.MAIN_HAND || !event.getItemStack().is(Items.STRING)
                || !(event.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || !p.mayBuild()
                || !ExileSkills.has(p,OddJobsWaveTenPerks.ALARM_LINE)) return;
        var l=p.serverLevel();
        var at=event.getPos();
        var state=l.getBlockState(at);
        if (!(state.getBlock() instanceof BellBlock) && !state.is(Blocks.TRIPWIRE_HOOK)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        var towns=SettlementData.get(p.server);
        var town=towns.townAt(l,at).orElse(null);
        if (town==null || !l.mayInteract(p,at) || Locks.keepsOut(l,at,p)) { Cue.no(p); return; }
        var data=p.getPersistentData();
        String key=LINK+com.cybersicilian.exile_core.character.Characters.id(p);
        if (state.getBlock() instanceof BellBlock) {
            data.putLong(key,at.asLong());
            data.putUUID(key+"_town",town.settlement.id);
            Cue.mark(p,at);
            return;
        }
        if (!data.hasUUID(key+"_town") || !data.getUUID(key+"_town").equals(town.settlement.id)
                || !state.getValue(TripWireHookBlock.ATTACHED) || Math.hypot(at.getX()-town.center.getX(),
                at.getZ()-town.center.getZ())<town.radius()-12) { Cue.no(p); return; }
        BlockPos bell=BlockPos.of(data.getLong(key));
        if (!l.hasChunkAt(bell) || !(l.getBlockState(bell).getBlock() instanceof BellBlock)
                || !l.mayInteract(p,bell) || Locks.keepsOut(l,bell,p)) { Cue.no(p); return; }
        var links=get(l);
        var old=links.bells.putIfAbsent(at.asLong(),bell.asLong());
        if (old!=null) { Cue.no(p); return; }
        links.setDirty();
        if (!p.getAbilities().instabuild) event.getItemStack().shrink(1);
        data.remove(key);
        data.remove(key+"_town");
        Cue.done(l,at);
    }

    static void trigger(BlockEvent.NeighborNotifyEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel l) || !e.getState().is(Blocks.TRIPWIRE_HOOK)
                || !e.getState().getValue(TripWireHookBlock.POWERED)) return;
        Long target=get(l).bells.get(e.getPos().asLong());
        if (target==null) return;
        var at=BlockPos.of(target);
        if (l.hasChunkAt(at) && l.getBlockState(at).getBlock() instanceof BellBlock bell)
            bell.attemptToRing(null,l,at,null);
    }

    static void remove(BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)
                || !(e.getState().is(Blocks.TRIPWIRE_HOOK) || e.getState().getBlock() instanceof BellBlock)) return;
        var links=get(level);
        long q=e.getPos().asLong();
        if (links.bells.entrySet().removeIf(link -> link.getKey()==q || link.getValue()==q)) links.setDirty();
    }
}
