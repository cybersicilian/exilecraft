package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A settlement laid out at generation becomes a town the first time its start chunk loads (#131): Commons founds the
 * town at the hall (or joins the town already within reach), {@link TownBuilds} records each first building as a
 * finished site of its blueprint and the town's layout as the settlement's, so growth goes on from what stands
 * ({@link TownGrowth}), and settlers come for its beds: one per bed up to its size's cap, the first ones taking the
 * trades its buildings house, each starting at a bed (Commons places one it cannot set at the town's centre). Each
 * start is founded once ({@link TownBuilds#found}). A cavern start records its mouth and site score on the town, and is
 * refused where its hall is inside another town's column (#2661). A cavern town also keeps its lamps for the lamp-day
 * and is peopled from the deep species by its site's score ({@link DeepPeoples}, #2662); an Undergarden town has no
 * mouth, its chamber carries the score. A cavern town keeps its kit's cuts, and each floor room of its wall rooms
 * brings a settler to its bed ({@link CavernRooms}, #2784). The streets its houses were laid out along ({@link TownPlan},
 * #2804; worn to a path at generation and a hub's cross street, {@link StreetPiece}, #2808) are drawn as the town's
 * roads, for its road gang to pave and growth to line ({@link Sites#roadside}). A sky start (#3589) keeps its dock as
 * the town's gate and is peopled by the species that fly ({@link SkyPeoples}). Without
 * Commons nothing is founded and the buildings stand empty.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class SettlementFounding {
    /** Starts found in loaded chunks, waiting for the server thread. */
    private record Waiting(ResourceKey<Level> dimension, long chunk, StructureStart start) {
    }

    private static final Deque<Waiting> QUEUE = new ArrayDeque<>();
    /** Starts founded per server tick, at most. */
    static final int PER_TICK = 2;

    private SettlementFounding() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load e) {
        if (e.getLevel().isClientSide() || !(e.getChunk() instanceof LevelChunk chunk) || !(e.getLevel() instanceof ServerLevel level)) return;
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (!start.isValid() || start.getStructure().type() != Settlements.STRUCTURE.get()) continue;
            synchronized (QUEUE) {
                QUEUE.add(new Waiting(level.dimension(), chunk.getPos().toLong(), start));
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        for (int i = 0; i < PER_TICK; i++) {
            Waiting w;
            synchronized (QUEUE) {
                w = QUEUE.poll();
            }
            if (w == null) return;
            ServerLevel level = e.getServer().getLevel(w.dimension());
            if (level != null) found(level, w.chunk(), w.start());
        }
    }

    /** Founds one settlement start as a town, once. */
    static void found(ServerLevel level, long chunk, StructureStart start) {
        TownBuilds book = TownBuilds.get(level);
        if (!ModList.get().isLoaded("exile_commons") || !book.found(chunk)) return;
        List<SettlementPiece> pieces = new ArrayList<>();
        CavernPiece mouth = null, chamber = null, lift = null;
        SkyIslePiece isle = null;
        List<CavernPiece> hollow = new ArrayList<>();
        List<CavernKitPiece.Cut> kit = new ArrayList<>();
        List<BlockPos> lamps = new ArrayList<>();
        String lead = null;   // the people the kit was cut for (#2759)
        List<List<int[]>> streets = new ArrayList<>();   // the streets worn at generation (#2808)
        for (StructurePiece p : start.getPieces()) {
            if (p instanceof SeaHoldPiece hold) {
                if (!seaHold(level, hold)) book.retryFounding(chunk);
                return;
            }
            if (p instanceof WayworksTownPiece town) {
                wayworks(level, town);
                return;
            }
            if (p instanceof SettlementPiece sp) pieces.add(sp);
            else if (p instanceof SkyIslePiece ip) {
                if (ip.docked() || isle == null) isle = ip;   // the isle that keeps the dock
            }
            else if (p instanceof StreetPiece st) streets.addAll(st.lines());
            else if (p instanceof CavernKitPiece kp) {
                lead = kp.people;
                kit.add(kp.cut());
            } else if (p instanceof CavernPiece cp) {
                hollow.add(cp);
                if (cp.kind == CavernPiece.Kind.MOUTH) mouth = cp;
                else if (cp.kind == CavernPiece.Kind.CHAMBER) chamber = cp;
                else if (cp.kind == CavernPiece.Kind.LIFT) lift = cp;
                lamps.addAll(cp.lamps());
            }
        }
        if (pieces.isEmpty()) return;
        SettlementPiece first = pieces.get(0);
        BlockPos hall = first.middle();
        // A cavern holdout under another town's column is refused and stands empty (#2661, TownGround).
        Optional<UUID> id = CommonsTowns.townFor(level, hall, chamber != null);
        if (id.isEmpty()) return;
        TownBuilds.Town town = book.town(id.get());
        if (mouth != null) town.mouth = mouth.gate();
        if (lift != null) {   // a hub's lift to the seam (#2757): where you board it, and how far it drops
            int[] at = lift.lift().landing();
            town.lift = new BlockPos(at[0], at[1], at[2]);
            town.liftDrop = lift.lift().drop();
        }
        if (chamber != null) {
            town.cavernSite = chamber.marks;
            town.sunScale = chamber.sunScale;
            town.lamps.addAll(lamps);
            CommonsTowns.people(level, id.get(), DeepPeoples.weights(chamber.marks, first.settlement), lead);
            CommonsTowns.cavern(level, id.get(), chamber.marks);   // the inverted market, bunks, migrants (#2663)
            if (town.kit.isEmpty() && !kit.isEmpty()) {   // its cut rooms are its buildings, growth digs more (#2784)
                town.kit.addAll(kit);
                town.walls = CavernRooms.Walls.of(hollow, pieces).orElse(null);
            }
        }
        if (isle != null) {   // a sky town: its dock is its gate, its folk the peoples who fly (#3589)
            if (isle.docked()) town.dock = isle.gate();
            CommonsTowns.people(level, id.get(), SkyPeoples.weights(first.settlement), SkyPeoples.lead());
            CommonsTowns.sky(level, id.get());
        }
        if (town.layout == null && !first.layout.isEmpty()) town.layout = ResourceLocation.tryParse(first.layout);
        if (chamber == null && isle == null && town.layout != null) {   // its folk are the peoples who build in its style (#3339)
            java.util.Map<String, Integer> folk = PeopleStyles.weights(Blueprints.style(town.layout));
            if (!folk.isEmpty()) CommonsTowns.people(level, id.get(), folk);
        }
        if (town.size == null || first.settlement.ordinal() > town.size.ordinal()) town.size = first.settlement;   // the road tree (#2699)
        book.setDirty();
        if (streets.isEmpty()) streets.add(first.street());   // a start saved before #2808 keeps its line on the hall
        street(level, hall, streets);
        List<String> trades = new ArrayList<>();
        List<BlockPos> beds = new ArrayList<>();
        for (SettlementPiece p : pieces) {
            Optional<Blueprint> bp = Blueprints.INSTANCE.get(p.blueprint);
            Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(p.variant));
            if (v.isEmpty()) continue;
            TownBuilds.Site site = book.standing(town, bp.get(), v.get(), p.origin, p.rotation);
            // its workshop's crates (#2750); one in a chunk not loaded yet is chalked on a later work pass (#2796)
            site.unchalked = !Fittings.chalk(level, site);
            trades.addAll(bp.get().trades());
            v.get().stage(0).ifPresent(st -> {
                for (Blueprint.Point pt : st.points()) {
                    if (pt.kind().equals("bed")) beds.add(StageSteps.place(p.origin, p.rotation, p.size, pt.pos()).above());
                }
            });
        }
        String village = BuiltInRegistries.VILLAGER_TYPE.getKey(VillagerType.byBiome(level.getBiome(hall))).getPath();
        // The kit's floor rooms are homes besides the buildings' beds, one settler each; its ledge rooms stay bunks (#2784).
        List<BlockPos> homes = CavernRooms.homes(kit);
        int settlers = beds.isEmpty() && !homes.isEmpty() ? 0 : Math.max(1, Math.min(first.settlement.settlers, Math.max(beds.size(), 1)));
        for (int i = 0; i < settlers; i++) {
            BlockPos at = beds.isEmpty() ? hall.above() : beds.get(i % beds.size());
            CommonsTowns.settle(level, at, i < trades.size() ? trades.get(i) : null, village);
        }
        for (int i = 0; i < homes.size(); i++) {
            int n = settlers + i;
            CommonsTowns.settle(level, homes.get(i).above(), n < trades.size() ? trades.get(n) : null, village);
        }
    }

    /** Found the hold and put one gilled resident in each household. */
    static boolean seaHold(ServerLevel level, SeaHoldPiece hold) {
        Optional<UUID> founded = CommonsTowns.seaHold(level, hold.centre(), hold.capital());
        founded.ifPresent(id -> {
            TownBuilds.Town town = TownBuilds.get(level).town(id);
            town.size = hold.capital() ? Settlements.Size.HUB : Settlements.Size.HAMLET;
            TownBuilds.get(level).setDirty();
            int i = 0;
            for (BlockPos home : hold.homes()) {
                String trade = i == 0 ? "fisher" : i == 1 ? "scribe" : null;
                CommonsTowns.settle(level, home, trade, "plains");
                i++;
            }
        });
        return founded.isPresent();
    }

    /**
     * Founds a Wayworks town (#3488) at its middle: its folk are the town's default peoples, and a settler comes for each
     * bed its buildings hold, up to its size's cap, starting at that bed. It has no Exile blueprints, so its buildings
     * are not recorded as sites; growth goes on around them.
     */
    /**
     * The most citizens a Wayworks town is founded with, however many beds it has: what a town is held to run smoothly
     * with (Ian, 2026-12-17; {@code CrowdGameTest}).
     */
    private static final int MOST_WAYWORKS_SETTLERS = 50;

    static void wayworks(ServerLevel level, WayworksTownPiece piece) {
        BlockPos hall = piece.middle();
        Optional<UUID> id = CommonsTowns.townFor(level, hall, false);
        if (id.isEmpty()) return;
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town town = book.town(id.get());
        if (town.size == null || piece.size.ordinal() > town.size.ordinal()) town.size = piece.size;
        book.setDirty();
        List<BlockPos> beds = piece.beds();
        String village = BuiltInRegistries.VILLAGER_TYPE.getKey(VillagerType.byBiome(level.getBiome(hall))).getPath();
        // A citizen per bed (Ian, 2026-12-13: beds should approximate the citizens): Wayworks gives a town at least
        // its size's settlers in beds, and a hub's inns and houses a few more.
        int settlers = Math.max(1, Math.min(MOST_WAYWORKS_SETTLERS, beds.size()));
        for (int i = 0; i < settlers; i++) {
            CommonsTowns.settle(level, beds.isEmpty() ? hall.above() : beds.get(i), null, village);
        }
    }

    /**
     * Draws the settlement's streets (the street, then a hub's cross street, #2808) as road districts of the town at the
     * hall, once with the founding. A cavern town's are drawn too (#2826): its growth reads its chamber's floor
     * ({@link LiveGround}), so houses line them there, and its road gang paves them on that floor, not the surface above.
     */
    static void street(ServerLevel level, BlockPos hall, List<List<int[]>> streets) {
        CommonsDistricts.of(level, hall).ifPresent(b -> {
            boolean drawn = false;
            for (List<int[]> line : streets) {
                if (line.size() >= 2) drawn |= b.districts().road(line, Districts.NARROW, (x, z) -> true, hall.getX(), hall.getZ()).isPresent();
            }
            if (drawn) CommonsDistricts.changed(level);
        });
    }
}
