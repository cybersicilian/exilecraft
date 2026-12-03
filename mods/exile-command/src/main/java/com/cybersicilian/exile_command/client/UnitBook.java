package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.net.UnitState;
import com.cybersicilian.exile_command.role.RoleKind;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * What the server last told this client's view: each unit's role, task, health and order, the town line, the
 * town's squads, and the units under attack. Cleared whenever the view opens or closes, so nothing lingers into first person.
 */
public final class UnitBook {
    /** An alert shows this long. */
    static final long ALERT_MS = 4000;
    /** At most one alert sound this often, however many units are hurt. */
    private static final long SOUND_MS = 1500;

    /** A role the commander just set shows at once, and over syncs that predate it, for at most this long. */
    static final long PENDING_MS = 2000;

    private static final Map<Integer, UnitState> STATES = new HashMap<>();
    /** Roles set from this view that the server hasn't confirmed yet, with when each stops overriding. */
    private static final Map<Integer, Pending> PENDING = new HashMap<>();
    private static final Map<Integer, Long> ALERTS = new LinkedHashMap<>();
    private static int repairs, planned;
    private static Map<ResourceLocation, Integer> lacking = Map.of();
    /** The plannable blocks the stores near the post hold, most first: the plan table's palette. */
    private static Map<ResourceLocation, Integer> palette = Map.of();
    /** The planned spots round the post, for the view's outlines. */
    private static List<BlockPos> spots = List.of();
    /** The town's squads, by number (#1049). */
    private static List<SquadView> squads = List.of();
    private static long lastSound;
    /** The town's alarm, rally point, weak points and prep list (#1908, #1922). */
    private static DefenceView defence = DefenceView.NONE;

    private UnitBook() {
    }

    public static void units(CommandNetwork.Units msg) {
        if (!TacticalView.active) return;
        STATES.clear();
        long now = Util.getMillis();
        PENDING.values().removeIf(p -> p.until < now);
        for (UnitState s : msg.units()) {
            Pending p = PENDING.get(s.id());
            if (p != null && p.role == s.role()) PENDING.remove(s.id());
            STATES.put(s.id(), p == null || p.role == s.role() ? s : s.withRole(p.role));
        }
    }

    /** The commander set these units' role: the roster shows it now, and the server's sync confirms it (#467). */
    static void roleSet(Iterable<Integer> ids, RoleKind role) {
        long until = Util.getMillis() + PENDING_MS;
        for (int id : ids) {
            PENDING.put(id, new Pending(role, until));
            STATES.computeIfPresent(id, (k, s) -> s.withRole(role));
        }
    }

    private record Pending(RoleKind role, long until) {
    }

    public static void town(CommandNetwork.Town msg) {
        if (!TacticalView.active) return;
        repairs = msg.repairs();
        planned = msg.planned();
        lacking = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(msg.lacking()));
        palette = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(msg.palette()));
    }

    public static void spots(CommandNetwork.PlanSpots msg) {
        if (!TacticalView.active) return;
        spots = msg.spots().stream().map(BlockPos::of).toList();
    }

    public static void squads(CommandNetwork.SquadList msg) {
        if (!TacticalView.active) return;
        squads = List.copyOf(msg.squads());
    }

    static List<SquadView> squads() {
        return squads;
    }

    static Optional<SquadView> squad(int number) {
        for (SquadView s : squads) if (s.number() == number) return Optional.of(s);
        return Optional.empty();
    }

    /** The squad a unit serves in, if any. */
    static Optional<SquadView> squadOf(UUID unit) {
        for (SquadView s : squads) if (s.has(unit)) return Optional.of(s);
        return Optional.empty();
    }

    /** The defence readout; a rising alarm sounds once for the commander. */
    public static void defence(DefenceView msg) {
        if (!TacticalView.active) return;
        if (msg.state().ordinal() > defence.state().ordinal()) {
            float pitch = msg.state() == com.cybersicilian.exile.rules.command.Alarm.State.BATTLE ? 0.5F : 0.7F;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), pitch, 0.6F));
        }
        defence = msg;
    }

    static DefenceView defence() {
        return defence;
    }

    public static void alert(CommandNetwork.Alert msg) {
        if (!TacticalView.active) return;
        long now = Util.getMillis();
        ALERTS.put(msg.unit(), now + ALERT_MS);
        if (now - lastSound > SOUND_MS) {
            lastSound = now;
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL.value(), 0.7F, 0.35F));
        }
    }

    static void clear() {
        STATES.clear();
        PENDING.clear();
        ALERTS.clear();
        repairs = 0;
        planned = 0;
        lacking = Map.of();
        palette = Map.of();
        spots = List.of();
        squads = List.of();
        defence = DefenceView.NONE;
    }

    static Optional<UnitState> state(int id) {
        return Optional.ofNullable(STATES.get(id));
    }

    /** Units under attack now, dropping alerts that have run out. */
    static Iterable<Integer> alerts() {
        long now = Util.getMillis();
        ALERTS.values().removeIf(until -> until < now);
        return ALERTS.keySet();
    }

    static int repairs() {
        return repairs;
    }

    static Map<ResourceLocation, Integer> lacking() {
        return lacking;
    }

    static int planned() {
        return planned;
    }

    static Map<ResourceLocation, Integer> palette() {
        return palette;
    }

    static List<BlockPos> spots() {
        return spots;
    }
}
