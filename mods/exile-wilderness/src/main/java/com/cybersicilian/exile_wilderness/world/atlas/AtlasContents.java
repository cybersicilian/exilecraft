package com.cybersicilian.exile_wilderness.world.atlas;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What an atlas holds: its maps (each with where it lies, so the client can lay them side by side without the
 * map's own data, which it doesn't send centres for). The atlas starts new maps itself, with no paper to feed it, at
 * the atlas's scale. Immutable, as an item component must be. Atlases saved with the old {@code paper} count still
 * load: the codec ignores it.
 */
public record AtlasContents(List<Sheet> maps, int scale) {
    public static final int MAX_MAPS = 512;
    /** 256 blocks a map: close enough to read a village, wide enough that a day's walk takes a handful. */
    public static final AtlasContents EMPTY = new AtlasContents(List.of(), 1);

    /** One map in the atlas: its id, centre, scale and dimension ("minecraft:overworld"). */
    public record Sheet(int id, int x, int z, int scale, String dimension) {
        static final Codec<Sheet> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("id").forGetter(Sheet::id),
                Codec.INT.fieldOf("x").forGetter(Sheet::x),
                Codec.INT.fieldOf("z").forGetter(Sheet::z),
                Codec.INT.fieldOf("scale").forGetter(Sheet::scale),
                Codec.STRING.fieldOf("dimension").forGetter(Sheet::dimension)).apply(i, Sheet::new));
        static final StreamCodec<ByteBuf, Sheet> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Sheet::id,
                ByteBufCodecs.VAR_INT, Sheet::x,
                ByteBufCodecs.VAR_INT, Sheet::z,
                ByteBufCodecs.VAR_INT, Sheet::scale,
                ByteBufCodecs.STRING_UTF8, Sheet::dimension,
                Sheet::new);

        /** Half the map's width in blocks. */
        public int half() {
            return 64 << scale;
        }

        public boolean covers(String dim, double bx, double bz) {
            return dimension.equals(dim) && bx >= x - half() && bx < x + half()
                    && bz >= z - half() && bz < z + half();
        }
    }

    public static final Codec<AtlasContents> CODEC = RecordCodecBuilder.create(i -> i.group(
            Sheet.CODEC.listOf().fieldOf("maps").forGetter(AtlasContents::maps),
            Codec.INT.fieldOf("scale").forGetter(AtlasContents::scale)).apply(i, AtlasContents::new));
    public static final StreamCodec<ByteBuf, AtlasContents> STREAM_CODEC = StreamCodec.composite(
            Sheet.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_MAPS)), AtlasContents::maps,
            ByteBufCodecs.VAR_INT, AtlasContents::scale,
            AtlasContents::new);

    public AtlasContents {
        maps = List.copyOf(maps);
    }

    /** The map at this spot in this dimension, preferring the most detailed (smallest scale), or null. */
    public Sheet at(String dim, double bx, double bz) {
        Sheet best = null;
        for (Sheet s : maps) {
            if (s.covers(dim, bx, bz) && (best == null || s.scale() < best.scale())) {
                best = s;
            }
        }
        return best;
    }

    public boolean has(int id) {
        return maps.stream().anyMatch(s -> s.id() == id);
    }

    public boolean full() {
        return maps.size() >= MAX_MAPS;
    }

    public AtlasContents with(Sheet sheet) {
        if (has(sheet.id()) || full()) {
            return this;
        }
        List<Sheet> more = new ArrayList<>(maps);
        more.add(sheet);
        return new AtlasContents(more, scale);
    }
}
