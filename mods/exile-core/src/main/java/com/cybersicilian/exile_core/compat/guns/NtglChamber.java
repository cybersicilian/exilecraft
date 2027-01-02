package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.Ammo;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.gear.AmmoSlots;
import com.cybersicilian.exile_core.skills.GunsmithingPerks;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.data.holders.AmmoHolder;
import com.nukateam.ntgl.common.data.holders.FireMode;
import com.nukateam.ntgl.common.data.holders.WeaponMode;
import com.nukateam.ntgl.common.event.GunFireEvent;
import com.cybersicilian.exile_core.skills.HandCosts;
import com.nukateam.ntgl.common.util.managers.ProjectileManager;
import com.nukateam.ntgl.common.util.util.WeaponModifierHelper;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.common.NeoForge;

/** Manual reloads use NTGL's active type and capacity. Never convert a cell or a magazine into singles. */
public final class NtglChamber {
    private NtglChamber() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(NtglChamber::fired);
    }

    private static WeaponData data(ServerPlayer p,ItemStack gun) {
        return new WeaponData(gun,p).setWeaponMode(WeaponMode.PRIMARY);
    }

    public static boolean ordinary(ItemStack gun) {
        return com.cybersicilian.exile_core.event.CombatEvents.isGun(gun) && NtglPerks.weapon(gun);
    }

    private static boolean single(AmmoHolder holder, ItemStack round) {
        return holder != null && holder.canReturnAmmo() && !round.isEmpty() && holder.isAcceptable(round)
                && holder.getId().equals(BuiltInRegistries.ITEM.getKey(round.getItem())) && holder.getValue(round)==1;
    }

    private static ItemStack loose(AmmoHolder holder) {
        if (holder==null || !holder.canReturnAmmo()) return ItemStack.EMPTY;
        var out = new ItemStack(BuiltInRegistries.ITEM.get(holder.getId()));
        return single(holder,out) ? out : ItemStack.EMPTY;
    }

    public static String contents(ServerPlayer p,ItemStack gun) {
        var d = data(p,gun);
        var ammo = WeaponStateHelper.getCurrentAmmo(d);
        if (ammo==null || WeaponStateHelper.isAmmoIgnored(d)) return "No magazine";
        var item = BuiltInRegistries.ITEM.get(ammo.getId());
        return WeaponStateHelper.getAmmoCount(d)+"/"+WeaponModifierHelper.getMaxAmmo(d)+" "+
                (item==Items.AIR ? ammo.getId().getPath() : item.getDescription().getString());
    }

    public static boolean multiple(ServerPlayer p,ItemStack gun) {
        var d = data(p,gun);
        return !WeaponStateHelper.isAmmoIgnored(d) && WeaponModifierHelper.getAmmoItems(d).stream()
                .filter(a -> !loose(a).isEmpty()).limit(2).count()==2;
    }

    public static boolean canSwap(ServerPlayer p,ItemStack gun,ItemStack other) {
        if (other.isEmpty()) return false;
        var d = data(p,gun);
        var current = WeaponStateHelper.getCurrentAmmo(d);
        int count = WeaponStateHelper.getAmmoCount(d);
        return !WeaponStateHelper.isAmmoIgnored(d) && count>=0 && count<=1 && current!=null
                && WeaponModifierHelper.getMaxAmmo(d)>=1 && (count==0 || !loose(current).isEmpty())
                && WeaponModifierHelper.getAmmoItems(d).stream().anyMatch(a -> !a.getId().equals(current.getId()) && single(a,other));
    }

    public static boolean swap(ServerPlayer p,ItemStack gun,ItemStack other) {
        if (!canSwap(p,gun,other)) return false;
        var d = data(p,gun);
        var old = WeaponStateHelper.getCurrentAmmo(d);
        var refund = WeaponStateHelper.getAmmoCount(d)==1 ? loose(old) : ItemStack.EMPTY;
        WeaponStateHelper.setCurrentAmmo(d,BuiltInRegistries.ITEM.getKey(other.getItem()));
        if (!single(WeaponStateHelper.getCurrentAmmo(d),other)) {
            WeaponStateHelper.setCurrentAmmo(d,old.getId());
            return false;
        }
        WeaponStateHelper.setAmmoCount(d,1);
        other.consume(1,p);
        if (!refund.isEmpty() && !p.isCreative() && !p.addItem(refund)) p.drop(refund,false);
        return true;
    }

    private static boolean room(WeaponData d) {
        return !WeaponStateHelper.isAmmoIgnored(d) && !WeaponStateHelper.isWeaponFull(d)
                && WeaponStateHelper.getAmmoCount(d)>=0;
    }

    public static boolean canWrap(ServerPlayer p,ItemStack gun,ItemStack round) {
        var d = data(p,gun);
        return room(d) && single(WeaponStateHelper.getCurrentAmmo(d),round)
                && (Firearms.wrapped(round) || p.getInventory().items.stream().anyMatch(RoleMaterials::blankSheet));
    }

    public static boolean wrap(ServerPlayer p,ItemStack gun,ItemStack round) {
        if (!canWrap(p,gun,round)) return false;
        if (!Firearms.wrapped(round)) {
            var paper=p.getInventory().items.stream().filter(RoleMaterials::blankSheet).findFirst().orElse(ItemStack.EMPTY);
            if (paper.isEmpty()) return false;
            paper.consume(1,p);
        }
        chamber(p,data(p,gun),round);
        return true;
    }

    private static void chamber(ServerPlayer p,WeaponData d,ItemStack round) {
        WeaponStateHelper.setAmmoCount(d,WeaponStateHelper.getAmmoCount(d)+1);
        round.consume(1,p);
    }

    public static boolean canTwin(ServerPlayer p,ItemStack gun) {
        var d = data(p,gun);
        return !WeaponStateHelper.isAmmoIgnored(d) && WeaponModifierHelper.getMaxAmmo(d)>=2
                && WeaponModifierHelper.getAmmoPerShot(d)==1;
    }

    /** NTGL posts after the first round has left and its ammunition is debited. Never pair an existing volley. */
    private static void fired(GunFireEvent.Post e) {
        if (e.isClient() || !(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        var gun = e.getStack();
        if (!ordinary(gun)) return;
        var settings = gun.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
        var d = data(p,gun);
        if (settings.getString(GunsmithingPerks.LOAD_KEY).equals("heavy")) GunsmithingPerks.wear(gun);
        if (settings.getBoolean(GunsmithingPerks.TWIN_KEY)
                && WeaponStateHelper.getAmmoCount(d)>0 && WeaponStateHelper.getFireMode(d)!=FireMode.MULTI
                && canTwin(p,gun) && !(p.isShiftKeyDown() && p.getOffhandItem().isEmpty() && gun.is(NtglPerks.REVOLVERS)
                && NtglPerks.fanReady(p,gun))) twin(p,gun,d);
        int turns = settings.getInt(GunsmithingPerks.WIND);
        if (turns<=0 || !settings.getBoolean(GunsmithingPerks.CLOCKWORK_KEY)
                || !room(d)) return;
        var ammo = WeaponStateHelper.getCurrentAmmo(d);
        if (ammo == null) return;
        int space = WeaponModifierHelper.getMaxAmmo(d) - WeaponStateHelper.getAmmoCount(d);
        java.util.function.Predicate<ItemStack> fits = s -> {
            if (!HandCosts.stock(s)) return false;
            if (single(ammo,s)) return true;
            // A Blazegun burns a whole fuel item. Never turn leftover fuel into a loose round.
            if (!ammo.getId().toString().equals("cgs:burnable") || !ammo.isAcceptable(s)
                    || s.hasCraftingRemainingItem()) return false;
            int value = ammo.getValue(s);
            return value > 0 && value <= space;
        };
        var reserve = AmmoSlots.projectile(p,Ammo.Kind.BULLETS,fits);
        if (reserve.isEmpty())
            reserve = p.getInventory().items.stream().filter(fits).findFirst().orElse(ItemStack.EMPTY);
        if (reserve.isEmpty()) return;
        WeaponStateHelper.setAmmoCount(d,WeaponStateHelper.getAmmoCount(d)+ammo.getValue(reserve));
        reserve.consume(1,p);
        CustomData.update(DataComponents.CUSTOM_DATA,gun,t -> t.putInt(GunsmithingPerks.WIND,turns-1));
    }

    private static void twin(ServerPlayer p,ItemStack gun,WeaponData d) {
        if (gun.isDamageableItem() && gun.getDamageValue()>=gun.getMaxDamage()) return;
        var factory = ProjectileManager.getInstance().getFactory(d);
        if (factory==null) return;
        int count = Math.min(32,WeaponModifierHelper.getProjectileAmount(d));
        boolean spent = false;
        for (int i=0; i<count; i++) {
            var next = factory.create(p.serverLevel(),d);
            if (next==null) break;
            next.setWeapon(gun);
            if (!p.serverLevel().addFreshEntity(next)) break;
            if (!spent) {
                if (!p.isCreative()) WeaponStateHelper.setAmmoCount(d,WeaponStateHelper.getAmmoCount(d)-1);
                GunsmithingPerks.wear(gun);
                if ("heavy".equals(gun.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag()
                        .getString(GunsmithingPerks.LOAD_KEY))) GunsmithingPerks.wear(gun);
                spent = true;
            }
        }
    }
}
