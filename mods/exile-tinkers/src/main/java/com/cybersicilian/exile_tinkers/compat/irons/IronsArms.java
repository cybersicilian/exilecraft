package com.cybersicilian.exile_tinkers.compat.irons;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import com.cybersicilian.exile_tinkers.gunsmith.GunAdapter;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunPlans;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.gunsmith.ShotMemory;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import io.redspace.irons_artifice.api.ComposeShotEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ComponentType;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.MagazineContents;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.modifier.ModifierItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Iron's Arms 'n Artifice: its guns' numbers come from their {@link GunBuild} at fire time, through its public
 * {@link ComposeShotEvent} (per stack, so two guns never mix): the parts' scale, then every form effect whose
 * condition holds for the shooter now ({@link ShotMemory}, fed by {@link GunShootEvent.Post}), and its modifiers are seated at the vise into the gun's
 * own slots ({@link GunContainer}, the container its G menu would have shown; that menu is refused by
 * {@code mixin/IronsModifierMenuMixin}). Loaded only with Iron's Arms present.
 */
public final class IronsArms implements GunAdapter, ItemFitter {
    /** Seating a gun's fittings trains Gunsmithing (#548). */
    @Override
    public com.cybersicilian.exile.rules.Skill skill() { return com.cybersicilian.exile.rules.Skill.GUNSMITHING; }

    private static final IronsArms INSTANCE = new IronsArms();

    private IronsArms() {
    }

