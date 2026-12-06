package com.cybersicilian.exile_core.progress;

import java.util.Optional;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What other systems ask of a player's progression, read from their advancements (the record since the Leads went,
 * {@code docs/progression/advancements.md}). Record only: nothing here gates a verb.
 */
public final class Progress {
    /** A node to name as "next": its title, description, icon, and how many of its criteria are done. */
    public record Next(ResourceLocation id, Component title, Component description, ItemStack icon, int done, int total) {}

    private Progress() {}

    /** Whether the player has earned this advancement (false when the server doesn't know it). */
    public static boolean has(ServerPlayer player, ResourceLocation id) {
        if (player instanceof net.neoforged.neoforge.common.util.FakePlayer) return false;   // its progress is a blank that reads as done
        AdvancementHolder adv = player.server.getAdvancements().get(id);
        return adv != null && player.getAdvancements().getOrStartProgress(adv).isDone();
    }

    /**
     * Whether the player knows {@code key}: an old Lead flag ({@code fire}, {@code exile_core:fire}) mapped by a tab's
     * sidecar to its node, or an advancement id.
     */
    public static boolean knows(ServerPlayer player, String key) {
        ResourceLocation adv = ProgressTabs.INSTANCE.flag(key);
        if (adv == null) adv = ResourceLocation.tryParse(key);
        return adv != null && has(player, adv);
    }

    /**
     * The next node the player might work on, in their current act's tab: an unearned, shown node whose parent is
     * earned. A required node beats an optional one, one whose earlier steps ({@code after}) are all earned beats one
     * still waiting on them, then the furthest along wins; ties go to tab order. Hidden nodes are stumbled on, never
     * named. Empty when the act's tab is done.
     */
    public static Optional<Next> next(ServerPlayer player) {
        int act = Acts.of(player);
        ProgressTabs.Tab tab = null;
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) if (t.act() == act) tab = t;
        if (tab == null) return Optional.empty();
        Next best = null;
        double bestScore = -1;
        for (ResourceLocation id : tab.nodes()) {
            AdvancementHolder adv = player.server.getAdvancements().get(id);
            if (adv == null) continue;
            DisplayInfo display = adv.value().display().orElse(null);
            AdvancementProgress p = player.getAdvancements().getOrStartProgress(adv);
            if (display == null || display.isHidden() || p.isDone()) continue;
            ResourceLocation parent = adv.value().parent().orElse(null);
            if (parent != null && !has(player, parent)) continue;
            // gen.py names a node's earlier-step criteria `after` or `after:<id>`: they say whether it is ready, and
            // aren't progress (every node has one for its parent, so counting them favours nodes with few steps)
            int done = own(p.getCompletedCriteria()), total = done + own(p.getRemainingCriteria());
            boolean ready = true;
            for (String c : p.getRemainingCriteria()) if (c.startsWith("after")) ready = false;
            double score = (tab.required().contains(id) ? 4 : 0) + (ready ? 2 : 0)
                    + (total == 0 ? 0 : 0.99 * done / total);
            if (score > bestScore) {
                bestScore = score;
                best = new Next(id, display.getTitle(), display.getDescription(), display.getIcon(), done, total);
            }
        }
        return Optional.ofNullable(best);
    }

    /** The tab a node belongs to, or null. */
    @Nullable
    public static ProgressTabs.Tab tabOf(ResourceLocation node) { return ProgressTabs.INSTANCE.byNode(node); }

    /** How many of these criteria are the node's own steps, not its {@code after}. */
    private static int own(Iterable<String> it) {
        int n = 0;
        for (String c : it) if (!c.startsWith("after")) n++;
        return n;
    }
}
