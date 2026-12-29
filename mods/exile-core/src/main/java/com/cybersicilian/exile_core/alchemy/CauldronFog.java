package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile.rules.alchemy.AlchemyFog;
import com.cybersicilian.exile.rules.alchemy.AlchemyMap;
import com.cybersicilian.exile.rules.alchemy.AlchemySkill;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile.rules.alchemy.Vec2;
import com.cybersicilian.exile.rules.alchemy.Vec3;
import com.cybersicilian.exile_core.chemistry.ChemistsChart;
import com.cybersicilian.exile_core.chemistry.ElementChartData;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.level.ChunkWatchEvent;

/**
 * The Alchemist's Cauldron's map as each player sees it (#2931): every player near a shared cauldron gets their own
 * fogged view, cleared by their own Alchemy level, the elements they have used and the patches their chemist's chart
 * clears. The view is never broadcast; it goes player by player when the brew changes and when a player's client
 * receives the cauldron's chunk. A view built with no player (the chunk's first data) is a stranger's: level 1, nothing
 * used, so nothing leaks before the player's own view follows.
 */
final class CauldronFog {
    /** Map units around the marker within which a fogged node shows what it is. */
    private static final double REVEAL_RADIUS = 2.5;
    /** The kind sent for a node still in fog: the scheme draws a blank, unlabelled mark. */
    static final int UNKNOWN_KIND = 3;

    private CauldronFog() {}

    /** What clears one player's fog: their Alchemy level, the elements they have used, their chart's patches. */
    record Viewer(int level, Set<String> elements, List<Vec2> patches) {
        static final Viewer STRANGER = new Viewer(1, Set.of(), List.of());

        static Viewer of(ServerPlayer p) {
            return new Viewer(ExileXp.of(p).level(Skill.ALCHEMY), Set.copyOf(AlchemyEffects.data(p).elements()),
                    ChemistsChart.fogPatches(p));
        }
    }

    /** Sends each player tracking the cauldron's chunk their own view of it. */
    static void sync(AlchemistCauldronBlockEntity be) {
        if (!(be.getLevel() instanceof ServerLevel sl)) return;
        for (ServerPlayer p : sl.getChunkSource().chunkMap.getPlayers(new ChunkPos(be.getBlockPos()), false)) send(be, p);
    }

    /** A chunk reached a player: their own view of every cauldron in it follows the stranger's view the chunk held. */
    static void onChunkSent(ChunkWatchEvent.Sent e) {
        for (BlockEntity be : e.getChunk().getBlockEntities().values()) {
            if (be instanceof AlchemistCauldronBlockEntity c) send(c, e.getPlayer());
        }
    }

    private static void send(AlchemistCauldronBlockEntity be, ServerPlayer p) {
        Viewer viewer = Viewer.of(p);
        p.connection.send(ClientboundBlockEntityDataPacket.create(be, (b, registries) -> wrap(be, viewer)));
    }

    /** The update tag the client reads: the view under {@code "view"}. */
    static CompoundTag wrap(AlchemistCauldronBlockEntity be, Viewer viewer) {
        CompoundTag tag = new CompoundTag();
        tag.put("view", view(be, viewer));
        tag.put("chalk", be.chalk().copy());
        return tag;
    }

