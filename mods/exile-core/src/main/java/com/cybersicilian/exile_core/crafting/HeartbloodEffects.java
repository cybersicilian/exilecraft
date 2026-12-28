package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.crafting.HeartbloodMessages.Action;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Animate the channel in world space, independently of the panel. No spawned entities or delayed tasks. */
final class HeartbloodEffects {
    private HeartbloodEffects() {}

    static void channel(ServerLevel level, BlockPos pos, Action action, int tick, int duration) {
        if ((tick & 1) != 0) return;
        Vec3 center = Vec3.atCenterOf(pos).add(0,.5,0);
        double phase = (double)tick/duration;
        boolean storm = action == Action.STORM_SIGHT;
        if (tick%10 == 0) {
            level.playSound(null,pos,storm ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.AMETHYST_BLOCK_HIT,
                    SoundSource.BLOCKS,.5f,(float)(.6+phase));
        }
        if (action.star()) return; // The synced cast drives its own sign on every nearby client.
        if (storm) {
            int corner = (tick/2)%4;
            Vec3 from = center.add(corner%2==0 ? -.92 : .92,-.18,corner<2 ? -.92 : .92);
            Vec3 to = center.add(0,phase*.9,0);
            Vec3 fork = from.lerp(to,.55).add(0,.14,0);
            for (int i=0; i<=8; i++) {
                Vec3 a = i<=4 ? from.lerp(fork,i/4.) : fork.lerp(to,(i-4)/4.);
                point(level,ParticleTypes.ELECTRIC_SPARK,a.add(level.random.nextGaussian()*.04,
                        level.random.nextGaussian()*.055,level.random.nextGaussian()*.04));
                if (i<4) point(level,ParticleTypes.END_ROD,fork.add(.08*i,.12*i,-.08*i));
            }
        } else if (action != Action.FEATHERFALL) {
            // Follow the motion of each spell: a tightening frost ring, a rising tide, a closing ward.
            for (int i=0; i<6; i++) {
                double a = i*Math.PI/3;
                double spin = a + phase*2*Math.PI;
                double rad = 1.25-phase;
                Vec3 at = switch (action) {
                    case FROST_THORN, GALE_NAIL, BELL_BRAND, FORKED_SKY, RED_BRIAR ->
                            center.add(rad*Math.cos(spin),phase*(1.5+.5*Math.sin(a)),rad*Math.sin(spin));
                    case HOLLOW_BELL, RALLY, WHITE_ASH -> center.add(phase*2*Math.cos(a),.2+phase,phase*2*Math.sin(a));
                    case OWL_EYE, DEEP_PICK -> center.add(Math.cos(spin),phase*1.2,Math.sin(spin)*.45);
                    case WOLF_CALL, IRON_OATH -> center.add(Math.cos(spin)*phase*2,.15+Math.sin(phase*Math.PI),Math.sin(spin)*phase*2);
                    case SOUL_STITCH -> center.add(rad*Math.cos(spin),1.4*phase,rad*Math.sin(spin));
                    case TEMPEST, SUNBREAK, RAIN_SONG -> center.add(Math.cos(a)*rad, (action==Action.RAIN_SONG ? 1-phase : phase)*4,Math.sin(a)*rad);
                    case WINDSTEP -> center.add(Math.cos(spin),.2*Math.sin(2*spin),Math.sin(spin));
                    case RIME_BIND -> center.add(rad*Math.cos(a),.1,rad*Math.sin(a));
                    case TIDE_LUNG -> center.add(.7*Math.cos(a),(phase*2+i*.17)%1.5,.7*Math.sin(a));
                    case BLOOM -> center.add(phase*Math.cos(a),Math.sin(phase*Math.PI),phase*Math.sin(a));
                    case CINDER_SKIN -> center.add(rad*Math.cos(spin),phase*1.5,rad*Math.sin(spin));
                    case NIGHT_VEIL -> center.add(.75*Math.cos(spin),1.6*(1-phase),.75*Math.sin(spin));
                    default -> center.add(rad*Math.cos(a),.9+rad*Math.sin(a),.2*Math.sin(spin));
                };
                point(level,mote(action),at);
            }
        } else {
            for (int arm=0; arm<2; arm++) {
                double angle = phase*4*Math.PI+arm*Math.PI;
                double r = 1.12-phase*.8;
                Vec3 at = center.add(Math.cos(angle)*r,phase*1.85,Math.sin(angle)*r);
                point(level,ParticleTypes.CLOUD,at);
                if (tick%6==0) point(level,new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.FEATHER)),at);
            }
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

    private static void point(ServerLevel level, ParticleOptions particle, Vec3 at) {
        level.sendParticles(particle,at.x,at.y,at.z,1,0,0,0,0);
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
            Cue.burst(level,action.star() || action.ward() || action.aid() || action == Action.HOLLOW_BELL || action == Action.RIME_BIND || action.weather() ? origin : player.position().add(0,1,0),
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
