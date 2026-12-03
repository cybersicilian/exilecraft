package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Charting (#130): a landmark's book, or a survey post's note, names other places its keeper knew of. Reading it (in
 * the hand or on its lectern) writes the nearest landmarks the player has not yet found into their record as
 * charted: kind and spot, no name, flagged {@code charted}. The map, the compass bar and the Ledger then show them
 * ahead of the player; walking in replaces the entry with the found one ({@link LandmarkDiscovery}). Each book
 * charts once per player, so rereading it gives nothing more.
 */
public final class Charting {
    /** In the book's custom data: {charts: how many places it names, from: its landmark's origin}. */
    static final String TAG = "exile_wilderness:charts";
    /** On the player: the books already read, by origin. */
    static final String READ = "exile_wilderness:charts_read";
    /** A charted entry's key in the record, by the landmark's start chunk, so discovery can replace it. */
    static final String PREFIX = "charted@";
    /** A place already in the record within this many blocks of a landmark's start is that landmark. */
    private static final int SAME = 64;

    private Charting() {
    }

    /** Marks a landmark's book as naming count other places. */
    static ItemStack mark(ItemStack book, LandmarkPiece from, int count) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("charts", count);
        tag.putLong("from", from.origin().asLong());
        CustomData.update(DataComponents.CUSTOM_DATA, book, data -> data.put(TAG, tag));
        return book;
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            read(player, event.getItemStack());
            if (ForeignBook.open(player, event.getItemStack())) {
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player
                && player.level().getBlockEntity(event.getPos()) instanceof LecternBlockEntity lectern && lectern.hasBook()) {
            read(player, lectern.getBook());
            if (ForeignBook.open(player, lectern.getBook())) {
                event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    /** Charts what the book names, the first time this player reads it; returns how many places were added. */
    static int read(ServerPlayer player, ItemStack book) {
        CustomData custom = book.get(DataComponents.CUSTOM_DATA);
        if (custom == null || player.level().dimension() != Level.OVERWORLD) {
            return 0;
        }
        CompoundTag tag = custom.copyTag().getCompound(TAG);
        int count = tag.getInt("charts");
        CompoundTag read = player.getPersistentData().getCompound(READ);
        String from = Long.toString(tag.getLong("from"));
        if (count <= 0 || read.contains(from)) {
            return 0;
        }
        read.putBoolean(from, true);
        player.getPersistentData().put(READ, read);
        return chart(player, BlockPos.of(tag.getLong("from")), count);
    }

    /** Writes the count landmarks nearest at that the player has not recorded yet, as charted. */
    static int chart(ServerPlayer player, BlockPos at, int count) {
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        List<Spot> spots = new ArrayList<>();
        for (Spot s : spots(player.serverLevel())) {
            if (!known(all, s) && Math.hypot(s.chunk.getMiddleBlockX() - at.getX(), s.chunk.getMiddleBlockZ() - at.getZ()) > SAME) {
                spots.add(s);
            }
        }
        spots.sort(Comparator.comparingDouble(s -> Math.hypot(s.chunk.getMiddleBlockX() - at.getX(), s.chunk.getMiddleBlockZ() - at.getZ())));
        int n = Math.min(count, spots.size());
        for (Spot s : spots.subList(0, n)) {
            BlockPos pos = new BlockPos(s.chunk.getMiddleBlockX(), player.level().getSeaLevel(), s.chunk.getMiddleBlockZ());
            LandmarkDiscovery.record(player, all, PREFIX + s.chunk.toLong(), label(s.kind), s.kind.id(), pos);
            all.getCompound(PREFIX + s.chunk.toLong()).putBoolean("charted", true);
        }
        return n;
    }

    /** Drops the charted entry for a landmark that has now been found. */
    static void found(CompoundTag all, ChunkPos start) {
        all.remove(PREFIX + start.toLong());
    }

    /** A charted place's label: its kind, with no name yet ("Failed Gate"). */
    static String label(LandmarkKind kind) {
        StringBuilder sb = new StringBuilder();
        for (String word : kind.id().split("_")) {
            sb.append(sb.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        }
        return sb.toString();
    }

    private static boolean known(CompoundTag all, Spot s) {
        if (all.contains(PREFIX + s.chunk.toLong())) {
            return true;
        }
        for (String key : all.getAllKeys()) {
            CompoundTag e = all.getCompound(key);
            if (Math.abs(e.getInt("x") - s.chunk.getMiddleBlockX()) <= SAME && Math.abs(e.getInt("z") - s.chunk.getMiddleBlockZ()) <= SAME) {
                return true;
            }
        }
        return false;
    }

    record Spot(LandmarkKind kind, ChunkPos chunk) {
    }

    /** Every announced landmark's start inside the world border, from the ring placement (a pure function of the seed). */
    private static List<Spot> spots(ServerLevel level) {
        List<Spot> out = new ArrayList<>();
        for (Holder.Reference<StructureSet> set : level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).holders().toList()) {
            if (!(set.value().placement() instanceof LandmarkPlacement p) || set.value().structures().isEmpty()) {
                continue;
            }
            Structure structure = set.value().structures().get(0).structure().value();
            LandmarkKind kind = structure instanceof LandmarkStructure ls ? LandmarkKind.byId(ls.kind) : null;
            if (kind == null || !kind.announce) {
                continue;
            }
            int radius = (int) Math.min(level.getWorldBorder().getSize() / 2, 10_000);
            for (ChunkPos c : p.positionsWithin(level.getChunkSource().getGeneratorState(), radius)) {
                out.add(new Spot(kind, c));
            }
        }
        return out;
    }
}
