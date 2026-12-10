package com.cybersicilian.exile_portals;

import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_portals.far.FarViewers;
import com.cybersicilian.exile_portals.window.Window;
import com.cybersicilian.exile_portals.window.Windows;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;

/**
 * Exile Portals as Exile Core's {@link SeeThroughPortals}. Opening is idempotent: a link opening onto the same place
 * as a window already there returns that window's ids. {@code interactable} is not honoured (no raycast hooks, by
 * design): blocks on the far side are seen, never used.
 */
public final class PortalsBridge implements SeeThroughPortals {
    @Override
    public List<UUID> open(Link link) {
        ServerLevel near = link.from();
        ServerLevel far = near.getServer().getLevel(link.to());
        UUID forwardId = UUID.randomUUID(), backId = UUID.randomUUID();
        boolean both = link.bothWays() && far != null;
        Window forward = Window.of(link, forwardId, both ? Optional.of(backId) : Optional.empty());
        if (forward == null) {
            ExilePortals.LOG.warn("exile_portals: not opening {}: a window is at most {} blocks a side", link.tag(), Window.MAX_SIZE);
            return List.of();
        }
        Windows nearWindows = Windows.get(near);
        Window existing = nearWindows.sameOpening(forward);
        if (existing != null) {
            List<UUID> ids = new ArrayList<>(List.of(existing.id()));
            existing.pair().ifPresent(ids::add);
            return ids;
        }
        nearWindows.add(forward);
        List<UUID> ids = new ArrayList<>(List.of(forwardId));
        if (both) {
            Windows.get(far).add(forward.reverse(backId, link.backTeleports()));
            ids.add(backId);
        }
        return ids;
    }

    @Override
    public boolean close(ServerLevel level, UUID id) {
        Window w = Windows.get(level).remove(id);
        if (w == null) return false;
        FarViewers.release(level.getServer(), id);
        w.pair().ifPresent(pid -> {
            ServerLevel far = level.getServer().getLevel(w.farLevel());
            if (far != null && Windows.get(far).remove(pid) != null) FarViewers.release(level.getServer(), pid);
        });
        return true;
    }
}
