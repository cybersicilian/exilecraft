package com.cybersicilian.exile_wilderness.world.wayworks.far;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiDistantGeneratorMode;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGenerationStep;
import com.seibel.distanthorizons.api.enums.worldGeneration.EDhApiWorldGeneratorReturnType;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBiomeWrapper;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.factories.IDhApiWrapperFactory;
import com.seibel.distanthorizons.api.interfaces.override.worldGenerator.IDhApiWorldGenerator;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiLevelLoadEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.seibel.distanthorizons.api.objects.data.IDhApiFullDataSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Distant Horizons' far terrain from Wayworks (#3451): DH asks for a section of LOD columns and gets them from
 * {@link FarTerrain}, read from the seed, instead of having the server generate every chunk under them. Only DH's own
 * API is touched; the class is loaded only when DH is ({@link #register}). Overworld only for now: a ceilinged
 * dimension's first block from the top is its roof.
 */
public final class DhFarTerrain implements IDhApiWorldGenerator {
    /** Sky light over open ground, and none under it. */
    private static final int SKY = 15;

    private final FarTerrain terrain;
    private final IDhApiLevelWrapper wrapper;
    private final Map<BlockState, IDhApiBlockStateWrapper> blocks = new ConcurrentHashMap<>();
    private final Map<Object, IDhApiBiomeWrapper> biomes = new ConcurrentHashMap<>();

    private DhFarTerrain(ServerLevel level, IDhApiLevelWrapper wrapper) {
        this.terrain = new FarTerrain(level);
        this.wrapper = wrapper;
    }

    /** Hands DH the Wayworks far terrain for each overworld it loads on this side's server. */
    public static void register() {
        DhApi.events.bind(DhApiLevelLoadEvent.class, new DhApiLevelLoadEvent() {
            @Override
            public void onLevelLoad(DhApiEventParam<EventParam> event) {
                IDhApiLevelWrapper w = event.value.levelWrapper;
                if (w.getWrappedMcObject() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
                    // API_DATA_SOURCES replaces DH's chunk generation entirely, so structures (bridges, arches,
                    // towns) are not drawn far off yet. CHUNKS, the default until the seed-27 check passes, leaves DH
                    // running the world's real generator (FarSource).
                    if (FarSource.get() != FarSource.Kind.WAYWORKS) {
                        ExileWilderness.LOGGER.info("Distant Horizons generates real chunks for far terrain (far-terrain source CHUNKS)");
                        return;
                    }
                    DhApi.worldGenOverrides.registerWorldGeneratorOverride(w, new DhFarTerrain(level, w));
                    ExileWilderness.LOGGER.info("Wayworks draws Distant Horizons' far terrain for {}", level.dimension().location());
                }
            }
        });
    }

    @Override
    public EDhApiWorldGeneratorReturnType getReturnType() {
        return EDhApiWorldGeneratorReturnType.API_DATA_SOURCES;
    }

    @Override
    public boolean runApiValidation() {
        return Boolean.getBoolean("exile.farTerrain.validate");
    }

    @Override
    public CompletableFuture<Void> generateLod(int chunkMinX, int chunkMinZ, int lodX, int lodZ, byte detail,
                                               IDhApiFullDataSource out, EDhApiDistantGeneratorMode mode,
                                               ExecutorService pool, Consumer<IDhApiFullDataSource> done) {
        return CompletableFuture.runAsync(() -> {
            int width = out.getWidthInDataColumns();
            // Each column's middle stands for the 2^detail blocks it covers.
            FarColumn[] columns = terrain.section(chunkMinX << 4, chunkMinZ << 4, 1 << detail, width);
            for (int j = 0; j < width; j++) {
                for (int i = 0; i < width; i++) {
                    out.setApiDataPointColumn(i, j, EDhApiWorldGenerationStep.SURFACE, points(columns[j * width + i], detail));
                }
            }
            done.accept(out);
        }, pool);
    }

    /** The column top down: the fluid over it if any, its top block, then its ground to the world's floor. */
    private List<DhApiTerrainDataPoint> points(FarColumn c, byte detail) {
        IDhApiBiomeWrapper biome = biomes.computeIfAbsent(c.biome(),
                b -> factory().getBiomeWrapper(new Object[] {b}, wrapper));
        List<DhApiTerrainDataPoint> out = new ArrayList<>(4);
        int top = c.groundTop();
        if (c.canopy() > 0) {
            out.add(DhApiTerrainDataPoint.create(detail, 0, SKY, top + 2, top + 2 + c.canopy(), block(c.leaves()), biome));
        }
        if (c.wet()) {
            out.add(DhApiTerrainDataPoint.create(detail, 0, SKY, top, c.fluidTop(), block(c.fluid()), biome));
        }
        out.add(DhApiTerrainDataPoint.create(detail, 0, c.wet() ? SKY - 2 : SKY, top - 1, top, block(c.top()), biome));
        if (top - 1 > terrain.minY()) {
            out.add(DhApiTerrainDataPoint.create(detail, 0, 0, terrain.minY(), top - 1, block(c.ground()), biome));
        }
        return out;
    }

    private IDhApiBlockStateWrapper block(BlockState s) {
        return blocks.computeIfAbsent(s, b -> factory().getBlockStateWrapper(new Object[] {b}, wrapper));
    }

    private static IDhApiWrapperFactory factory() {
        return DhApi.Delayed.wrapperFactory;
    }

    @Override
    public void preGeneratorTaskStart() {
    }

    @Override
    public void close() {
    }
}
