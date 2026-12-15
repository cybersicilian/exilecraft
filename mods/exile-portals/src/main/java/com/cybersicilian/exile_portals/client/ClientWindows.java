package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.net.Payloads;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** The client's windows, by id: opened, filled and closed by the server's messages. */
public final class ClientWindows {
    /** Time a frame may spend remeshing far sections. */
    static final long MESH_BUDGET_NANOS = 3_000_000;
    private static final Map<UUID, ClientWindow> WINDOWS = new HashMap<>();
    private static Object level;

    private ClientWindows() {
    }

    public static void open(Payloads.Open p) {
        close(p.window().id());
        if (Minecraft.getInstance().level == null) return;
        WINDOWS.put(p.window().id(), new ClientWindow(p));
        IrisPipelines.warm(p.window());
    }

    public static void section(Payloads.Section s) {
        ClientWindow w = WINDOWS.get(s.id());
        if (w == null) return;
        w.box.accept(s);
        w.mesh.markAll();
    }

    public static void delta(Payloads.Delta d) {
        ClientWindow w = WINDOWS.get(d.id());
        if (w == null) return;
        for (int i = 0; i < d.positions().size(); i++) {
            BlockPos pos = BlockPos.of(d.positions().get(i));
            w.box.set(pos, Block.stateById(d.states().get(i)));
            w.mesh.markBlock(pos);
        }
    }

    /** A far section's light, sent again after a block change: the section and the ones it touches are remeshed. */
    public static void light(Payloads.Light l) {
        ClientWindow w = WINDOWS.get(l.id());
        if (w == null) return;
        w.box.light(l);
        w.mesh.markSection(l.x(), l.y(), l.z());
    }

    public static void close(UUID id) {
        ClientWindow w = WINDOWS.remove(id);
        if (w != null) w.close();
    }

    static ClientWindow get(UUID id) {
        return WINDOWS.get(id);
    }

    /** Per frame: drops the windows of a level we have left (but the one being crossed), then spends the mesh budget. */
    static void update() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            level = mc.level;
            ClientWindow keep = ClientCrossing.home();
            WINDOWS.values().removeIf(w -> {
                boolean drop = w != keep && !w.window.level().equals(mc.level == null ? null : mc.level.dimension());
                if (drop) w.close();
                return drop;
            });
        }
        long end = System.nanoTime() + MESH_BUDGET_NANOS;
        for (ClientWindow w : WINDOWS.values()) {
            if (!w.mesh.ready()) w.mesh.update(Math.max(end - System.nanoTime(), 1));
        }
    }

    /** Removes windows that belong to another dimension than the player's (after a crossing has finished). */
    static void dropForeign() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        WINDOWS.values().removeIf(w -> {
            boolean drop = !w.window.level().equals(mc.level.dimension());
            if (drop) w.close();
            return drop;
        });
    }

    /** The drawable windows the camera is in front of, nearest first, at most {@code max}. */
    static List<ClientWindow> nearest(Vec3 cam, int max) {
        List<ClientWindow> out = new ArrayList<>();
        for (ClientWindow w : WINDOWS.values()) {
            if (w.drawable() && w.window.depth(cam) > -3 && w.window.center().distanceToSqr(cam) < 80 * 80) out.add(w);
        }
        out.sort(Comparator.comparingDouble(w -> w.window.center().distanceToSqr(cam)));
        return out.size() > max ? out.subList(0, max) : out;
    }

    /** Number of open windows (tests, debugging). */
    public static int count() {
        return WINDOWS.size();
    }
}
