package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** One socket in the formed stone. Tuning never borrows a well, a chalice or a caster's resonance. */
public final class StarAura {
    private static final String SOCKET = "cairn_star", PAID = "cairn_star_paid";
    private record Tone(Item focus, Holder<MobEffect> effect, int course) {}
    private static final List<Tone> TONES = List.of(
            new Tone(Items.IRON_INGOT, MobEffects.DIG_SPEED, 1),
            new Tone(Items.SUGAR, MobEffects.MOVEMENT_SPEED, 1),
            new Tone(Items.FEATHER, MobEffects.JUMP, 2),
            new Tone(Items.COPPER_INGOT, MobEffects.DAMAGE_RESISTANCE, 2),
            new Tone(Items.BLAZE_POWDER, MobEffects.DAMAGE_BOOST, 3));

    private StarAura() {}

    public static boolean active(Level level, BlockPos altar) {
        var m = HeartbloodCircle.master(level, altar);
        return m != null && charged(m);
    }

    static boolean charged(FormedMachine m) {
        return m.data().contains(SOCKET);
    }

    /** Damage to the foundation lowers the effect without losing the chosen setting. */
    private static Tone tone(FormedMachine m, int tier) {
        var key = m.data().getString(SOCKET);
        for (Tone t : TONES) if (t.course <= tier && t.effect.getRegisteredName().equals(key)) return t;
        return TONES.getFirst();
    }

    static boolean use(ServerPlayer p, FormedMachine m, ItemStack held, HeartbloodLayout rules) {
        boolean install = held.is(Items.NETHER_STAR) || held.is(Items.BEACON);
        if (!install && !charged(m)) return false;
        var pos = m.controllerPos().above();
        Tone selected = TONES.getFirst();
        if (install) {
            if (charged(m)) { Cue.no(p,pos,Why.FULL); return true; }
            // A named or enhanced star may be unique. Never turn it into a plain item on unforming.
            if (held.is(Items.NETHER_STAR) && !ItemStack.isSameItemSameComponents(held,new ItemStack(Items.NETHER_STAR))) {
                Cue.no(p,pos,Why.WRONG_TOOL);
                return true;
            }
            if (!p.getAbilities().instabuild) {
                held.shrink(1);
                m.data().putBoolean(PAID, true);
            }
        } else {
            selected = TONES.stream().filter(t -> held.is(t.focus)).findFirst().orElse(null);
            if (selected == null) return false;
            if (selected.course > rules.tier(m.level(), pos)) {
                p.displayClientMessage(Component.translatable(HeartbloodCircle.KEY+"star.course", selected.course),true);
                return true;
            }
        }
        m.data().putString(SOCKET, selected.effect.getRegisteredName());
        m.changed();
        if (install) ExileHints.fire(p, "supercharge", m.level().getBlockState(pos), pos);
        Cue.burst(p.serverLevel(), Vec3.atCenterOf(pos).add(0,.65,0), SoundEvents.BEACON_ACTIVATE,
                .75f, install ? 1f : 1.5f, ParticleTypes.END_ROD, 18);
        p.displayClientMessage(Component.translatable(HeartbloodCircle.KEY+(install ? "star.set" : "star.tuned"),
                selected.effect.value().getDisplayName()), true);
        return true;
    }

    static void release(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level) || !charged(m)) return;
        boolean paid = m.data().getBoolean(PAID);
        m.data().remove(SOCKET);
        m.data().remove(PAID);
        if (paid) Block.popResource(level, m.controllerPos().above(2), new ItemStack(Items.NETHER_STAR));
    }

    static Tell.Figure reading(FormedMachine m) {
        int tier = Math.clamp(m.data().getInt("cairn_tier"), 1, 5);
        if (!charged(m)) return new Tell.Figure(Tell.Figure.COUNT, new ItemStack(Items.NETHER_STAR),
                Component.translatable(HeartbloodCircle.KEY+"star.socket"));
        var aura = new RitualRules.Aura(tier);
        Tone current = tone(m,tier);
        return new Tell.Figure(Tell.Figure.COUNT, new ItemStack(current.focus),
                Component.literal("✦ ").append(current.effect.value().getDisplayName())
                        .append((aura.amplifier() == 1 ? " II" : "") + (aura.regeneration() ? " + ♥" : "") + " · " + aura.radius() + " m"));
    }

    static void pulse(ServerLevel level, FormedMachine m, int tier) {
        if (!charged(m)) return;
        var center = Vec3.atCenterOf(m.controllerPos().above());
        var primary = tone(m,tier).effect;
        var aura = new RitualRules.Aura(tier);
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !aura.reaches(player.distanceToSqr(center))) continue;
            player.addEffect(new MobEffectInstance(primary, 180, aura.amplifier(), true, false, true));
            if (aura.regeneration()) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 180, 0, true, false, true));
        }
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y+1, center.z, 8, .08, .35, .08, .015);
    }
}
