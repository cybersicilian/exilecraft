package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Clips;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Grip;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Rung;
import com.cybersicilian.exile_frontier.boss.BossFinisher.Spec;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Every built boss's finisher ({@code docs/bosses/finishers.md}), by its entity type's path. A boss whose fight lands
 * gets its row here and a {@code finisher().free()} where its verb lands. Each uses its fight's own clips until it has
 * bespoke finisher clips; the clip names are its "action" controller's.
 */
final class BossFinishers {
    private BossFinishers() {
    }

    private static final Map<String, Spec> BY_TYPE = Map.of(
            // Rung Out: it sinks over them and they hang in its hoop under the bells; any bell knocked off lets go.
            "tolling_ring", new Spec("tolling_ring", Rung.EARLY, 3.5, 0.0, Grip.at(0.0, -1.5),
                    new Clips(null, "toll", 20, "toll", 20, null),
                    IntStream.range(0, 8).mapToObj(TollingRingEntity::bell).toList(),
                    (level, at) -> {
                        level.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y + 0.5, at.z, 1, 0, 0, 0, 0);
                        sound(level, at, SoundEvents.BELL_BLOCK, 5.0F, 0.4F);
                    }),
            // Cast in Place: the tongs clap shut on them and it pours; a quench or the left tongs broken lets go.
            "foundry_keeper", new Spec("foundry_keeper", Rung.EARLY, 1.6, 2.7,
                    Grip.bone("left_tongs", "tong_clap", FoundryKeeperEntity.CLAP_IMPACT, 2.2, 2.0),
                    new Clips(null, "tong_clap", FoundryKeeperEntity.CLAP_IMPACT, "pour", 24, "quenched"),
                    List.of("left_tongs"),
                    (level, at) -> {
                        level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 14, 0.4, 0.6, 0.4, 0.0);
                        level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 30, 0.4, 0.8, 0.4, 0.04);
                        sound(level, at, SoundEvents.LAVA_EXTINGUISH, 2.0F, 0.6F);
                    }),
            // Hammered: pinned before its roaring chest door, then the maul; choking a flue or the maul broken lets go.
            "slag_regent", new Spec("slag_regent", Rung.MID, 1.8, 2.2, Grip.at(1.7, 1.4),
                    new Clips("stoke_call", null, 0, "maul_slam", SlagRegentEntity.SLAM_IMPACT, null),
                    List.of("maul"),
                    (level, at) -> {
                        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MAGMA_BLOCK.defaultBlockState()),
                                at.x, at.y, at.z, 40, 0.8, 0.4, 0.8, 0.15);
                        sound(level, at, SoundEvents.ANVIL_LAND, 2.0F, 0.5F);
                        sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
                    }),
            // Apogee: a gust lifts them into the eye over its rings and the storm glass calls the bolt; shatter the glass.
            "gale_orrery", new Spec("gale_orrery", Rung.MID, 4.0, 0.0, Grip.at(0.0, 4.5),
                    new Clips("gust_windup", "gust", 3, "lightning_call", GaleOrreryEntity.STRIKE_TELEGRAPH_TICKS, null),
                    List.of("glass"),
                    (level, at) -> {
                        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                        if (bolt != null) {
                            bolt.moveTo(at.x, at.y, at.z);
                            bolt.setVisualOnly(true);
                            level.addFreshEntity(bolt);
                        }
                        sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 3.0F, 0.8F);
                    }));

    static @Nullable Spec of(EntityType<?> type) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return ExileFrontier.MOD_ID.equals(id.getNamespace()) ? BY_TYPE.get(id.getPath()) : null;
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
