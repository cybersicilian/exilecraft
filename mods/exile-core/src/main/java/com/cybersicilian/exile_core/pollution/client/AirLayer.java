package com.cybersicilian.exile_core.pollution.client;

import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_core.pollution.AirMap;
import com.cybersicilian.exile_core.pollution.NestChart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Air pollution and charted nests on the map (#2105): the air as a sooty wash over each chunk, stronger the higher its
 * pressure (none below a twentieth), and each nest a radar charted as its own block, ringed in red. Asks
 * {@link AirMap} for the ground in view at most once a second, and again when the view moves past what it holds.
 */
public final class AirLayer implements MapLayers.Layer {
    private static final int SOOT = 0x6E2A1C;
    private static final int RED_INK = 0xFFA8322A;
    private static final float FAINTEST = 0.05f;
    private static final long EVERY_MS = 1000;

    private volatile AirMap.Answer held;
    private volatile ResourceKey<Level> heldIn;
    private long askedAt;
    /** When the open atlas last asked: the minimap, drawn under it, must not take its turn meanwhile. */
    private long fullAt;

    public AirLayer() {
        AirMap.onAnswer = a -> {
            Minecraft mc = Minecraft.getInstance();
            held = a;
            heldIn = mc.level == null ? null : mc.level.dimension();
        };
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        ask(view);
        AirMap.Answer a = current(view);
        if (a == null || a.nests().isEmpty()) return List.of();
        List<MapLayers.Mark> out = new ArrayList<>();
        for (NestChart.Nest n : a.nests()) {
            int x = BlockPos.getX(n.pos()), z = BlockPos.getZ(n.pos());
            if (!view.contains(x, z)) continue;
            Block block = BuiltInRegistries.BLOCK.get(n.block());
            out.add(new MapLayers.Mark(x + 0.5, z + 0.5, RED_INK, new ItemStack(block), block.getName()));
        }
        return out;
    }

    @Override
    public int tint(MapLayers.View view, int chunkX, int chunkZ) {
        AirMap.Answer a = current(view);
        float p = a == null ? 0 : a.at(chunkX, chunkZ);
        return p < FAINTEST ? 0 : Math.round(40 + p * 110) << 24 | SOOT;
    }

    private AirMap.Answer current(MapLayers.View view) {
        return view.dimension().equals(heldIn) ? held : null;
    }

    /** Asks for the view's square once a second (the open atlas before the minimap under it). */
    private void ask(MapLayers.View view) {
        long now = System.currentTimeMillis();
        if (!view.full() && now - fullAt < 2 * EVERY_MS) return;
        if (now - askedAt < EVERY_MS || Minecraft.getInstance().getConnection() == null) return;
        int cx = (int) Math.floor((view.x0() + view.x1()) / 32), cz = (int) Math.floor((view.z0() + view.z1()) / 32);
        int r = Math.min(AirMap.MOST, (int) Math.ceil(Math.max(view.x1() - view.x0(), view.z1() - view.z0()) / 32) + 1);
        askedAt = now;
        if (view.full()) fullAt = now;
        PacketDistributor.sendToServer(new AirMap.Ask(cx, cz, r));
    }
}
