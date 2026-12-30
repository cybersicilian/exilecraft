package com.cybersicilian.exile_tinkers.compat.ntgl;

import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import com.cybersicilian.exile.rules.gunsmithing.GunStats;
import com.cybersicilian.exile_tinkers.gunsmith.GunAdapter;
import com.cybersicilian.exile_tinkers.gunsmith.GunWear;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.gunsmith.ShotMemory;
import com.cybersicilian.exile_tinkers.vise.ItemFitter;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.attachment.IAttachment;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.nukateam.ntgl.common.foundation.entity.ProjectileEntity;
import com.nukateam.ntgl.common.foundation.init.NtglComponents;
import com.nukateam.ntgl.common.foundation.item.WeaponItem;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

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
    /**
     * Custom-data key for the order fittings were seated in. NTGL keeps attachments in a compound keyed by type, whose
     * key order is a hash map's, so "the last seated" can't be read back from it (#971).
     */
    private static final String ORDER = "exile_tinkers_seated";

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
                ShotMemory.fired(e.getEntity());
            }
        });
        NeoForge.EVENT_BUS.addListener((EntityJoinLevelEvent e) -> {
            if (!e.getLevel().isClientSide() && !e.loadedFromDisk() && e.getEntity() instanceof ProjectileEntity p) {
                perShot(p);
            }
        });
    }

    /**
     * The forms' conditional signatures on one NTGL round, as it is spawned (#727). NTGL posts no per-shot event it
     * reads back (its {@code GunProjectileSpawnEvent} is never fired), but each round joins the level before its
     * first tick and before the shot spends its ammo, so the shooter's state here is the shot's. Damage goes on the
     * round's own damage multiplier, bullet speed on its velocity (sent to clients with the spawn). Spread, fire rate,
     * reload and extra projectiles are read from the gun's config before any round exists, so they stay build-time
     * (docs/gun-forms.md, Known limits). Every form damage effect is a multiplier; a flat add would be dropped.
     */
    static void perShot(ProjectileEntity round) {
        if (!(round.getShooter() instanceof LivingEntity shooter) || round.getWeapon().isEmpty()) {
            return;
        }
        ItemStack gun = round.getWeapon();
        int left = WeaponStateHelper.getAmmoCount(new WeaponData(gun, shooter));
        Map<GunForm.Stat, GunForm.Change> extra = ShotMemory.beyondBuild(shooter, gun, left);
        GunForm.Change damage = extra.get(GunForm.Stat.DAMAGE);
        if (damage != null && DAMAGE_MULTIPLIER != null) {
            try {
                DAMAGE_MULTIPLIER.setFloat(round, DAMAGE_MULTIPLIER.getFloat(round) * (float) damage.multiply());
            } catch (IllegalAccessException ex) {
                ExileTinkers.LOGGER.warn("NTGL round damage not scaled", ex);
            }
        }
        GunForm.Change speed = extra.get(GunForm.Stat.BULLET_SPEED);
        if (speed != null) {
            round.setDeltaMovement(round.getDeltaMovement().scale(speed.multiply()));
        }
    }

    /** NTGL's protected per-round damage multiplier ({@code ProjectileEntity.getDamage} multiplies by it). */
    private static final Field DAMAGE_MULTIPLIER = damageMultiplier();

    private static Field damageMultiplier() {
        try {
            Field f = ProjectileEntity.class.getDeclaredField("damageMultiplier");
            f.setAccessible(true);
            return f;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            ExileTinkers.LOGGER.warn("NTGL's ProjectileEntity.damageMultiplier not found; forms' per-shot damage is off", ex);
            return null;
        }
    }

    @Override
    public boolean handles(ItemStack gun) {
        return gun.getItem() instanceof WeaponItem;
    }

    /** An NTGL round keeps the gun it left (gun perks, #609). */
    @Override
    public ItemStack firedFrom(net.minecraft.world.entity.Entity round) {
        return round instanceof ProjectileEntity p ? p.getWeapon() : ItemStack.EMPTY;
    }

    /** The Bandolier's kill (#494): NTGL's magazine set to its full count. */
    @Override
    public boolean refill(LivingEntity shooter, ItemStack gun) {
        WeaponData data = new WeaponData(gun, shooter);
        if (WeaponStateHelper.isAmmoIgnored(data) || WeaponStateHelper.isMaxAmmo(data)) {
            return false;
        }
        WeaponStateHelper.setMaxAmmo(data);
        return true;
    }

    /** Turbocharger's rate multiplier on the gatling, and Powerful Cooler's reload multiplier on the blazegun (#609). */
    static final double TURBOCHARGER_RATE = 1.25;
    static final double POWERFUL_COOLER_RELOAD = 0.6;

    /** Perks changed: rebuild the override from the gun's build (or the base config) so the machine perks apply once. */
    @Override
    public void perksChanged(ItemStack gun, HolderLookup.Provider registries) {
        GunBuild build = gun.get(Gunsmith.GUN_BUILD.get());
        if (build != null) {
            built(gun, build, registries);
            return;
        }
        CompoundTag base = ((WeaponItem) gun.getItem()).getConfig().serializeNBT(registries);
        CompoundTag weapon = NtglComponents.getWeaponTag(gun);
        CompoundTag override = weapon.getCompound("Gun");
        CompoundTag g = new CompoundTag();
        machinePerks(gun, base.getCompound("General"), g);
        com.cybersicilian.exile_core.compat.guns.NtglGunsmithing.keepBaffle(override, override, g);
        if (g.isEmpty()) {
            override.remove("General");
        } else {
            override.put("General", g);
        }
        if (override.isEmpty()) weapon.remove("Gun");
        else weapon.put("Gun", override);
        gun.set(NtglComponents.WEAPON_COMPONENT.get(), weapon);
    }

    /** Turbocharger and Powerful Cooler, written over {@code g} (the override's General) from the base General. */
    private static void machinePerks(ItemStack gun, CompoundTag general, CompoundTag g) {
        List<com.cybersicilian.exile_tinkers.gunsmith.GunPerk> perks = com.cybersicilian.exile_tinkers.gunsmith.GunPerks.on(gun);
        if (perks.contains(com.cybersicilian.exile_tinkers.gunsmith.GunPerk.TURBOCHARGER) && general.contains("Rate")) {
            int rate = g.contains("Rate") ? g.getInt("Rate") : general.getInt("Rate");
            g.putInt("Rate", Math.max(1, (int) Math.round(rate / TURBOCHARGER_RATE)));
        }
        if (perks.contains(com.cybersicilian.exile_tinkers.gunsmith.GunPerk.POWERFUL_COOLER) && general.contains("ReloadTime")) {
            int reload = g.contains("ReloadTime") ? g.getInt("ReloadTime") : general.getInt("ReloadTime");
            g.putInt("ReloadTime", Math.max(1, (int) Math.round(reload * POWERFUL_COOLER_RELOAD)));
        }
    }

    @Override
    public void built(ItemStack gun, GunBuild build, HolderLookup.Provider registries) {
        // NTGL takes its numbers once, here: only the forms' always-on multipliers reach it (docs/gun-forms.md)
        GunStats.Scale scale = GunForm.fold(build.scale(), GunForm.changes(build.effects(), GunForm.Shot.IDLE));
        // the gun kind's own factor from its plan (GunPlans: where it sits on its act's road)
        double kind = com.cybersicilian.exile_tinkers.gunsmith.GunPlans.INSTANCE.damage(gun.getItem());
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
        machinePerks(gun, general, g);
        override.put("General", g);
        CompoundTag ammo = base.getCompound("AmmoData").copy();
        for (String key : ammo.getAllKeys()) {
            CompoundTag projectile = ammo.getCompound(key).getCompound("projectile");
            if (projectile.contains("Damage")) {
                projectile.putFloat("Damage", (float) (projectile.getFloat("Damage") * scale.damage() * kind));
            }
            if (projectile.contains("Speed")) {
                projectile.putFloat("Speed", (float) (projectile.getFloat("Speed") * scale.bulletSpeed()));
            }
        }
        if (!ammo.isEmpty()) {
            override.put("AmmoData", ammo);
        }
        CompoundTag weapon = NtglComponents.getWeaponTag(gun);
        com.cybersicilian.exile_core.compat.guns.NtglGunsmithing.keepBaffle(weapon.getCompound("Gun"), override, g);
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
        List<String> order = order(held);
        order.remove(type(fitting));
        order.add(type(fitting));
        order(held, order);
        return true;
    }

    @Override
    public ItemStack unseat(ItemStack held, ServerPlayer smith) {
        HolderLookup.Provider registries = smith.registryAccess();
        List<ItemStack> on = new ArrayList<>(WeaponStateHelper.getAttachmentItems(held, registries));
        if (on.isEmpty()) {
            return ItemStack.EMPTY;
        }
        List<String> order = order(held);
        ItemStack last = on.getLast();   // a gun seated before the order was kept: NTGL's own order
        for (int i = order.size() - 1; i >= 0; i--) {
            String key = order.get(i);
            ItemStack match = on.stream().filter(s -> key.equals(type(s))).findFirst().orElse(null);
            if (match != null) {
                last = match;
                break;
            }
        }
        on.remove(last);
        WeaponStateHelper.writeAttachments(on, new WeaponData(held, null, registries));
        order.remove(type(last));
        order(held, order);
        return last;
    }

    /** An attachment's type: NTGL's key for it in the gun's attachments compound. */
    private static String type(ItemStack fitting) {
        return fitting.getItem() instanceof IAttachment<?> a ? a.getType().toString() : "";
    }

    /** The types seated on {@code gun}, first seated first, as {@link #ORDER} keeps them. */
    private static List<String> order(ItemStack gun) {
        List<String> out = new ArrayList<>();
        CompoundTag tag = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (Tag t : tag.getList(ORDER, Tag.TAG_STRING)) out.add(t.getAsString());
        return out;
    }

    private static void order(ItemStack gun, List<String> types) {
        ListTag list = new ListTag();
        types.forEach(t -> list.add(StringTag.valueOf(t)));
        CustomData.update(DataComponents.CUSTOM_DATA, gun, tag -> {
            if (types.isEmpty()) tag.remove(ORDER);
            else tag.put(ORDER, list);
        });
    }
}
