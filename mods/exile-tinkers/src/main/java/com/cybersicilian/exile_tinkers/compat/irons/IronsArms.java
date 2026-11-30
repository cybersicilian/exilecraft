package com.cybersicilian.exile_tinkers.compat.irons;

import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import com.cybersicilian.exile_tinkers.gunsmith.GunAdapter;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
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
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.modifier.ModifierItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Iron's Arms 'n Artifice: its guns' numbers come from their {@link GunBuild} at fire time, through its public
 * {@link ComposeShotEvent} (per stack, so two guns never mix), and its modifiers are seated at the vise into the gun's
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
    }

    static void onCompose(ComposeShotEvent event) {
        ShotProfile shot = event.getShotProfile();
        GunBuild build = shot.itemStack().get(Gunsmith.GUN_BUILD.get());
        if (build == null) {
            return;
        }
        GunStats.Scale s = build.scale();
        scale(shot, ShotComponents.DAMAGE, s.damage());
        scale(shot, ShotComponents.BULLET_SPEED, s.bulletSpeed());
        scale(shot, ShotComponents.SPREAD, s.spread());
        scale(shot, ShotComponents.FIRE_RATE, s.fireRate());
        scale(shot, ShotComponents.RELOAD_SPEED_MULTIPLIER, 1 / s.reload());
        scale(shot, ShotComponents.CAMERA_RECOIL_MULTIPLIER, s.recoil());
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
