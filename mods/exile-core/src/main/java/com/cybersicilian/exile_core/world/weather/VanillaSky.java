package com.cybersicilian.exile_core.world.weather;

import com.cybersicilian.exile.rules.weather.Storm;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Vanilla's weather as a {@link Sky.Source}: rain falls everywhere at once, and a thunderstorm is one storm over the
 * whole world (over a snowy biome, with a snowstorm under it). There is no wind. It keeps every weather rule working in
 * dev runs and tests, and in a world started without the weather engine.
 */
final class VanillaSky implements Sky.Source {
    static final VanillaSky INSTANCE = new VanillaSky();
    /** Covers anything a caller can ask about. */
    private static final double EVERYWHERE = 30_000_000;
    /** Five minutes, as vanilla's /weather thunder would last for a boss. */
    private static final int SUMMONED_TICKS = 6_000;

    private VanillaSky() {}

    @Override
    public boolean precipitating(Level level, BlockPos pos) { return level.isRaining(); }

    @Override
    public Vec3 wind(Level level, BlockPos pos) { return Vec3.ZERO; }

    @Override
    public List<Storm> storms(Level level, BlockPos pos, double radius) {
        if (!level.isRaining()) return List.of();
        List<Storm> out = new ArrayList<>(2);
        boolean thunder = level.isThundering();
        double intensity = thunder ? level.getThunderLevel(1) : level.getRainLevel(1);
        out.add(everywhere(1, thunder ? Storm.Kind.THUNDER : Storm.Kind.RAIN, pos, intensity));
        if (thunder && level.getBiome(pos).value().coldEnoughToSnow(pos)) out.add(everywhere(2, Storm.Kind.SNOWSTORM, pos, intensity));
        return out;
    }

    private static Storm everywhere(long id, Storm.Kind kind, BlockPos pos, double intensity) {
        return new Storm(id, kind, -1, pos.getX(), pos.getZ(), EVERYWHERE, 0, 0, true, intensity);
    }

    @Override
    public void summonThunder(ServerLevel level, BlockPos pos) { level.setWeatherParameters(0, SUMMONED_TICKS, true, true); }

    @Override
    public void clearStorms(ServerLevel level, BlockPos pos) { level.setWeatherParameters(SUMMONED_TICKS, 0, false, false); }

    /** One storm over the whole world: clearing it clears everyone's rain. */
    @Override
    public boolean local() { return false; }
}
