package com.cybersicilian.exile_core.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;

/**
 * One trigger shape for every progression criterion that names something by the match grammar ({@link Match}) and
 * may need a count: {@code {"trigger": "place", "match": "exile_core:pit_kiln", "count": 2}}. Each registered
 * trigger ({@link ProgressTriggers}) reads the fields it uses: {@code hint} all three, {@code holding}/{@code slain}
 * match and count, {@code skill} {@code skill} as trigger and {@code level} as count, {@code where} {@code biome} or
 * {@code dimension}.
 *
 * <p>Two ways to be met. A <em>state</em> trigger ({@link #read}) asks the world how much the player has now (items
 * carried, a skill's level). An <em>event</em> trigger ({@link #event}) adds one event's amount to the player's tally
 * for that trigger and match, shared by every criterion that counts the same thing, and is met at {@code count}.
 */
public final class MatchTrigger extends SimpleCriterionTrigger<MatchTrigger.Instance> {
    public record Instance(Optional<ContextAwarePredicate> player, String trigger, String match, int count,
                           String biome, String dimension, String tally) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.optionalFieldOf("trigger", "").forGetter(Instance::trigger),
                Codec.STRING.optionalFieldOf("match", "").forGetter(Instance::match),
                Codec.INT.optionalFieldOf("count", 1).forGetter(Instance::count),
                Codec.STRING.optionalFieldOf("biome", "").forGetter(Instance::biome),
                Codec.STRING.optionalFieldOf("dimension", "").forGetter(Instance::dimension),
                Codec.STRING.optionalFieldOf("tally", "").forGetter(Instance::tally)
        ).apply(i, Instance::new));

        /** {@code skill} criteria write {@code skill}/{@code level}; they read as trigger/count. */
        public static final Codec<Instance> SKILL_CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                Codec.STRING.fieldOf("skill").forGetter(Instance::trigger),
                Codec.INT.optionalFieldOf("level", 1).forGetter(Instance::count)
        ).apply(i, (p, s, l) -> new Instance(p, s, "", l, "", "", "")));
    }

    private final String name;
    private final Codec<Instance> codec;

    MatchTrigger(String name, Codec<Instance> codec) {
        this.name = name;
        this.codec = codec;
    }

    @Override
    public Codec<Instance> codec() { return codec; }

    /** A state reading: met when {@code amount} of the instance is at least its count. */
    public void read(ServerPlayer player, ToIntFunction<Instance> amount) {
        trigger(player, inst -> amount.applyAsInt(inst) >= inst.count());
    }

    /**
     * An event of {@code trigger} whose subject passes {@code subject} (tested per match alternative), worth
     * {@code amount}. Each distinct tally is bumped once per event however many criteria share it.
     */
    public void event(ServerPlayer player, String trigger, java.util.function.Predicate<String> subject, int amount) {
        Set<String> bumped = new HashSet<>();
        Tallies tallies = player.getData(ProgressTriggers.TALLIES);
        boolean[] dirty = {false};
        trigger(player, inst -> {
            if (!inst.trigger().equals(trigger) || !Match.any(inst.match(), subject)) return false;
            if (inst.count() <= 1) return amount >= 1;
            // A broadened match can keep the original key so half-finished counts survive the upgrade.
            String key = name + "|" + trigger + "|" + (inst.tally().isEmpty() ? inst.match() : inst.tally());
            int n = bumped.add(key) ? tallies.add(key, amount) : tallies.get(key);
            dirty[0] = true;
            return n >= inst.count();
        });
        if (dirty[0]) player.setData(ProgressTriggers.TALLIES, tallies);
    }
}
