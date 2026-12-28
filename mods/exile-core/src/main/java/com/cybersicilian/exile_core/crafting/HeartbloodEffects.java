package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Animate the channel in world space, independently of the panel. No spawned entities or delayed tasks. */
final class HeartbloodEffects {
    private HeartbloodEffects() {}

    static void channel(ServerLevel level, BlockPos pos, Action action, int tick, int duration) {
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
        if (action == Action.STORM_SIGHT) {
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
