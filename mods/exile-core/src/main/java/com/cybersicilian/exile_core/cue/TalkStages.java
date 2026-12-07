package com.cybersicilian.exile_core.cue;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * The one way a spoken line is dressed before a player hears it (#2490 M5). Every line said in a talk box passes
 * through {@link Talk#open}, which runs these stages in a fixed order: the situation first (what to say), then the
 * speaker's voice (#2278: temperament, idioms), then register (how they speak to this listener, by regard; #2180), then
 * tongue last (a foreign or half-heard line, #2277, {@code tongue/Hearing}). Topic providers (Commons
 * {@code TownTopics}) choose what is said; stages only dress it, so a new voice or dialect is a stage, never a second
 * talk system. Without stages a line is said as written.
 */
public final class TalkStages {
    /** Where a stage runs; lower first. */
    public enum Order { SITUATION, VOICE, REGISTER, TONGUE }

    /** One step of dressing a line. */
    @FunctionalInterface
    public interface Stage {
        Component dress(ServerPlayer listener, Entity speaker, Component line);
    }

    private record Entry(Order order, Stage stage) {}

    private static final List<Entry> STAGES = new CopyOnWriteArrayList<>();

    private TalkStages() {}

    public static void register(Order order, Stage stage) {
        List<Entry> next = new ArrayList<>(STAGES);
        next.add(new Entry(order, stage));
        next.sort(Comparator.comparing(Entry::order));
        STAGES.clear();
        STAGES.addAll(next);
    }

    /** {@code line} as {@code listener} hears it from {@code speaker}. */
    public static Component compose(ServerPlayer listener, Entity speaker, Component line) {
        for (Entry e : STAGES) line = e.stage().dress(listener, speaker, line);
        return line;
    }
}