    /** The map as {@code viewer} sees it: fogged nodes and patches are left out (read by {@link CauldronView#read}). */
    static CompoundTag view(AlchemistCauldronBlockEntity be, Viewer viewer) {
        CompoundTag v = new CompoundTag();
        if (be.hasLava()) {
            v.putString("base", "lava");
            v.putInt("water", 3);
            return v;
        }
        AlchemyCauldron c = be.cauldron();
        if (c == null) return v;
        AlchemyMap map = c.map();
        double patchRadius = ElementChartData.patchRadius();
        v.putString("base", map.base());
        v.putString("map", map.id());
        v.putBoolean("fresh", c.isEmpty() && !be.bottling());
        v.putFloat("inner", (float) map.innerRadius());
        v.putFloat("outer", (float) map.outerRadius());
        v.putFloat("depth", (float) map.depth());
        v.putFloat("clear", (float) AlchemyFog.clearRadius(map, viewer.level()));
        v.putFloat("mx", (float) c.marker().x());
        v.putFloat("my", (float) c.marker().y());
        v.putFloat("mz", (float) c.marker().z());
        v.putBoolean("sludge", c.isSludge());
        v.putBoolean("bottling", be.bottling());
        BrewKind ready = c.result().map(AlchemyBrew::kind).orElse(null);   // the scheme's strip asks for its vessel
        v.putString("ready", ready == null ? "" : ready.id());
        v.putInt("vials", be.vialsLeft());
        v.putInt("heat", c.heatProgress());
        v.putInt("pumps", AlchemyEffects.CFG.heatPumps());
        boolean preview = AlchemySkill.previewsPath(viewer.level());
        v.putBoolean("preview", preview);
        v.putFloat("stir", (float) c.brewer().stirStep(AlchemyEffects.CFG));
        if (preview) v.put("path", points(c.pendingPath()));
        List<Integer> nodes = new ArrayList<>();
        ListTag nodeIds = new ListTag();
        for (AlchemyMap.Node n : map.nodes()) {
            // Every node of the inner map is on the scheme, as in Potion Craft; fog only hides what it is, until your
            // level clears its ring, the marker comes within reach of it, or it has been brewed here. Far regions
            // stay blank until you've used their reagent.
            boolean brewed = c.brewed(n.id());
            Vec2 plan = n.pos().flat();   // fog clears by plan position; depth shows once the node is known
            boolean known = brewed || AlchemyFog.visible(map, plan, viewer.level(), viewer.elements(), viewer.patches(), patchRadius)
                    || n.pos().distance(c.marker()) <= REVEAL_RADIUS;
            if (!known && AlchemyFog.ringOf(map, plan) == 0) continue;
            nodeIds.add(StringTag.valueOf(known ? n.id() : ""));
            nodes.add(c100(n.pos().x()));
            nodes.add(c100(n.pos().y()));
            nodes.add(known ? c100(n.pos().z()) : 0);
            nodes.add(c100(n.catchRadius() * c.brewer().catchMultiplier()));
            nodes.add(known ? n.kind().ordinal() : UNKNOWN_KIND);
            nodes.add(brewed ? 1 : n.id().equals(c.heatingNode()) ? 2 : 0);
        }
        v.put("nodes", new IntArrayTag(nodes));
        v.put("node_ids", nodeIds);
        List<Integer> curdles = new ArrayList<>();
        for (AlchemyMap.Curdle k : map.curdles()) {
            if (!AlchemyFog.visible(map, k.centre().flat(), viewer.level(), viewer.elements(), viewer.patches(), patchRadius)) continue;
            curdles.add(c100(k.centre().x()));
            curdles.add(c100(k.centre().y()));
            curdles.add(c100(k.centre().z()));
            curdles.add(c100(k.radius()));
            curdles.add(1);   // every patch spoils every brew now (no reagent keys); the client still reads a flag
        }
        v.put("curdles", new IntArrayTag(curdles));
        List<Integer> far = new ArrayList<>();
        for (AlchemyMap.FarRegion r : map.farRegions()) {
            if (!viewer.elements().contains(r.element())) continue;
            far.add((int) Math.round(r.fromBearing()));
            far.add((int) Math.round(r.toBearing()));
        }
        v.put("far", new IntArrayTag(far));
        v.putInt("effects", c.landings().size());
        v.putInt("water", be.plainWater() ? Math.max(1, be.waterLevels()) : AlchemistCauldronBlockEntity.WATER_FULL);
        return v;
    }

    private static IntArrayTag points(List<Vec3> pts) {
        List<Integer> out = new ArrayList<>();
        for (Vec3 p : pts) {
            out.add(c100(p.x()));
            out.add(c100(p.y()));
            out.add(c100(p.z()));
        }
        return new IntArrayTag(out);
    }

    private static int c100(double v) { return (int) Math.round(v * 100); }
}
