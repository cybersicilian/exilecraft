package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.verb.Brought;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Spectralibur (#2503; ledger {@code species:spectralibur}): the Spectralibur Chamber's prize, set into a Tinkers sword
 * at the worktable as an ability. Each kill the sword makes lays a soul in it, up to {@link #MOST_SOULS}. When a blow
 * leaves its wielder at half health or less, the souls burst out as spectres (Species' own, or vexes without Species)
 * that fight for the wielder for {@link #SPECTRE_TICKS} and go; the sword is empty again. Its souls are a guard you bank
 * by fighting, not a summon on call (the Shrieker Horn's spectre) nor hearts on a kill (Soulhew). The modifier is data
 * ({@code tinkering/modifiers/spectralibur.json}, no modules); the spectres are {@link Brought}, so they only fight the
 * wielder's foes, drop nothing and never outlive their time, even across a restart.
 */
public final class Spectralibur {
    public static final ModifierId SPECTRALIBUR = new ModifierId(ExileTinkers.id("spectralibur"));
    /** How many souls the sword holds, how long the spectres stay, and the share of health that lets them out. */
    public static final int MOST_SOULS = 5, SPECTRE_TICKS = 300;
    public static final float LOW = 0.5F;
    static final ResourceLocation SOULS = ExileTinkers.id("spectralibur_souls");
    private static final ResourceLocation SPECTRE = ResourceLocation.fromNamespaceAndPath("species", "spectre");

    private Spectralibur() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Spectralibur::onDeath);
        NeoForge.EVENT_BUS.addListener(Spectralibur::onDamaged);
    }

    static boolean has(ItemStack stack) {
        return !stack.isEmpty() && ModifierUtil.getModifierLevel(stack, SPECTRALIBUR) > 0;
    }

    /** The souls in {@code blade}. */
    public static int souls(ItemStack blade) {
        return has(blade) ? ToolStack.from(blade).getPersistentData().getInt(SOULS) : 0;
    }

    /** Sets the souls in {@code blade}, kept between 0 and {@link #MOST_SOULS}. */
    public static void setSouls(ItemStack blade, int n) {
        ToolStack tool = ToolStack.from(blade);
        tool.getPersistentData().putInt(SOULS, Math.max(0, Math.min(MOST_SOULS, n)));
        tool.updateStack(blade);
    }

    /** A kill with the sword in hand lays the victim's soul in it. */
    private static void onDeath(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        ItemStack blade = p.getMainHandItem();
        if (!has(blade) || souls(blade) >= MOST_SOULS) return;
        setSouls(blade, souls(blade) + 1);
        LivingEntity dead = e.getEntity();
        p.serverLevel().sendParticles(ParticleTypes.SOUL, dead.getX(), dead.getY(0.5), dead.getZ(), 6, 0.2, 0.3, 0.2, 0.02);
    }

    /** A blow that leaves the wielder low lets the souls out. */
    private static void onDamaged(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.getHealth() > p.getMaxHealth() * LOW) return;
        LivingEntity by = e.getSource().getEntity() instanceof LivingEntity l && l != p ? l : null;
        release(p, p.getMainHandItem(), by);
    }

    /** Lets {@code blade}'s souls out round {@code p} as spectres set on {@code foe}; how many came. */
    public static int release(ServerPlayer p, ItemStack blade, LivingEntity foe) {
        int n = souls(blade);
        if (n == 0) return 0;
        setSouls(blade, 0);
        ServerLevel level = p.serverLevel();
        int came = 0;
        for (int i = 0; i < n; i++) {
            Mob spectre = spectre(level);
            if (spectre == null) continue;
            double a = Math.PI * 2 * i / n;
            spectre.moveTo(p.getX() + Math.cos(a) * 1.5, p.getY(0.8), p.getZ() + Math.sin(a) * 1.5, p.getYRot(), 0);
            if (spectre instanceof Vex vex) vex.setLimitedLife(SPECTRE_TICKS + 20);
            Brought.add(spectre, p, SPECTRE_TICKS);
            level.addFreshEntity(spectre);
            if (foe != null && foe.isAlive()) spectre.setTarget(foe);
            came++;
        }
        level.sendParticles(ParticleTypes.SCULK_SOUL, p.getX(), p.getY(1.0), p.getZ(), 12, 0.6, 0.5, 0.6, 0.02);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
        return came;
    }

    /** A new spectre: Species' if it is there, else a vex. */
    private static Mob spectre(ServerLevel level) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(SPECTRE).orElse(EntityType.VEX);
        Entity made = type.create(level);
        if (made instanceof Mob m) return m;
        if (made != null) made.discard();
        return EntityType.VEX.create(level);
    }
}
