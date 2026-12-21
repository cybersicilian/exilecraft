package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Halls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The puzzle gate before a delve's hoard in play (Ian, 2026-12-11: "Yes, a puzzle gate", #3158;
 * docs/emergent-dungeons.md § Skyrim-style halls). {@link Halls.Gate} says where the bars, the dials and the answer
 * are, and {@link DelveHalls} builds them. Here:
 *
 * <ul>
 *   <li><b>The dials.</b> Each is an arrow in a frame, turned in the hand like any framed thing, through eight
 *       bearings. While anyone is in the delve the gate looks at its dials; when they show the bearings carved at the
 *       threshold the bars fall away, for good. A wrong setting does nothing: no sound, no word.</li>
 *   <li><b>Many roads</b> (README rule 13). The bars can be broken and the wall dug round, but the din carries: the
 *       first block broken at a shut gate wakes every restless room of the delve nobody has yet woken
 *       ({@link DelveRising#rouse}), all at once instead of a room at a time. A delve whose dead lie still pays only
 *       the time iron takes.</li>
 * </ul>
 *
 * Nothing is kept for an open gate: it is open when its bars are gone. A plot built before the gate existed has no
 * bars and is left as it is.
 */
final class DelveGate {
    private static final int EVERY = 10;

    private DelveGate() {
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level && DelvePlots.inside(level)
                    && level.getGameTime() % EVERY == EVERY / 2) {
                look(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(DelveGate::broke);
        NeoForge.EVENT_BUS.addListener(DelveGate::loaded);
    }

    /** Older plots lost their vanilla arrows on join. Only recover existing frames in a current, built layout. */
    private static void loaded(EntityJoinLevelEvent e) {
        if (!(e.getEntity() instanceof ItemFrame frame) || !e.loadedFromDisk() || !frame.getItem().isEmpty()
                || !(e.getLevel() instanceof ServerLevel level) || !DelvePlots.inside(level)) return;
        OptionalInt at = DelvePlots.siteAt(level, frame.getPos());
        if (at.isEmpty()) return;
        int site = at.getAsInt();
        MinecraftServer server = level.getServer();
        DelveData data = DelveData.get(server);
        if (!data.built(site) || data.behind(site).isPresent()) return;
        DelvePlots.layout(server, site).flatMap(l -> l.halls().gate()).ifPresent(gate ->
                DelvePlots.origin(server, site).ifPresent(origin -> repair(frame, origin, gate)));
    }

    static boolean repair(ItemFrame frame, BlockPos origin, Halls.Gate gate) {
        if (frame.getType() != net.minecraft.world.entity.EntityType.ITEM_FRAME
                || !frame.isInvulnerable() || !frame.getItem().isEmpty()) return false;
        CompoundTag tag = new CompoundTag();
        frame.addAdditionalSaveData(tag);
        boolean fixed = tag.getBoolean("Fixed");
        List<Halls.Dial> positions = fixed ? gate.clue() : gate.dials();
        for (int i = 0; i < positions.size(); i++) {
            Halls.Dial dial = positions.get(i);
            if (frame.getPos().equals(at(origin, dial.at())) && frame.getDirection() == DelveHalls.dir(dial.dx(), dial.dz())) {
                DelveHalls.pointer(frame, fixed ? gate.answer().get(i) : frame.getRotation(), fixed);
                return true;
            }
        }
        return false;
    }

    /** Looks at the gate of every delve someone stands in. */
    private static void look(ServerLevel level) {
        Set<Integer> sites = new HashSet<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            DelvePlots.siteAt(level, p.blockPosition()).ifPresent(sites::add);
        }
        MinecraftServer server = level.getServer();
        for (int site : sites) {
            Optional<Halls.Gate> gate = DelvePlots.layout(server, site).flatMap(l -> l.halls().gate());
            Optional<BlockPos> origin = DelvePlots.origin(server, site);
            if (gate.isPresent() && origin.isPresent()) check(level, origin.get(), gate.get());
        }
    }

    /**
     * Opens the gate of the plot at {@code origin} if it is shut and its dials show the answer; true when it opened
     * now. A gate with a dial gone stays shut: the bars are then the only way.
     */
    static boolean check(ServerLevel level, BlockPos origin, Halls.Gate gate) {
        if (!shut(level, origin, gate)) return false;
        List<Integer> shown = new ArrayList<>();
        for (Halls.Dial dial : gate.dials()) {
            Optional<ItemFrame> frame = frame(level, origin, dial);
            if (frame.isEmpty()) return false;
            shown.add(frame.get().getRotation());
        }
        if (!gate.opens(shown)) return false;
        open(level, origin, gate);
        return true;
    }

    /** True while any bar still stands in the gate's doorway. */
    static boolean shut(ServerLevel level, BlockPos origin, Halls.Gate gate) {
        for (BlockPos p : bars(origin, gate)) {
            if (level.getBlockState(p).is(Blocks.IRON_BARS)) return true;
        }
        return false;
    }

    /** The frame of a dial or a carved sign, if it still hangs. */
    static Optional<ItemFrame> frame(ServerLevel level, BlockPos origin, Halls.Dial dial) {
        BlockPos at = at(origin, dial.at());
        Direction face = DelveHalls.dir(dial.dx(), dial.dz());
        return level.getEntitiesOfClass(ItemFrame.class, new AABB(at),
                f -> f.getPos().equals(at) && f.getDirection() == face).stream().findFirst();
    }

    /** The bars fall away: iron breaking, then the scrape of a heavy door, for everyone near. */
    private static void open(ServerLevel level, BlockPos origin, Halls.Gate gate) {
        for (BlockPos p : bars(origin, gate)) {
            if (level.getBlockState(p).is(Blocks.IRON_BARS)) level.destroyBlock(p, false);
        }
        level.playSound(null, at(origin, gate.at()), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5F, 0.6F);
    }

    /**
     * A block broken at a shut gate, its bars or the masonry round them: the din wakes the delve, once. The block
     * breaks all the same.
     */
    private static void broke(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !DelvePlots.inside(level)) return;
        BlockPos pos = e.getPos();
        OptionalInt site = DelvePlots.siteAt(level, pos);
        if (site.isEmpty()) return;
        MinecraftServer server = level.getServer();
        Optional<Halls.Gate> gate = DelvePlots.layout(server, site.getAsInt()).flatMap(l -> l.halls().gate());
        Optional<BlockPos> origin = DelvePlots.origin(server, site.getAsInt());
        if (gate.isEmpty() || origin.isEmpty() || !shut(level, origin.get(), gate.get())) return;
        BlockPos foot = at(origin.get(), gate.get().at());
        int dy = pos.getY() - foot.getY();
        if (Math.abs(pos.getX() - foot.getX()) > 1 || Math.abs(pos.getZ() - foot.getZ()) > 1 || dy < -1 || dy > 3) return;
        if (!DelveRisings.get(server).force(site.getAsInt())) return;
        level.playSound(null, foot, SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 2.0F, 0.5F);
        DelveRising.rouse(level, site.getAsInt());
    }

    /** The doorway's cells, floor to lintel. */
    private static List<BlockPos> bars(BlockPos origin, Halls.Gate gate) {
        BlockPos foot = at(origin, gate.at());
        return List.of(foot, foot.above(), foot.above(2));
    }

    private static BlockPos at(BlockPos origin, DelveLayout.Cell c) {
        return origin.offset(c.x(), c.y(), c.z());
    }
}
