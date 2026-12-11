package com.cybersicilian.exile_legends.realm.client;

import com.cybersicilian.exile_core.map.MapLayers;
import com.cybersicilian.exile_legends.realm.RealmMap;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BannerBlock;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The realms on the open atlas (docs/realms.md R1, #1420): each realm's land washed faintly in its arms' colour, its
 * border inked in the same colour a chunk wide, and its seat marked with a banner of its field, named on hover (the
 * realm and its house). Only on the open atlas, never the minimap, so the minimap stays the walker's map. Asks
 * {@link RealmMap} for the ground in view at most once a second.
 */
public final class RealmMapLayer implements MapLayers.Layer {
    private static final int WASH = 0x24;
    private static final int BORDER = 0x9C;
    private static final long EVERY_MS = 1000;
    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private volatile RealmMap.Answer held = RealmMap.Answer.EMPTY;
    private long askedAt;

    private RealmMapLayer() {
        RealmMap.onAnswer = a -> held = a;
    }

    public static void register() {
        MapLayers.register(new RealmMapLayer());
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        if (!view.full() || view.dimension() != Level.OVERWORLD) return List.of();
        ask(view);
        List<MapLayers.Mark> out = new ArrayList<>();
        for (RealmMap.Realm r : held.realms()) {
            if (!view.contains(r.seatX(), r.seatZ())) continue;
            ItemStack banner = new ItemStack(BannerBlock.byColor(DyeColor.byId(r.field())).asItem());
            out.add(new MapLayers.Mark(r.seatX() + 0.5, r.seatZ() + 0.5, 0xFF000000 | colour(r.ink()), banner,
                    Component.literal(r.name())));
        }
        return out;
    }

    @Override
    public int tint(MapLayers.View view, int chunkX, int chunkZ) {
        if (!view.full() || view.dimension() != Level.OVERWORLD) return 0;
        RealmMap.Answer a = held;
        int[] c = a.cell(chunkX, chunkZ);
        int realm = a.realmAt(c[0], c[1]);
        if (realm < 0 || realm >= a.realms().size()) return 0;
        int alpha = border(a, chunkX, chunkZ, c, realm) ? BORDER : WASH;
        return alpha << 24 | colour(a.realms().get(realm).ink());
    }

    /** Whether a chunk lies on its cell's edge toward a cell another realm, or none, holds. */
    private static boolean border(RealmMap.Answer a, int chunkX, int chunkZ, int[] c, int realm) {
        int inX = Math.floorMod(chunkX - a.x0(), a.step()), inZ = Math.floorMod(chunkZ - a.z0(), a.step());
        for (int[] s : SIDES) {
            boolean edge = s[0] > 0 ? inX == a.step() - 1 : s[0] < 0 ? inX == 0 : s[1] > 0 ? inZ == a.step() - 1 : inZ == 0;
            if (!edge) continue;
            int col = c[0] + s[0], row = c[1] + s[1];
            boolean outside = col < 0 || row < 0 || col >= a.side() || row >= a.side();
            if (!outside && a.realmAt(col, row) != realm) return true;
        }
        return false;
    }

    private static int colour(int dye) {
        return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Asks for the square in view once a second. */
    private void ask(MapLayers.View view) {
        long now = System.currentTimeMillis();
        if (now - askedAt < EVERY_MS || Minecraft.getInstance().getConnection() == null) return;
        int cx = (int) Math.floor((view.x0() + view.x1()) / 32), cz = (int) Math.floor((view.z0() + view.z1()) / 32);
        int r = Math.min(RealmMap.MOST,
                (int) Math.ceil(Math.max(view.x1() - view.x0(), view.z1() - view.z0()) / 32) + 1);
        askedAt = now;
        PacketDistributor.sendToServer(new RealmMap.Ask(cx, cz, r));
    }
}
