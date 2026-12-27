package com.cybersicilian.exile_core.cue;

import com.cybersicilian.exile_core.character.Characters;
import java.lang.ref.WeakReference;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/**
 * One-use answers bound to a visible talk box. The client gets an opaque button id, never an item, price or
 * quantity to send back as authority. Server thread only. Values must not retain the player or the world.
 * A successful lookup consumes the page. The caller still checks the goods and the world at the instant of use.
 */
public final class TalkOffers<T> {
    private static final String PREFIX = "quote/";
    private static final Map<ServerPlayer, Set<String>> VISIBLE = new WeakHashMap<>();
    private record Entry<T>(WeakReference<Entity> speaker, UUID character, long issued, T value) {}

    private final Map<ServerPlayer, LinkedHashMap<String, Entry<T>>> entries = new WeakHashMap<>();
    private final String prefix;
    private final int lifetime;

    public TalkOffers(String name, int ticks) {
        if (ticks < 1 || name.isBlank() || name.contains("/")) throw new IllegalArgumentException(name);
        prefix = PREFIX + name + "/";
        lifetime = ticks;
    }

    static void shown(ServerPlayer player, List<Talk.Option> shown) {
        Set<String> ids = shown.stream().map(Talk.Option::id).filter(id -> id.startsWith(PREFIX))
                .collect(Collectors.toUnmodifiableSet());
        if (ids.isEmpty()) VISIBLE.remove(player);
        else VISIBLE.put(player, ids);
    }

    static boolean selected(ServerPlayer player, String option) {
        if (!option.startsWith(PREFIX)) {
            VISIBLE.remove(player);
            return true;
        }
        // Claim only the selected answer before resolving the entity or any competing talk owner.
        // A delayed packet from another page cannot close the current one.
        if (!VISIBLE.getOrDefault(player, Set.of()).contains(option)) return false;
        VISIBLE.put(player, Set.of(option));
        return true;
    }

    static void finished(ServerPlayer player, String option) {
        // The speaker may have opened another page while handling the selection.
        if (VISIBLE.getOrDefault(player, Set.of()).contains(option)) VISIBLE.remove(player);
    }

    public boolean displayed(ServerPlayer player, String id) {
        return handles(id) && VISIBLE.getOrDefault(player, Set.of()).contains(id);
    }

    public boolean handles(String id) { return id.startsWith(prefix); }

    public Talk.Option issue(ServerPlayer player, Entity speaker, T value, Component label, List<ItemStack> icons) {
        var book = entries.computeIfAbsent(player, ignored -> new LinkedHashMap<>());
        // A talker may prepare buttons that do not fit in the final box. Never let those accumulate.
        while (book.size() >= Talk.MAX_OPTIONS * 2) book.remove(book.keySet().iterator().next());
        String id = prefix + UUID.randomUUID();
        book.put(id, new Entry<>(new WeakReference<Entity>(speaker), Characters.id(player), player.level().getGameTime(), value));
        return new Talk.Option(id, label, icons);
    }

    public Optional<T> take(ServerPlayer player, Entity speaker, String id) {
        if (!player.server.isSameThread() || !displayed(player, id)) return Optional.empty();
        VISIBLE.remove(player);
        var book = entries.remove(player);
        if (book == null) return Optional.empty();
        var quote = book.get(id);
        if (quote == null || quote.speaker().get() != speaker || !quote.character().equals(Characters.id(player))
                || !player.isAlive() || player.isSpectator() || !speaker.isAlive() || speaker.level() != player.level()
                || player.distanceToSqr(speaker) > Talk.REACH * Talk.REACH) return Optional.empty();
        long now = player.level().getGameTime();
        if (now < quote.issued() || now - quote.issued() >= lifetime) return Optional.empty();
        return Optional.of(quote.value());
    }
}
