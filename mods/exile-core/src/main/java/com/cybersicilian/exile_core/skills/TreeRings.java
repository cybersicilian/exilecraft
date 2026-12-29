package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.calendar.WorldCalendar;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.registries.*;

/** Calendar provenance travels with the chunk. Track planted trees, not every leaf or log in a forest. */
final class TreeRings {
    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "exile_core");
    private static final Supplier<AttachmentType<CompoundTag>> HISTORY = TYPES.register(
            "tree_rings", () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC).build());
    private TreeRings() {}
    static void init(IEventBus bus) {
        TYPES.register(bus);
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (!(e.getLevel() instanceof ServerLevel l) || !(e.getChunk() instanceof LevelChunk chunk))
                return;
            if (!e.isNewChunk() || chunk.hasData(HISTORY))
                return;
            chunk.getData(HISTORY).putLong("born", WorldCalendar.today(l.getServer()));
            chunk.setUnsaved(true);
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.EntityPlaceEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l))
                return;
            if (e.getPlacedBlock().is(BlockTags.LOGS))
                record
            (l, e.getPos(), Long.MIN_VALUE);
            if (e.getPlacedBlock().is(BlockTags.SAPLINGS))
                record
            (l, e.getPos(), WorldCalendar.today(l.getServer()));
        });
        NeoForge.EVENT_BUS.addListener((BlockGrowFeatureEvent e) -> {
            if (e.getLevel() instanceof ServerLevel l && l.getBlockState(e.getPos()).is(BlockTags.SAPLINGS)) {
                var tag = l.getChunkAt(e.getPos()).getData(HISTORY);
                if (!tag.contains(key(e.getPos())))
                    record
                (l, e.getPos(), WorldCalendar.today(l.getServer()));
            }
        });
        NeoForge.EVENT_BUS.addListener((BlockEvent.BreakEvent e) -> {
            if (!(e.getLevel() instanceof ServerLevel l)
                    || !(e.getState().is(BlockTags.LOGS) || e.getState().is(BlockTags.SAPLINGS)))
                return;
            LevelChunk chunk = l.getChunkAt(e.getPos());
            if (chunk.hasData(HISTORY)) {
                chunk.getData(HISTORY).remove(key(e.getPos()));
                chunk.setUnsaved(true);
            }
        });
    }
    private static String key(BlockPos b) {
        return Long.toString(b.asLong());
    }
    private static void record(ServerLevel l, BlockPos pos, long day) {
        var chunk = l.getChunkAt(pos);
        chunk.getData(HISTORY).putLong(key(pos), day);
        chunk.setUnsaved(true);
    }
    static boolean read(PerkAction c) {
        BlockPos base = c.b;
        while (base.getY() > c.l.getMinBuildHeight() && c.l.getBlockState(base.below()).is(c.s.getBlock()))
            base = base.below();
        var history = c.l.getChunkAt(base).getData(HISTORY);
        String id = key(base);
        if (!history.contains(id) && !history.contains("born"))
            return c.say("No growth record for this stump");
        long born = history.getLong(history.contains(id) ? id : "born");
        if (born == Long.MIN_VALUE)
            return c.say("Cut timber");
        long days = Math.max(0, WorldCalendar.today(c.p.server) - born);
        int year = WorldCalendar.reckoning().yearDays();
        return c.say(days / year + " annual rings · " + days + " days");
    }
}
