package com.cybersicilian.exile_core.compat.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.map.MapLayers;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What MineTorio's own map screen did that the pack keeps, on the atlas instead (Ian, 2026-12-04: "Fold into atlas",
 * #2105). Its map tags and the display panels set to show on the map are marks; with a connected spidertron remote in
 * either hand, a right-click on the open atlas sends the spidertron there (shift adds a waypoint), as MineTorio's map
 * did. Its rail signals and stops go with its trains (cut), and its pollution is off (Exile Core's air is
 * {@code pollution.client.AirLayer}).
 *
 * <p>MineTorio has no jar at compile time, so this is reflection, pinned to 1.21.1-0.1.0-beta.112: while the atlas is
 * open it asks MineTorio's client map ({@code client.MapView.request}) for the ground in view every two seconds (its
 * server sends only what changed since), and reads {@code MapView.labels()}. When a member is missing the layer goes
 * quiet with one log line.
 */
public final class MineTorioMapLayer implements MapLayers.Layer {
    private static final String ROOT = "com.projectreddog.minetorio.";
    private static final long EVERY_MS = 2000;
    /** MineTorio's own cap on a request's radius, in chunks. */
    private static final int MOST_CHUNKS = 24;
    private static final int TAG_INK = 0xFF2A1A0C;
    private static final int PANEL_INK = 0xFF2F5A7A;

    private Method request, labels, kind, x, z, text, icon, connected;
    private Class<?> remote;
    private Constructor<?> order;
    private int tagKind, panelKind;
    private boolean ok;
    private long askedAt;

    public MineTorioMapLayer() {
        try {
            Class<?> view = Class.forName(ROOT + "client.MapView");
            request = view.getDeclaredMethod("request", Minecraft.class, ResourceKey.class, double.class, double.class, int.class);
            labels = view.getDeclaredMethod("labels");
            request.setAccessible(true);
            labels.setAccessible(true);
            Class<?> label = Class.forName(ROOT + "network.ModNetwork$MapLabel");
            kind = label.getMethod("kind");
            x = label.getMethod("x");
            z = label.getMethod("z");
            text = label.getMethod("text");
            icon = label.getMethod("icon");
            tagKind = label.getField("TAG").getInt(null);
            panelKind = label.getField("PANEL").getInt(null);
            remote = Class.forName(ROOT + "vehicle.SpidertronRemoteItem");
            connected = remote.getMethod("connected", ItemStack.class);
            order = Class.forName(ROOT + "network.ModNetwork$SpidertronMapOrder").getConstructor(int.class, int.class, boolean.class);
            ok = true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            ExileCore.LOGGER.warn("Atlas: MineTorio's map not found; its tags, panels and spidertron orders stay off the atlas", ex);
        }
    }

    @Override
    public List<MapLayers.Mark> marks(MapLayers.View view) {
        if (!ok || !view.full()) return List.of();
        Minecraft mc = Minecraft.getInstance();
        try {
            long now = System.currentTimeMillis();
            if (now - askedAt >= EVERY_MS && mc.getConnection() != null) {
                askedAt = now;
                int r = Math.min(MOST_CHUNKS, (int) Math.ceil(Math.max(view.x1() - view.x0(), view.z1() - view.z0()) / 32) + 1);
                request.invoke(null, mc, view.dimension(), (view.x0() + view.x1()) / 2, (view.z0() + view.z1()) / 2, r);
            }
            List<MapLayers.Mark> out = new ArrayList<>();
            for (Object l : (List<?>) labels.invoke(null)) {
                int k = (int) kind.invoke(l);
                if (k != tagKind && k != panelKind) continue;
                int lx = (int) x.invoke(l), lz = (int) z.invoke(l);
                if (!view.contains(lx, lz)) continue;
                out.add(new MapLayers.Mark(lx + 0.5, lz + 0.5, k == tagKind ? TAG_INK : PANEL_INK, item((String) icon.invoke(l)),
                        Component.literal((String) text.invoke(l))));
            }
            return out;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            quiet(ex);
            return List.of();
        }
    }

    @Override
    public boolean order(MapLayers.View view, int bx, int bz, boolean add) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!ok || p == null || !(holds(p.getMainHandItem()) || holds(p.getOffhandItem()))) return false;
        try {
            PacketDistributor.sendToServer((CustomPacketPayload) order.newInstance(bx, bz, add));
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            quiet(ex);
            return false;
        }
    }

    private boolean holds(ItemStack s) {
        try {
            return remote.isInstance(s.getItem()) && (boolean) connected.invoke(null, s);
        } catch (ReflectiveOperationException | RuntimeException ex) {
            quiet(ex);
            return false;
        }
    }

    private static ItemStack item(String id) {
        ResourceLocation rl = id == null || id.isEmpty() ? null : ResourceLocation.tryParse(id);
        ItemStack s = rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(rl));
        return s.isEmpty() ? new ItemStack(Items.PAPER) : s;
    }

    private void quiet(Exception ex) {
        ok = false;
        ExileCore.LOGGER.warn("Atlas: MineTorio's map failed; its layer is off", ex);
    }
}
