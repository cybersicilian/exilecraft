package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Animate the channel in world space, independently of the panel. No spawned entities or delayed tasks. */
final class HeartbloodEffects {
    static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, "exile_core");
    private static final Supplier<SoundEvent> POUR = SOUNDS.register("ritual.chalice", SoundEvent::createVariableRangeEvent);
    private static final Supplier<SoundEvent> PULSE = SOUNDS.register("ritual.tempest_pulse", SoundEvent::createVariableRangeEvent);
    private static final Supplier<SoundEvent> BREAK = SOUNDS.register("ritual.tempest_release", SoundEvent::createVariableRangeEvent);

    private HeartbloodEffects() {}

    /** One cue per transfer, including pipes that deliver several measures in one tick. */
    static void poured(FormedMachine m, int added, int partialIndex, float previous) {
        if (added == 0 || !(m.level() instanceof ServerLevel level)) return;
        int first = Integer.numberOfTrailingZeros(added);
        for (int i=0; i<4; i++) if ((added & 1<<i)!=0) {
            long end = level.getGameTime() + CairnMotion.POUR_TICKS;
            m.data().putLong("pour_until_"+i, end);
            m.data().putFloat("pour_from_"+i, i==partialIndex ? previous : 0);
        }
        Vec3 at = Vec3.atCenterOf(HeartbloodCircle.cupPos(m,first)).add(0,.25,0);
        Cue.burst(level,at,POUR.get(),.68f,1f,ParticleTypes.CRIMSON_SPORE,14);
    }

    static void channel(ServerLevel level, BlockPos pos, Action action, int tick, int duration) {
        if (action == Action.TEMPEST) {
            int beat = CairnMotion.beat(tick,duration);
            if (beat>=0) level.playSound(null,pos,PULSE.get(),SoundSource.BLOCKS,
                    .32f+.026f*beat,.6f+(beat+1)/12f);
            return;
        }
        double phase = (double)tick/duration;
        boolean storm = action == Action.STORM_SIGHT;
        if (tick%10 == 0) {
            level.playSound(null,pos,storm ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_BLOCK_HIT,
                    SoundSource.BLOCKS,.5f,(float)(.6+phase));
        }
    }

    static ParticleOptions mote(Action action) {
        if (action.star()) return ParticleTypes.END_ROD;
        return switch (action) {
            case FROST_THORN -> ParticleTypes.SNOWFLAKE;
            case GALE_NAIL -> ParticleTypes.CLOUD;
            case BELL_BRAND -> ParticleTypes.GLOW;
            case FORKED_SKY -> ParticleTypes.ELECTRIC_SPARK;
            case RED_BRIAR -> ParticleTypes.CRIMSON_SPORE;
            case OWL_EYE -> ParticleTypes.ENCHANT;
            case DEEP_PICK -> ParticleTypes.WAX_ON;
            case HOLLOW_BELL -> ParticleTypes.SOUL;
            case RALLY -> ParticleTypes.TOTEM_OF_UNDYING;
            case WHITE_ASH -> ParticleTypes.WHITE_ASH;
            case BATTLE -> ParticleTypes.CRIT;
            case PEACE -> ParticleTypes.CHERRY_LEAVES;
            case WOLF_CALL -> ParticleTypes.SOUL_FIRE_FLAME;
            case IRON_OATH -> ParticleTypes.WAX_ON;
            case SOUL_STITCH -> ParticleTypes.SOUL;
            case TEMPEST -> ParticleTypes.ELECTRIC_SPARK;
            case SUNBREAK -> ParticleTypes.END_ROD;
            case RAIN_SONG -> ParticleTypes.FALLING_WATER;
            case WINDSTEP -> ParticleTypes.CLOUD;
            case RIME_BIND -> ParticleTypes.SNOWFLAKE;
            case TIDE_LUNG -> ParticleTypes.FALLING_WATER;
            case BLOOM -> ParticleTypes.CHERRY_LEAVES;
            case CINDER_SKIN -> ParticleTypes.FLAME;
            case NIGHT_VEIL -> ParticleTypes.REVERSE_PORTAL;
            case HEART_WARD -> ParticleTypes.CRIMSON_SPORE;
            default -> throw new IllegalArgumentException("Missing particle for " + action);
        };
    }

    static void release(ServerPlayer player, BlockPos pos, Action action) {
        var level = player.serverLevel();
        Vec3 origin = Vec3.atCenterOf(pos).add(0,.55,0);
        if (action == Action.TEMPEST) {
            Cue.burst(level,origin,BREAK.get(),.95f,1f,mote(action),24);
        } else if (action == Action.STORM_SIGHT) {
            Cue.burst(level,origin,SoundEvents.TRIDENT_THUNDER.value(),.45f,1.55f,ParticleTypes.ELECTRIC_SPARK,22);
            for (int i=0; i<32; i++) {
                double a = i*Math.PI/16;
                // A count of zero sends one directional particle, preserving its outward velocity.
                level.sendParticles(ParticleTypes.END_ROD,origin.x,origin.y,origin.z,0,Math.cos(a),0,Math.sin(a),.43);
            }
        } else if (action != Action.FEATHERFALL) {
            Cue.burst(level,action.star() || action.spawns() || action.ward() || action.aid() || action == Action.HOLLOW_BELL || action == Action.RIME_BIND || action.weather() ? origin : player.position().add(0,1,0),
                    SoundEvents.AMETHYST_BLOCK_RESONATE,.65f,1.1f,mote(action),24);
        } else {
            Cue.burst(level,origin,SoundEvents.ELYTRA_FLYING,.6f,1.5f,ParticleTypes.GUST,1);
            for (int i=0; i<14; i++) {
                double a = i*Math.PI/7;
                level.sendParticles(ParticleTypes.CLOUD,player.getX()+.55*Math.cos(a),player.getY(),
                        player.getZ()+.55*Math.sin(a),0,0,1,0,.16);
            }
        }
    }
}
