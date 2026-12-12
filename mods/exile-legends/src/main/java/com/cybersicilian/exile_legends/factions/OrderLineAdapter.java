package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.story.OrderBeats;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * In-game adapter for core-faction order lines (#2111, #3308): loads {@code legends/orders/*.json} via
 * {@link OrderBeats} and applies completed beats' rewards in the world — forwarding titled beats to
 * {@link CoreFactionHooks#title} and applying standing rewards and cross-faction ending shifts to
 * {@link CoreStandingData}.
 */
public final class OrderLineAdapter extends SimpleJsonResourceReloadListener {
    public static final OrderLineAdapter INSTANCE = new OrderLineAdapter();
    /** Standing moved by a beat's {@code standing_gain} / {@code standing_loss} reward. */
    public static final int STANDING_STEP = 10;
    private static final String DONE_KEY = "exile_legends.order_beats_done";
    /** Which ending a character chose at a beat with a choice, by the same id as {@link #DONE_KEY} (#3346). */
    private static final String ENDS_KEY = "exile_legends.order_beat_endings";

    private volatile Map<String, OrderBeats> byFaction = Map.of();

    private OrderLineAdapter() {
        super(new com.google.gson.Gson(), "legends/orders");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, OrderBeats> out = new LinkedHashMap<>();
        files.forEach((rl, json) -> {
            try {
                OrderBeats beats = OrderBeats.parse(json.toString());
                out.put(beats.faction(), beats);
            } catch (RuntimeException e) {
                ExileLegends.LOG.error("Order line {} skipped: {}", rl, e.getMessage());
            }
        });
        byFaction = Map.copyOf(out);
    }

    public Optional<OrderBeats> get(String faction) {
        return Optional.ofNullable(byFaction.get(faction));
    }

    public Collection<OrderBeats> all() {
        return byFaction.values();
    }

    /**
     * Completes an authored beat of {@code factionId}'s order line ({@code beatKey}, e.g. {@code "count"},
     * {@code "seal"}), with optional choice {@code endingKey} (e.g. {@code "swear"}, {@code "hold"}). Grants each
     * {@link OrderBeats.Gift.Kind#TITLE} via {@link CoreFactionHooks#title}, moves core standing for any standing
     * rewards or ending shifts, and records the beat done per character so it isn't awarded twice.
     */
    public static boolean completeBeat(ServerPlayer player, String factionId, String beatKey,
                                       @Nullable String endingKey) {
        Optional<OrderBeats> line = INSTANCE.get(factionId);
        if (line.isEmpty()) return false;
        Optional<OrderBeats.Spec> beat = line.get().beats().stream()
                .filter(b -> b.key().equals(beatKey)).findFirst();
        if (beat.isEmpty()) return false;
        String doneId = Characters.id(player) + "/" + factionId + ":" + beatKey;
        CompoundTag done = player.getPersistentData().getCompound(DONE_KEY);
        if (done.getBoolean(doneId)) return false;

        List<OrderBeats.Gift> gifts = new ArrayList<>(beat.get().rewards());
        Map<String, Integer> shifts = Map.of();
        if (endingKey != null && !endingKey.isEmpty()) {
            Optional<OrderBeats.End> chosen = beat.get().choice().stream()
                    .filter(e -> e.key().equals(endingKey)).findFirst();
            if (chosen.isEmpty()) return false;
            gifts.addAll(chosen.get().rewards());
            shifts = chosen.get().standing();
        }

        UUID cid = Characters.id(player);
        CoreStandingData data = CoreStandingData.get(player.server);
        for (OrderBeats.Gift g : gifts) {
            switch (g.kind()) {
                case TITLE -> g.rank().ifPresent(r -> CoreFactionHooks.title(player, factionId, r));
                case STANDING_GAIN -> {
                    if (OrderBeats.HOUSE.equals(g.of())) {
                        CoreFactions.INSTANCE.get(factionId).ifPresent(f -> data.move(cid, f, STANDING_STEP));
                    }
                }
                case STANDING_LOSS -> {
                    if (OrderBeats.HOUSE.equals(g.of())) {
                        CoreFactions.INSTANCE.get(factionId).ifPresent(f -> data.move(cid, f, -STANDING_STEP));
                    }
                }
                default -> { }
            }
        }
        shifts.forEach((otherFaction, delta) ->
                CoreFactions.INSTANCE.get(otherFaction).ifPresent(f -> data.move(cid, f, delta)));

        done.putBoolean(doneId, true);
        player.getPersistentData().put(DONE_KEY, done);
        if (endingKey != null && !endingKey.isEmpty()) {
            CompoundTag ends = player.getPersistentData().getCompound(ENDS_KEY);
            ends.putString(doneId, endingKey);
            player.getPersistentData().put(ENDS_KEY, ends);
        }
        return true;
    }

    /**
     * The ending this character chose at {@code factionId}'s beat {@code beatKey} (the Vigil's band-V {@code shot}:
     * {@code "charge"} or {@code "warn"}), if they completed it with one.
     */
    public static Optional<String> ending(ServerPlayer player, String factionId, String beatKey) {
        String doneId = Characters.id(player) + "/" + factionId + ":" + beatKey;
        CompoundTag ends = player.getPersistentData().getCompound(ENDS_KEY);
        return ends.contains(doneId) ? Optional.of(ends.getString(doneId)) : Optional.empty();
    }

    /**
     * Applies story-engine {@link Reward}s from a completed {@code Questline} beat for {@code factionId}: every
     * {@link Reward.Title} calls {@link CoreFactionHooks#title}. Returns true if any core rank rose.
     */
    public static boolean applyRewards(ServerPlayer player, String factionId, List<Reward> rewards) {
        boolean rose = false;
        UUID cid = Characters.id(player);
        CoreStandingData data = CoreStandingData.get(player.server);
        for (Reward r : rewards) {
            if (r instanceof Reward.Title t) {
                if (CoreFactionHooks.title(player, factionId, t.rank())) rose = true;
            } else if (r instanceof Reward.Standing s) {
                int delta = s.gained() ? STANDING_STEP : -STANDING_STEP;
                CoreFactions.INSTANCE.get(factionId).ifPresent(f -> data.move(cid, f, delta));
            }
        }
        return rose;
    }
}
