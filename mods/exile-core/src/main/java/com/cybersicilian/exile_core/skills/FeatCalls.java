package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.tags.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;
import static com.cybersicilian.exile_core.skills.FeatKit.*;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

public final class FeatCalls {
    public static boolean steady(ServerPlayer p) {
        return feat(p, "brave_whistle") && active(p, "brave");
    }
    static void init() {
        NeoForge.EVENT_BUS.addListener(FeatCalls::hear);
        ServerPerkTicks.add(e -> tick((ServerPlayer) e.getEntity()));
        act("smoke_breath", "Blow a smoke ring.", c -> true, c -> {
            if (!ready(c.p, "smokeScreen", 600)) return false;
            for (Mob mob : near(c.p, Mob.class, 6))
                if (mob.getTarget() == c.p && mob.hasLineOfSight(c.p)) {
                    fx(mob, MobEffects.MOVEMENT_SLOWDOWN, 100);
                    mob.setTarget(null);
                }
            pin(c.p, "ringSmoke", BlockPos.containing(c.p.getEyePosition().add(c.p.getLookAngle().scale(2))));
            return c.buff("smokeRing", 1200);
        });
        act("piercing_whistle", "Whistle across the valley.", c -> true, c -> {
            if (!ready(c.p, "loud", 200))
                return false;
            c.l.playSound(
                    null, c.p.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 6.5f, 2);
            return true;
        });
        act("mimic", "Repeat an animal call.", c -> c.data.contains("call"), c -> {
            var id = net.minecraft.resources.ResourceLocation.tryParse(c.data.getString("call"));
            if (id == null || !BuiltInRegistries.SOUND_EVENT.containsKey(id))
                return false;
            sound(c.p, BuiltInRegistries.SOUND_EVENT.get(id), 1);
            for (Mob m : near(c.p, Mob.class, 18))
                if (kind(m).equals(c.data.getString("caller")) && wild(m))
                    m.getNavigation().moveTo(c.p, 1.1);
            return true;
        });
        act("throw_voice", "Throw your voice where you look.", c -> true, c -> {
            var b = look(c.p, 36);
            c.l.playSound(null, b, SoundEvents.VILLAGER_AMBIENT, SoundSource.PLAYERS, 1, 1);
            for (Mob m : c.l.getEntitiesOfClass(Mob.class, new AABB(b).inflate(9)))
                m.getLookControl().setLookAt(b.getX(), b.getY(), b.getZ());
            return true;
        });
        act("bell_voice", "Ring nearby bells.", c -> true, c -> {
            sound(c.p, SoundEvents.RAVAGER_ROAR, 1.4f);
            return ring(c.p);
        });
        act("glass_voice", "Crack a pane or an empty bottle.",
                c -> c.h.is(Items.GLASS_BOTTLE) || c.edit() && c.at(".*glass_pane"), c -> {
                    if (!ready(c.p, "shatter", 300)) return false;
                    if (c.h.is(Items.GLASS_BOTTLE))
                        c.h.shrink(1);
                    else if (!c.p.gameMode.destroyBlock(c.b)) return false;
                    for (Mob m : near(c.p, Mob.class, 8))
                        if (m.getTarget() == c.p && m.hasLineOfSight(c.p)) fx(m, MobEffects.WEAKNESS, 160);
                    sound(c.p, SoundEvents.GLASS_BREAK, 1.5f);
                    return true;
                });
        act("rain_voice", "Sing under open rain.", c -> c.l.isRainingAt(c.p.blockPosition()), c -> {
            if (!ready(c.p, "rainSong", 2400))
                return false;
            pin(c.p, "rainSongPlace", c.p.blockPosition());
            return c.buff("downpour", 600);
        });
        act("stage_whisper", "Hold named paper and aim at a friend.",
                c -> c.h.is(Items.PAPER) && c.h.has(DataComponents.CUSTOM_NAME), c -> {
                    ServerPlayer q = null;
                    double best = .997;
                    for (ServerPlayer other : c.l.players())
                        if (other != c.p && Fellows.sameParty(c.p, other) && !other.isSpectator()) {
                            double dot = other.getEyePosition()
                                                 .subtract(c.p.getEyePosition())
                                                 .normalize()
                                                 .dot(c.p.getLookAngle());
                            if (dot > best) {
                                q = other;
                                best = dot;
                            }
                        }
                    if (q == null)
                        return false;
                    tell(q, q, label(c.p) + " · " + label(c.h));
                    return true;
                });
        act("parrot_tongue", "Ask a parrot what it heard.",
                c
                -> c.mob instanceof Parrot && state(c.mob).contains("heard"),
                c -> c.say(state(c.mob).getString("heard")));
        act("brave_whistle", "Whistle in the dark.", c -> dark(c.p), c -> {
            sound(c.p, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.4f);
            return c.buff("brave", 1200);
        });
    }
    /** The pack's animated Nautilus chime uses its registered sound in animateTick.
     * Decorative chimes without a sound borrow its voice, or a resonant vanilla chime. */
    static boolean ring(ServerPlayer p) {
        if (!feat(p, "bell_voice")) return false;
        var level = p.serverLevel();
        boolean rang = false;
        for (BlockPos b : BlockSense.near(level, p.blockPosition(), 10, s -> s.getBlock() instanceof BellBlock
                || name(s).contains("wind_chime") || name(s).contains("windchime"), 32)) {
            if (!allowed(p, b)) continue;
            if (level.getBlockState(b).getBlock() instanceof BellBlock bell) {
                rang |= bell.attemptToRing(p, level, b, p.getDirection());
            } else {
                var sounds = BuiltInRegistries.SOUND_EVENT;
                var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(b).getBlock());
                var tone = sounds.getOptional(id).or(() -> sounds.getOptional(
                        net.minecraft.resources.ResourceLocation.parse("dustydecorations:nautilus_wind_chime")))
                        .orElse(SoundEvents.AMETHYST_BLOCK_CHIME);
                level.playSound(null, b, tone, SoundSource.BLOCKS, .5f, .5f + level.random.nextFloat());
                level.gameEvent(p, net.minecraft.world.level.gameevent.GameEvent.BLOCK_ACTIVATE, b);
                rang = true;
            }
        }
        return rang;
    }

    static void hear(PlayLevelSoundEvent.AtEntity e) {
        if (!(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof Animal a) || e.getSound() == null)
            return;
        var key = BuiltInRegistries.SOUND_EVENT.getKey(e.getSound().value());
        if (key == null || !key.getPath().contains("ambient"))
            return;
        for (ServerPlayer p : l.players())
            if (p.distanceTo(a) < 16 && feat(p, "mimic")) {
                state(p).putString("call", key.toString());
                state(p).putString("caller", kind(a));
            }
    }
    static void tick(ServerPlayer p) {
        if (p.tickCount % 10 != 0)
            return;
        if (active(p, "smokeRing")) {
            BlockPos b = pin(p, "ringSmoke");
            if (close(p, b, 64))
                for (int i = 0; i < 18; i++)
                    p.serverLevel().sendParticles(ParticleTypes.SMOKE, b.getX() + .5 + Math.sin(i * .349),
                            b.getY() + .5, b.getZ() + .5 + Math.cos(i * .349), 1, 0, 0, 0, 0);
        }
        if (active(p, "downpour")) {
            var at = pin(p, "rainSongPlace");
            ServerLevel level = p.serverLevel();
            if (at != null && level.hasChunkAt(at) && level.isRainingAt(at)) {
                Cue.motes(level, at.getCenter().add(0, 4, 0), ParticleTypes.RAIN, 80, 4);
                // Increase the actual precipitation tick rate only on rain-exposed columns in the song.
                for (int i = 0; i < 8; i++) {
                    BlockPos column = at.offset(level.random.nextInt(9) - 4, 0, level.random.nextInt(9) - 4);
                    if (!level.hasChunkAt(column)) continue;
                    var top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, column);
                    if (!level.isRainingAt(top)) continue;
                    var b = top.below();
                    var state = level.getBlockState(b);
                    state.getBlock().handlePrecipitation(state, level, b, net.minecraft.world.level.biome.Biome.Precipitation.RAIN);
                }
            }
        }
        if (active(p, "brave") && dark(p)) {
            p.removeEffect(MobEffects.DARKNESS);
            p.removeEffect(MobEffects.WEAKNESS);
        }
    }
}
