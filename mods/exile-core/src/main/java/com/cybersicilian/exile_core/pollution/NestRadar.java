package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.RadarSweep;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Cue;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The pack's one radar is Create Things and Misc's handheld radar (DESIGN-CALLS "One radar", 2026-11-30). Used, the
 * jar's own code makes every living thing within 25 blocks glow for 3 s, on a 25 s cooldown: biters, raiders and the
 * Warden included (the worn radar's verb, enemies near you, folded in). This adds MineTorio's radar's verb, finding
 * nests: the same pulse points at the {@value #SHOWN} nearest nests within {@value #REACH_CHUNKS} chunks, each with a
 * {@link Cue} mark and dial {@value #ARM} blocks out in its direction (fuller the nearer, the nest in its face), and,
 * with MineTorio loaded, charts the loaded chunks in that reach onto MineTorio's map, so the nests show there for the
 * artillery remote and turrets. Every nest in reach is charted for the atlas too ({@link NestChart}, #2105).
 *
 * <p>Nests are the {@code nests} rows of {@link PollutionTable}, read from the list the last pollution step found
 * ({@link PollutionService#nests}): no scan of its own and nothing per tick. Vanilla checks the item's cooldown before
 * {@code RightClickItem} fires, so this runs once per pulse. With pollution off the radar still lights entities but
 * finds no nests.
 */
public final class NestRadar {
    public static final String MODID = "create_things_and_misc";
    public static final ResourceLocation RADAR = ResourceLocation.fromNamespaceAndPath(MODID, "radar");
    /** MineTorio's radar's reach ({@code RadarBlockEntity.CHUNK_RANGE}). */
    static final int REACH_CHUNKS = 7;
    static final int SHOWN = 3;
    static final int ARM = 4;

    @SubscribeEvent
    public void onUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getEntity() instanceof ServerPlayer p && RADAR.equals(BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem()))) sweep(p);
    }

    static void sweep(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        List<BlockPos> nests = new ArrayList<>();
        for (BlockPos n : PollutionService.INSTANCE.nests(level)) {
            if (level.isLoaded(n) && PollutionTable.INSTANCE.nest(level.getBlockState(n)) != null) nests.add(n);
        }
        List<int[]> columns = new ArrayList<>(nests.size());
        for (BlockPos n : nests) columns.add(new int[] {n.getX(), n.getZ()});
        double reach = REACH_CHUNKS * 16;
        for (RadarSweep.Blip b : RadarSweep.nearest(p.getX(), p.getZ(), columns, reach, SHOWN)) {
            BlockPos nest = nests.get(b.index());
            double[] off = RadarSweep.pointer(p.getX(), p.getZ(), nest.getX(), nest.getZ(), ARM);
            BlockPos at = BlockPos.containing(p.getX() + off[0], p.getEyeY(), p.getZ() + off[1]);
            BlockState state = level.getBlockState(nest);
            Cue.mark(p, at);
            Cue.glance(p, at, Cue.Gauge.HEAT, RadarSweep.closeness(b.distance(), reach), new ItemStack(state.getBlock()));
        }
        NestChart.get(level).chart(level, p.getX(), p.getZ(), reach, nests); // for the atlas (AirMap, #2105)
        MineTorioMap.chart(level, p.chunkPosition(), REACH_CHUNKS);
    }

    /**
     * MineTorio's map, by reflection (no MineTorio jar at compile time): {@code MapData.get(level).chartAround(level,
     * centre, radius)} charts the loaded chunks in reach, their nests included; it never loads or generates a chunk.
     * Pinned against MineTorio 1.21.1-0.1.0-beta.112; when it updates, re-read {@code map/MapData.chartAround}. A
     * missing method switches the charting off with one log line; the cues still show.
     */
    private static final class MineTorioMap {
        private static Method get, chartAround;
        private static boolean tried;

        static void chart(ServerLevel level, ChunkPos centre, int radius) {
            if (!ModList.get().isLoaded("minetorio") || !ready()) return;
            try {
                chartAround.invoke(get.invoke(null, level), level, centre, radius);
            } catch (ReflectiveOperationException | RuntimeException ex) {
                ExileCore.LOGGER.warn("Radar: MineTorio's map could not be charted; charting off", ex);
                chartAround = null;
            }
        }

        private static synchronized boolean ready() {
            if (!tried) {
                tried = true;
                try {
                    Class<?> map = Class.forName("com.projectreddog.minetorio.map.MapData");
                    get = map.getMethod("get", ServerLevel.class);
                    chartAround = map.getMethod("chartAround", ServerLevel.class, ChunkPos.class, int.class);
                } catch (ReflectiveOperationException ex) {
                    ExileCore.LOGGER.warn("Radar: MineTorio's MapData not found; nests are not charted on its map", ex);
                }
            }
            return get != null && chartAround != null;
        }
    }
}
