package com.cybersicilian.exile_core.map;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * What other systems lay over the pack's map (the Wilderness atlas and its minimap, #2105): marks at points, tints per
 * chunk, and orders given by right-clicking the open atlas. A drawer asks every registered {@link Layer} for the
 * {@link View} it shows each frame; a layer answers from what it already holds and may ask its server for more (no
 * blocking). Client side only; nothing here touches rendering, so a layer is plain data.
 *
 * <p>Layers so far: charted biter nests and air pollution ({@code pollution.client.AirLayer}), MineTorio's map tags,
 * display panels and spidertron orders ({@code compat.client.MineTorioMapLayer}). Satiscraftory's scanner tints still
 * come over Wilderness's IMC ({@code MinimapTints}), since that fork does not build against Exile Core.
 */
public final class MapLayers {
    private static final List<Layer> LAYERS = new CopyOnWriteArrayList<>();

    private MapLayers() {
    }

    /**
     * The ground a map shows: its dimension and block bounds (x0 &lt; x1, z0 &lt; z1). {@code full} is the open atlas, where
     * a layer may fetch what is worth a request; false is the minimap, drawn every frame.
     */
    public record View(ResourceKey<Level> dimension, double x0, double z0, double x1, double z1, boolean full) {
        public boolean contains(double x, double z) {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }
    }

    /** A point on the map: an icon ringed in {@code argb}, named by {@code label} on hover. */
    public record Mark(double x, double z, int argb, ItemStack icon, Component label) {
    }

    public interface Layer {
        /** The marks inside the view. */
        default List<Mark> marks(View view) {
            return List.of();
        }

        /** An ARGB wash over the chunk ({@code chunkX, chunkZ}), 0 for none. */
        default int tint(View view, int chunkX, int chunkZ) {
            return 0;
        }

        /**
         * A right-click on the open atlas at block ({@code x, z}); {@code add} when shift is held. True when this layer
         * took it as an order (the first that does wins).
         */
        default boolean order(View view, int x, int z, boolean add) {
            return false;
        }
    }

    public static void register(Layer layer) {
        LAYERS.add(layer);
    }

    public static boolean any() {
        return !LAYERS.isEmpty();
    }

    public static List<Mark> marks(View view) {
        List<Mark> out = new ArrayList<>();
        for (Layer l : LAYERS) {
            out.addAll(l.marks(view));
        }
        return out;
    }

    /** The layers' tints over one chunk, the later laid over the earlier. */
    public static int tint(View view, int chunkX, int chunkZ) {
        int out = 0;
        for (Layer l : LAYERS) {
            int t = l.tint(view, chunkX, chunkZ);
            if ((t >>> 24) != 0) {
                out = t;
            }
        }
        return out;
    }

    public static boolean order(View view, int x, int z, boolean add) {
        for (Layer l : LAYERS) {
            if (l.order(view, x, z, add)) {
                return true;
            }
        }
        return false;
    }
}
