package com.cybersicilian.exile_tinkers.modifier;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Thrown Voice, the First Voice's Dissonant-only drop (#3454; docs/bosses/21-echoes.md § Resonance modes): its fight
 * is won by telling the real voice from its answers, and this keeps the lesson. Once every {@value #EVERY} ticks, a
 * mob that takes the wearer as its target from more than {@link #FROM} blocks away goes instead for a voice of them
 * {@link #ASIDE} blocks to their side, for {@value #HOLDS} ticks. Its one role is to draw a mob aside. One level, on
 * a chestplate; bosses are not fooled.
 */
public final class ThrownVoiceModifier extends NoLevelsModifier {
    static final int EVERY = 600, HOLDS = 40;
    static final double FROM = 8.0, ASIDE = 3.0;
    private static final String NEXT = "exile_tinkers:thrown_voice_next", FOOLED = "exile_tinkers:thrown_voice_until";

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ThrownVoiceModifier::onTarget);
    }

    static boolean wears(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && ModifierUtil.getModifierLevel(chest, TinkersModifiers.THROWN_VOICE) > 0;
    }

    /** Where the voice speaks from: {@link #ASIDE} blocks to the wearer's side, as seen by the mob. */
    static Vec3 voice(Vec3 wearer, Vec3 mob) {
        Vec3 to = new Vec3(wearer.x - mob.x, 0.0, wearer.z - mob.z);
        if (to.lengthSqr() < 1.0E-6) return wearer;
        Vec3 side = new Vec3(-to.z, 0.0, to.x).normalize();
        return wearer.add(side.scale(ASIDE));
    }

    static void onTarget(LivingChangeTargetEvent event) {
        LivingEntity hunter = event.getEntity();
        if (!(event.getNewAboutToBeSetTarget() instanceof Player p) || !(hunter.level() instanceof ServerLevel level)) return;
        if (!(hunter instanceof Mob mob) || hunter.getType().is(Tags.EntityTypes.BOSSES)) return;
        long now = level.getGameTime();
        if (mob.getPersistentData().getLong(FOOLED) > now) { // still listening to the voice
            event.setCanceled(true);
            return;
        }
        if (mob.distanceTo(p) <= FROM || !wears(p) || p.getPersistentData().getLong(NEXT) > now) return;
        p.getPersistentData().putLong(NEXT, now + EVERY);
        mob.getPersistentData().putLong(FOOLED, now + HOLDS);
        event.setCanceled(true);
        Vec3 at = voice(p.position(), mob.position());
        mob.getNavigation().moveTo(at.x, at.y, at.z, 1.0);
        level.sendParticles(ParticleTypes.NOTE, at.x, at.y + 1.6, at.z, 4, 0.2, 0.2, 0.2, 0.0);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 0.8F);
    }
}
