package com.cybersicilian.exile_tinkers.gunsmith;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipeCache;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/**
 * Guns wear, jam and are mended ({@link com.cybersicilian.exile.rules.gunsmithing.GunWear}, #491), for every gun mod
 * alike: each adapter asks {@link #misfires} before a shot and calls {@link #fired} after one. A built gun takes a
 * durability bar as long as its barrel holds shots, unless its own mod already wears it; the vise mends it with an
 * ingot of the barrel's metal ({@link #mends}, {@link #mend}). A misfire is heard and seen, never written: the lock
 * clicks and a puff of smoke leaves the pan.
 */
public final class GunWear {
    private GunWear() {
    }

    /** Gives a freshly built gun its wear bar (guns whose own mod gives them durability keep it). */
    static void fit(ItemStack gun, GunBuild build) {
        if (gun.getMaxStackSize() != 1 || gun.getItem().components().has(DataComponents.MAX_DAMAGE)) {
            return;
        }
        gun.set(DataComponents.MAX_DAMAGE, shots(build));
        if (!gun.has(DataComponents.DAMAGE)) {
            gun.set(DataComponents.DAMAGE, 0);
        }
    }

    /** The shots the gun's barrel holds. */
    static int shots(GunBuild build) {
        int durability = MaterialRegistry.getInstance()
                .<HeadMaterialStats>getMaterialStats(build.barrel().materialId(), HeadMaterialStats.ID)
                .map(HeadMaterialStats::durability).orElse(0);
        double strength=com.cybersicilian.exile_tinkers.forge.ComponentMaterials.of(build.barrel().materialId().toString())
                .map(barrel->.9+.2*barrel.resilience()).orElse(1d);
        return com.cybersicilian.exile.rules.gunsmithing.GunWear.shots(durability*strength);
    }

    /** A dry test reads the installed grade, without advancing the random sequence. */
    static boolean rough(ItemStack gun) {
        var build = gun.get(Gunsmith.GUN_BUILD.get());
        return build != null && com.cybersicilian.exile.rules.gunsmithing.GunWear
                .misfires(build.lock().grade(), 0, Integer.MAX_VALUE, 0);
    }

    /** Whether this pull of a built gun fails; plays the click and smoke when it does. Server side only. */
    public static boolean misfires(LivingEntity shooter, ItemStack gun) {
        GunBuild build = gun.get(Gunsmith.GUN_BUILD.get());
        if (build == null || !(shooter.level() instanceof ServerLevel level)) {
            return false;
        }
        int shots = gun.isDamageableItem() ? gun.getMaxDamage() : Integer.MAX_VALUE;
        if (gun.getDamageValue() < shots && com.cybersicilian.exile_core.skills.GunsmithingPerks.checked(gun))
            return false;
        if (!com.cybersicilian.exile.rules.gunsmithing.GunWear.misfires(build.lock().grade(), gun.getDamageValue(),
                shots, shooter.getRandom().nextDouble())) {
            return false;
        }
        if (gun.getDamageValue() < shots) com.cybersicilian.exile_core.skills.FieldShots.jam(gun);
        level.playSound(null, shooter.getX(), shooter.getY(), shooter.getZ(), SoundEvents.DISPENSER_FAIL,
                SoundSource.PLAYERS, 0.8F, 1.6F);
        level.sendParticles(ParticleTypes.SMOKE, shooter.getX(), shooter.getEyeY() - 0.3, shooter.getZ(), 4,
                0.1, 0.05, 0.1, 0.01);
        return true;
    }

    /** One shot's wear on a gun we gave a wear bar (a mod that wears its own guns already counted it). */
    public static void fired(ItemStack gun) {
        if (gun.has(Gunsmith.GUN_BUILD.get()) && gun.isDamageableItem()
                && !gun.getItem().components().has(DataComponents.MAX_DAMAGE)) {
            gun.setDamageValue(Math.min(gun.getMaxDamage(), gun.getDamageValue() + 1));
        }
    }

    /** Whether this stack mends this worn gun: a whole unit (an ingot) of its barrel's Tinkers material. */
    public static boolean mends(ItemStack gun, ItemStack metal) {
        GunBuild build = gun.get(Gunsmith.GUN_BUILD.get());
        if (build == null || !gun.isDamaged() || metal.isEmpty()) {
            return false;
        }
        MaterialRecipe recipe = MaterialRecipeCache.findRecipe(metal);
        return recipe != null && recipe.getValue() >= recipe.getNeeded()
                && recipe.getMaterial().getId().equals(build.barrel().materialId());
    }

    /** Mends the gun by one ingot's worth. */
    public static void mend(ItemStack gun) {
        int per = com.cybersicilian.exile.rules.gunsmithing.GunWear.mendPerIngot(gun.getMaxDamage());
        gun.setDamageValue(Math.max(0, gun.getDamageValue() - per));
    }
}
