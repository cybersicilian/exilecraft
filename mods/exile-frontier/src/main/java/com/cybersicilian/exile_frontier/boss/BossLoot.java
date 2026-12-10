package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.combat.FightArchetype;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParam;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.minecraft.world.level.storage.loot.providers.number.LootNumberProviderType;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A boss's loot by kill (docs/bosses/*.md § Drops, "First kill" and "Repeat" columns; #2730), for any boss's loot
 * table:
 * <ul>
 *   <li>{@code {"condition": "exile_frontier:first_kill", "flag": "boss/ooze_regent"}} holds while the world has not
 *       yet set the boss's flag ({@link FoundryData}). A boss sets its flag after {@code super.die}, so its own loot
 *       still reads the kill as the first; invert it for the repeat pools.</li>
 *   <li>{@code {"type": "exile_frontier:fighters", "radius": 32}}, a number: the players in the fight, at least one.
 *       A boss that knows its fight ({@link Fight}) counts it; any other counts players within {@code radius}. As a
 *       pool's rolls it gives one roll per player ("1 per player", "25% per player" with a {@code random_chance}).</li>
 *   <li>{@code {"condition": "exile_frontier:dissonant"}} holds while the world is in Dissonant ({@link Resonance}), for
 *       a boss's Dissonant-only drop (#2732).</li>
 *   <li>{@code {"type": "exile_frontier:trained_fighters", "archetype": "melee", "radius": 48}}, a number: the players
 *       within {@code radius} whose most-trained archetype ({@link FightArchetype}) is {@code archetype}, none at
 *       least. As a trophy pool's rolls it gives the boss's trophy part to each fighter it is for (#2984); the others
 *       take its material and core from the other pools. A {@code random_chance} on the entry makes it "10% per
 *       fighter" for the repeat kills.</li>
 * </ul>
 */
public final class BossLoot {
    /** A boss that knows who is in its fight (an arena measured from its centre, not from where it stands). */
    public interface Fight {
        int fighters();
    }

    /** Players counted when the dying entity is not a {@link Fight}. */
    private static final double RADIUS = 32.0;

    private static final DeferredRegister<LootItemConditionType> CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ExileFrontier.MOD_ID);
    private static final DeferredRegister<LootNumberProviderType> NUMBERS =
            DeferredRegister.create(Registries.LOOT_NUMBER_PROVIDER_TYPE, ExileFrontier.MOD_ID);
    private static final Supplier<LootItemConditionType> FIRST_KILL =
            CONDITIONS.register("first_kill", () -> new LootItemConditionType(FirstKill.CODEC));
    private static final Supplier<LootItemConditionType> DISSONANT =
            CONDITIONS.register("dissonant", () -> new LootItemConditionType(Dissonant.CODEC));
    private static final Supplier<LootNumberProviderType> FIGHTERS =
            NUMBERS.register("fighters", () -> new LootNumberProviderType(Fighters.CODEC));
    private static final Supplier<LootNumberProviderType> TRAINED =
            NUMBERS.register("trained_fighters", () -> new LootNumberProviderType(TrainedFighters.CODEC));
    /** How far from the dying boss a fighter counts for its trophy: a big arena's far wall. */
    private static final double TROPHY_RADIUS = 48.0;

    private BossLoot() {
    }

    public static void register(IEventBus bus) {
        CONDITIONS.register(bus);
        NUMBERS.register(bus);
    }

    /** True until the world records the boss's {@code flag}: the kill being looted is the world's first. */
    public record FirstKill(String flag) implements LootItemCondition {
        static final MapCodec<FirstKill> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("flag").forGetter(FirstKill::flag)).apply(i, FirstKill::new));

        @Override
        public LootItemConditionType getType() {
            return FIRST_KILL.get();
        }

        @Override
        public boolean test(LootContext context) {
            MinecraftServer server = context.getLevel().getServer();
            return !FoundryData.get(server).hasFlag(flag);
        }
    }

    /** True while the world is in Dissonant. */
    public record Dissonant() implements LootItemCondition {
        static final MapCodec<Dissonant> CODEC = MapCodec.unit(Dissonant::new);

        @Override
        public LootItemConditionType getType() {
            return DISSONANT.get();
        }

        @Override
        public boolean test(LootContext context) {
            return Resonance.dissonant(context.getLevel().getServer());
        }
    }

    /** The players in the dying boss's fight, at least one. */
    public record Fighters(double radius) implements NumberProvider {
        static final MapCodec<Fighters> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.DOUBLE.optionalFieldOf("radius", RADIUS).forGetter(Fighters::radius)).apply(i, Fighters::new));

        @Override
        public LootNumberProviderType getType() {
            return FIGHTERS.get();
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return Set.of(LootContextParams.THIS_ENTITY);
        }

        @Override
        public float getFloat(LootContext context) {
            Entity boss = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            if (boss == null) return 1.0F;
            if (boss instanceof Fight fight) return Math.max(1, fight.fighters());
            double r2 = radius * radius;
            long near = context.getLevel().players().stream()
                    .filter(p -> !p.isSpectator() && p.distanceToSqr(boss) <= r2).count();
            return Math.max(1, near);
        }
    }

    /** The players near the dying boss whose most-trained archetype is {@code archetype}; may be none. */
    public record TrainedFighters(String archetype, double radius) implements NumberProvider {
        static final MapCodec<TrainedFighters> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("archetype").forGetter(TrainedFighters::archetype),
                Codec.DOUBLE.optionalFieldOf("radius", TROPHY_RADIUS).forGetter(TrainedFighters::radius))
                .apply(i, TrainedFighters::new));

        @Override
        public LootNumberProviderType getType() {
            return TRAINED.get();
        }

        @Override
        public Set<LootContextParam<?>> getReferencedContextParams() {
            return Set.of(LootContextParams.THIS_ENTITY);
        }

        @Override
        public float getFloat(LootContext context) {
            Entity boss = context.getParamOrNull(LootContextParams.THIS_ENTITY);
            FightArchetype wanted = FightArchetype.byId(archetype).orElse(null);
            if (boss == null || wanted == null) return 0.0F;
            double r2 = radius * radius;
            int n = 0;
            for (ServerPlayer p : context.getLevel().players()) {
                if (p.isSpectator() || p instanceof FakePlayer || p.distanceToSqr(boss) > r2) continue;
                var progress = ExileXp.of(p).progress();
                if (wanted.mostTrainedBy(progress::xp)) n++;
            }
            return n;
        }
    }
}
