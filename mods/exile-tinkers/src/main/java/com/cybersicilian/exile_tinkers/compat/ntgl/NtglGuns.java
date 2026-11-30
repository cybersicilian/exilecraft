package com.cybersicilian.exile_tinkers.compat.ntgl;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import com.cybersicilian.exile_tinkers.gunsmith.GunAdapter;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.attachment.IAttachment;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.init.NtglComponents;
import com.nukateam.ntgl.common.foundation.item.WeaponItem;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/**
 * NTGL, the runtime of Create: Gunsmithing's guns. A gun's numbers are a per-stack override NTGL merges over the gun's
 * config: component {@code ntgl:weapon_component}, compound {@code Gun} ({@code WeaponItem.getModifiedConfig}). So the
 * build is written there when the gun is made: {@code General} rate, reload and spread, and each ammo's projectile
 * damage and speed (NTGL replaces the whole ammo map, so every entry is copied from the base config, scaled).
 * Attachments are seated at the vise into {@code ntgl:attachments} ({@link WeaponStateHelper#writeAttachments}), one
 * per attachment type; the attachment screen is off in every weapon config (ledger family guns). Loaded only with
 * NTGL present.
 */
public final class NtglGuns implements GunAdapter, ItemFitter {
    /** Seating a gun's fittings trains Gunsmithing (#548). */
    @Override
    public com.cybersicilian.exile.rules.Skill skill() { return com.cybersicilian.exile.rules.Skill.GUNSMITHING; }

    private static final NtglGuns INSTANCE = new NtglGuns();

    private NtglGuns() {
    }

    public static void register() {
        Gunsmith.register(INSTANCE);
        Vise.register(INSTANCE);
        NeoForge.EVENT_BUS.addListener((GunFireEvent.Pre e) -> {
            if (!e.isClient() && GunWear.misfires(e.getEntity(), e.getStack())) {
                e.setCanceled(true);
            }
        });
        NeoForge.EVENT_BUS.addListener((GunFireEvent.Post e) -> {
            if (!e.isClient()) {
                GunWear.fired(e.getStack());
            }
        });
    }

    @Override
    public boolean handles(ItemStack gun) {
        return gun.getItem() instanceof WeaponItem;
    }

    @Override
    public void built(ItemStack gun, GunBuild build, HolderLookup.Provider registries) {
        // NTGL takes its numbers once, here: only the forms' always-on multipliers reach it (docs/gun-forms.md)
        GunStats.Scale scale = GunForm.fold(build.scale(), GunForm.changes(build.effects(), GunForm.Shot.IDLE));
        CompoundTag base = ((WeaponItem) gun.getItem()).getConfig().serializeNBT(registries);
        CompoundTag override = new CompoundTag();
        CompoundTag general = base.getCompound("General");
        CompoundTag g = new CompoundTag();
        if (general.contains("Rate")) {
            g.putInt("Rate", Math.max(1, (int) Math.round(general.getInt("Rate") / scale.fireRate())));
        }
        if (general.contains("ReloadTime")) {
            g.putInt("ReloadTime", Math.max(1, (int) Math.round(general.getInt("ReloadTime") * scale.reload())));
        }
        if (general.contains("Spread")) {
            g.putFloat("Spread", (float) (general.getFloat("Spread") * scale.spread()));
        }
        override.put("General", g);
        CompoundTag ammo = base.getCompound("AmmoData").copy();
        for (String key : ammo.getAllKeys()) {
            CompoundTag projectile = ammo.getCompound(key).getCompound("projectile");
            if (projectile.contains("Damage")) {
                projectile.putFloat("Damage", (float) (projectile.getFloat("Damage") * scale.damage()));
            }
            if (projectile.contains("Speed")) {
                projectile.putFloat("Speed", (float) (projectile.getFloat("Speed") * scale.bulletSpeed()));
            }
        }
        if (!ammo.isEmpty()) {
            override.put("AmmoData", ammo);
        }
        CompoundTag weapon = NtglComponents.getWeaponTag(gun);
        weapon.put("Gun", override);
        gun.set(NtglComponents.WEAPON_COMPONENT.get(), weapon);
    }

    @Override
    public boolean fits(ItemStack held, ItemStack fitting) {
        if (!(fitting.getItem() instanceof IAttachment<?> attachment) || !attachment.canAttachTo(held)) {
            return false;
        }
        return !WeaponStateHelper.getAttachments(held).contains(attachment.getType().toString());
    }

    @Override
    public boolean seat(ItemStack held, ItemStack fitting, ServerPlayer smith) {
        if (!fits(held, fitting)) {
            return false;
        }
        HolderLookup.Provider registries = smith.registryAccess();
        List<ItemStack> on = new ArrayList<>(WeaponStateHelper.getAttachmentItems(held, registries));
        on.add(fitting.copyWithCount(1));
        WeaponStateHelper.writeAttachments(on, new WeaponData(held, null, registries));
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        HolderLookup.Provider registries = smith.registryAccess();
        List<ItemStack> on = new ArrayList<>(WeaponStateHelper.getAttachmentItems(held, registries));
        if (on.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack last = on.removeLast();
        WeaponStateHelper.writeAttachments(on, new WeaponData(held, null, registries));
        return last;
    }
}