    public static void register() {
        Gunsmith.register(INSTANCE);
        Vise.register(INSTANCE);
        // a gun with a Coil barrel reloads from charge cells (#1173; Exile Core's IronsArmsAmmo asks this)
        com.cybersicilian.exile_core.gear.ChargeCells.feedsFromCells(gun -> gun.getItem() instanceof GunItem
                && java.util.Optional.ofNullable(gun.get(Gunsmith.GUN_BUILD.get())).map(GunBuild::cellFed).orElse(false));
        NeoForge.EVENT_BUS.addListener(IronsArms::onCompose);
        NeoForge.EVENT_BUS.addListener((GunAboutToShootEvent e) -> {
            if (GunWear.misfires(e.getEntity(), e.getShotProfile().itemStack())) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((GunShootEvent.Post e) -> {
            if (!e.getEntity().level().isClientSide) {
                GunWear.fired(e.getShotProfile().itemStack());
            }
        });
        NeoForge.EVENT_BUS.addListener((GunShootEvent.Post e) -> ShotMemory.fired(e.getEntity()));
    }

    static void onCompose(ComposeShotEvent event) {
        ShotProfile shot = event.getShotProfile();
        GunBuild build = shot.itemStack().get(Gunsmith.GUN_BUILD.get());
        // the gun kind's own factor from its plan (GunPlans: where it sits on its act's road), built or not
        double kind = GunPlans.INSTANCE.damage(shot.itemStack().getItem());
        if (build == null) {
            scale(shot, ShotComponents.DAMAGE, kind);
        } else {
            GunStats.Scale s = build.scale();
            scale(shot, ShotComponents.DAMAGE, s.damage() * kind);
            scale(shot, ShotComponents.BULLET_SPEED, s.bulletSpeed());
            scale(shot, ShotComponents.SPREAD, s.spread());
            scale(shot, ShotComponents.FIRE_RATE, s.fireRate());
            scale(shot, ShotComponents.RELOAD_SPEED_MULTIPLIER, 1 / s.reload());
            scale(shot, ShotComponents.CAMERA_RECOIL_MULTIPLIER, s.recoil());
        }
        java.util.List<GunForm.Effect> effects = ShotMemory.effects(event.getEntity(), shot.itemStack(), build);
        if (effects.isEmpty()) {
            return;
        }
        GunForm.Shot now = ShotMemory.shot(event.getEntity(), shot.magazineContents().count());
        GunForm.changes(effects, now).forEach((stat, change) -> apply(shot, stat, change));
    }

    /** Iron's own cowboy-hat reload: the magazine full at once, a reload under way cancelled (#494). */
    @Override
    public boolean refill(LivingEntity shooter, ItemStack gun) {
        GunItem item = (GunItem) gun.getItem();
        if (!MagazineContents.has(gun)) {
            return false;
        }
        MagazineContents mag = MagazineContents.get(gun);
        if (mag.isFull(item.magazineCapacity())) {
            return false;
        }
        MagazineContents.set(gun, mag.with(item.magazineCapacity()));
        if (GunItem.isReloading(gun)) {
            ReloadState.remove(gun);
            GunplayManager.cancelGunAnimation(shooter, gun);
        }
        return true;
    }

    /** One form stat onto Iron's shot component for it. */
    private static void apply(ShotProfile shot, GunForm.Stat stat, GunForm.Change c) {
        switch (stat) {
            case DAMAGE -> change(shot, ShotComponents.DAMAGE, c);
            case BULLET_SPEED -> change(shot, ShotComponents.BULLET_SPEED, c);
            case SPREAD -> change(shot, ShotComponents.SPREAD, c);
            case FIRE_RATE -> change(shot, ShotComponents.FIRE_RATE, c);
            // RELOAD below 1 is quicker; Iron's reload speed multiplier above 1 is
            case RELOAD -> scale(shot, ShotComponents.RELOAD_SPEED_MULTIPLIER, 1 / c.multiply());
            case RECOIL -> change(shot, ShotComponents.CAMERA_RECOIL_MULTIPLIER, c);
            case PROJECTILES -> change(shot, ShotComponents.PROJECTILE_COUNT, c);
            case PIERCING -> change(shot, ShotComponents.PIERCING, c);
            case RICOCHET -> change(shot, ShotComponents.RICOCHET, c);
            case SEEKING -> change(shot, ShotComponents.SEEKING, c);
            case KNOCKBACK -> change(shot, ShotComponents.KNOCKBACK, c);
            case GRAVITY -> change(shot, ShotComponents.GRAVITY, c);
            case BLOWBACK -> change(shot, ShotComponents.CHARACTER_BLOWBACK, c);
            // a saved round is one not consumed: Iron's chance to consume, cut by the saved share
            case AMMO_SAVE -> change(shot, ShotComponents.AMMO_CONSUME_CHANCE,
                    new GunForm.Change(Math.max(0, 1 - c.add()) * c.multiply(), 0));
            case AUTO -> {
                if (c.add() >= 1) {
                    shot.components().set(ShotComponents.FORCE_AUTO_FIRE, true);
                }
            }
        }
    }

    /** A flat add, then a multiplier; a component the gun lacks starts at 0 when something is added to it. */
    private static void change(ShotProfile shot, ComponentType<Value> type, GunForm.Change c) {
        if (c.add() != 0) {
            if (shot.peek(type) == null) {
                shot.components().set(type, Value.of(0));
            }
            shot.modifyValue(type, new ValueModifier(c.add(), ValueModifier.Operation.ADD));
        }
        scale(shot, type, c.multiply());
    }

    /** Multiplies a shot's value by {@code factor} (Iron's MULTIPLY_TOTAL adds {@code factor - 1}). */
    private static void scale(ShotProfile shot, ComponentType<Value> type, double factor) {
        if (factor != 1.0 && shot.peek(type) != null) {
            shot.modifyValue(type, new ValueModifier(factor - 1, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    /** The damage a shot from this gun deals, as Iron's composes it for this shooter (GameTests). */
    public static double damage(LivingEntity shooter, ItemStack gun) {
        GunItem item = (GunItem) gun.getItem();
        return GunplayManager.compose(shooter, item.getGun(), gun).value(ShotComponents.DAMAGE);
    }

    /** The modifiers seated in a gun, slot by slot (GameTests). */
    public static java.util.List<ItemStack> modifiers(ItemStack gun) {
        GunContainer slots = new GunContainer(gun);
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < slots.getContainerSize(); i++) {
            if (!slots.getItem(i).isEmpty()) {
                out.add(slots.getItem(i));
            }
        }
        return out;
    }

    @Override
    public boolean handles(ItemStack gun) {
        return gun.getItem() instanceof GunItem;
    }

    /** An Iron's bullet carries the shot it was fired as, and the shot its gun (gun perks, #609). */
    @Override
    public ItemStack firedFrom(net.minecraft.world.entity.Entity round) {
        if (round instanceof io.redspace.irons_artifice.entity.Bullet bullet && bullet.getProfile() != null) {
            return bullet.getProfile().itemStack();
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        return freeSlot(new GunContainer(held), fitting) >= 0;
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        GunContainer slots = new GunContainer(held);
        int slot = freeSlot(slots, fitting);
        if (slot < 0) {
            return false;
        }
        slots.setItem(slot, fitting.copyWithCount(1));
        slots.setChanged();
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        GunContainer slots = new GunContainer(held);
        for (int i = slots.getContainerSize() - 1; i >= 0; i--) {
            ItemStack in = slots.getItem(i);
            if (!in.isEmpty()) {
                slots.setItem(i, ItemStack.EMPTY);
                slots.setChanged();
                return in;
            }
        }
        return ItemStack.EMPTY;
    }

    /** The first empty slot that takes the modifier, or -1. */
    private static int freeSlot(GunContainer slots, ItemStack fitting) {
        if (!(fitting.getItem() instanceof ModifierItem)) {
            return -1;
        }
        for (int i = 0; i < slots.getContainerSize(); i++) {
            if (slots.getItem(i).isEmpty() && slots.canPlaceItem(i, fitting)) {
                return i;
            }
        }
        return -1;
    }
}
