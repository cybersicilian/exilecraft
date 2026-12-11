package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.ChargeCell;
import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The musket turret's launcher (#478): it draws one loose Iron's Arms bullet ({@code #irons_artifice:ammo}, which the
 * ammo crate holds as {@code #exile_core:ammo/bullets}) from the stores touching it and fires it as a musket would.
 * Core never names Iron's Arms here: {@code compat/guns/IronsArmsTurret} installs the {@link Shot} when the mod is
 * loaded, and with none installed the turret accepts nothing and holds fire. It also fires from a charged charge cell
 * (#3237, Ian's call on #1173): a shot of the cell's charge, the cell back in the crate after, a spent one left there.
 * Bullet boxes and Create: Gunsmithing's cartridges stay in the crate for the hand guns that take them. Its shots belong to no one: a turret's
 * kills train nothing.
 */
public final class GunLauncher implements Launcher {
    /** Builds one fired bullet at the muzzle, unaimed; the launcher aims and adds it. */
    @FunctionalInterface
    public interface Shot {
        @Nullable Projectile make(ServerLevel level, Vec3 muzzle, ItemStack round);
    }

    /** Iron's Arms' loose rounds; named, not imported, so the tag is simply empty without the mod. */
    private static final TagKey<Item> BULLETS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("irons_artifice", "ammo"));
    private static volatile Shot shot;
    private static volatile Supplier<SoundEvent> report;

    /**
     * The Iron's Arms compat calls this once, at load: how a musket turret's round becomes a bullet, and the musket's
     * report (a supplier, read at the shot: the sound registry is not filled yet at load).
     */
    public static void install(Shot s, Supplier<SoundEvent> sound) {
        report = sound;
        shot = s;
    }

    @Override
    public Turrets.Profile profile() { return Turrets.GUN; }

    @Override
    public boolean accepts(ItemStack stack) {
        if (shot == null || stack.isEmpty()) return false;
        if (ChargeCells.isCell(stack)) return ChargeCell.rounds(ChargeCells.charge(stack)) > 0;
        return stack.is(StorageRegistry.ammoTag("bullets")) && stack.is(BULLETS);
    }

    /** A charge cell fires a shot of its charge and goes back to the crate; a spent one stays there, kept (#3237). */
    @Override
    public ItemStack afterShot(ItemStack round) {
        if (!ChargeCells.isCell(round)) return ItemStack.EMPTY;
        ItemStack cell = round.copy();
        ChargeCells.setCharge(cell, ChargeCell.afterShots(ChargeCells.charge(cell), 1));
        return cell;
    }

    @Override
    public int shotsIn(ItemStack stack) {
        return ChargeCells.isCell(stack) ? ChargeCell.rounds(ChargeCells.charge(stack)) * stack.getCount() : stack.getCount();
    }

    @Override
    public Vec3 muzzle(ServerLevel level, BlockPos pos) { return Vec3.atCenterOf(pos).add(0, 0.7, 0); }

    @Override
    public boolean fire(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target, Turrets.Aim aim, ItemStack round) {
        Shot s = shot;
        Projectile p = s == null ? null : s.make(level, muzzle, round.copyWithCount(1));
        if (p == null) return false;
        Vec3 dir = Vec3.directionFromRotation(aim.xRot(), aim.yaw());
        p.shoot(dir.x, dir.y, dir.z, (float) profile().speed(), 0.5f);
        level.addFreshEntity(p);
        Supplier<SoundEvent> sound = report;
        if (sound != null) level.playSound(null, pos, sound.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
        return true;
    }
}
