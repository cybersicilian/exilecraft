package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.HandCosts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.init.NtglComponents;
import com.nukateam.ntgl.common.foundation.item.WeaponItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;

/**
 * Gunsmithing's perks on Create: Gunsmithing's NTGL guns (#2421). NTGL is compile-only: call {@link #init} only when
 * {@code ntgl} is loaded.
 * <ul>
 *   <li><b>Suppressor</b>: right-click wool onto a gun (not a launcher) in the inventory and a gunsmith with the perk
 *       packs its muzzle with felt baffles. The gun is silenced for good, in NTGL's own per-stack override (component
 *       {@code ntgl:weapon_component}, compound {@code Gun}, the one {@code NtglGuns.built} writes): {@code General}
 *       {@code silenced}, which NTGL reads to stop the shot angering mobs and to drop the muzzle flash, and a
 *       {@code silencedFire} sound ({@link #HUSHED}), which it plays in place of the report. NTGL replaces a gun's whole
 *       sound map from an override, so the base config's sounds are copied in with it.</li>
 *   <li><b>Percussion Lock</b>: a flintlock ({@link #FLINTLOCK}) fired wet, in rain or water, misfires
 *       {@link #WET_MISFIRE} of the time, with the click and smoke of a worn gun's misfire; a gunsmith with the perk
 *       fires on percussion caps, which the wet never stops.</li>
 * </ul>
 */
public final class NtglGunsmithing {
    public static final String SUPPRESSOR = "gunsmithing.suppressor", PERCUSSION_LOCK = "gunsmithing.percussion_lock";
    static final ResourceLocation FLINTLOCK = ResourceLocation.fromNamespaceAndPath("cgs", "flintlock");
    /** NTGL's own quiet report, which it registers for its silenced pistols. */
    static final String HUSHED = "ntgl:item.pistol.silenced_fire";
    /** The share of a wet flintlock's pulls that misfire without the perk. */
    static final double WET_MISFIRE = 0.5;
    /** Gunsmithing XP for baffling a gun; the first of each gun counts five times. */
    static final double XP = 6.0;
    private static final String GUN = "Gun", GENERAL = "General", SILENCED = "silenced", SOUNDS = "Sounds",
            SILENCED_FIRE = "silencedFire";

    private NtglGunsmithing() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NtglGunsmithing::onStacked);
        NeoForge.EVENT_BUS.addListener(NtglGunsmithing::onPull);
    }

    /** Whether NTGL fires this gun silenced, by its per-stack override. */
    static boolean silenced(ItemStack gun) {
        return NtglComponents.getWeaponTag(gun).getCompound(GUN).getCompound(GENERAL).getBoolean(SILENCED);
    }

    /** Bench recalculation replaces General and sometimes the whole override. Retain a paid baffle. */
    public static void keepBaffle(CompoundTag old, CompoundTag next, CompoundTag general) {
        if (!old.getCompound(GENERAL).getBoolean(SILENCED)) return;
        general.putBoolean(SILENCED, true);
        if (old.contains(SOUNDS)) next.put(SOUNDS, old.getCompound(SOUNDS).copy());
    }

    /** Suppressor: wool right-clicked onto a gun baffles its muzzle. */
    private static void onStacked(ItemStackedOnOtherEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || e.getClickAction() != ClickAction.SECONDARY || !NicheActs.real(p)
                || !e.getSlot().allowModification(p)) return;
        ItemStack gun = e.getStackedOnItem(), wool = e.getCarriedItem();
        if (!wool.is(ItemTags.WOOL) || !(gun.getItem() instanceof WeaponItem weapon) || gun.is(NtglPerks.LAUNCHERS)
                || gun.getCount() != 1 || !HandCosts.stock(gun) || !HandCosts.stock(wool)) return;
        e.setCanceled(true);
        if (silenced(gun)) {
            Cue.no(p, Why.DONE);
            return;
        }
        baffle(gun, weapon, p);
        HandCosts.reagent(p, wool, SUPPRESSOR);
        e.getSlot().setChanged();
        ExileXp.awardFirst(p, Skill.GUNSMITHING, XP, "suppressor:" + BuiltInRegistries.ITEM.getKey(gun.getItem()));
        p.level().playSound(null, p.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 0.8F, 0.8F);
        p.level().playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.6F, 1.3F);
    }

    /** Writes the silenced flag and the quiet report into the gun's override, keeping what the build put there. */
    static void baffle(ItemStack gun, WeaponItem weapon, ServerPlayer smith) {
        CompoundTag tag = NtglComponents.getWeaponTag(gun);
        CompoundTag override = tag.getCompound(GUN);
        CompoundTag general = override.getCompound(GENERAL);
        general.putBoolean(SILENCED, true);
        override.put(GENERAL, general);
        CompoundTag sounds = override.contains(SOUNDS)
                ? override.getCompound(SOUNDS)
                : weapon.getConfig().serializeNBT(smith.registryAccess()).getCompound(SOUNDS).copy();
        sounds.putString(SILENCED_FIRE, HUSHED);
        override.put(SOUNDS, sounds);
        tag.put(GUN, override);
        gun.set(NtglComponents.WEAPON_COMPONENT.get(), tag);
    }

    /** The empty lock test and the actual pull must agree, including cover, a slow match and priming. */
    public static boolean wetRisk(LivingEntity shooter, ItemStack gun) {
        if (!FLINTLOCK.equals(BuiltInRegistries.ITEM.getKey(gun.getItem()))
                || !com.cybersicilian.exile_core.skills.FeatKit.wetGear(shooter)) return false;
        if (shooter instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p, PERCUSSION_LOCK)) return false;
        if (shooter.getOffhandItem().is(com.cybersicilian.exile_core.explosive.Explosives.SLOW_MATCH.get())) return false;
        return !com.cybersicilian.exile_core.skills.FieldShots.primed(gun);
    }

    private static void onPull(GunFireEvent.Pre e) {
        LivingEntity shooter = e.getEntity();
        if (e.isClient() || e.isCanceled() || !(shooter.level() instanceof ServerLevel level)
                || !wetRisk(shooter,e.getStack())) return;
        if (shooter.getRandom().nextDouble() >= WET_MISFIRE) return;
        com.cybersicilian.exile_core.skills.FieldShots.jam(e.getStack());
        e.setCanceled(true);
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 1.6F);
        level.sendParticles(ParticleTypes.SMOKE, shooter.getX(), shooter.getEyeY() - 0.3, shooter.getZ(), 4, 0.1, 0.05, 0.1, 0.01);
    }
}
