package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FeatKit;
import com.cybersicilian.exile_core.skills.FieldShots;
import com.cybersicilian.exile_core.skills.GunsmithingPerks;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.fml.ModList;

/** Common gun operations. Optional mods own their magazine format and ammunition rules. */
public final class Firearms {
    private Firearms() {}
    static final TagKey<Item> SIDEARMS = tag("sidearms"), REVOLVERS = tag("revolvers");

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "weapons/" + path));
    }

    public static void init() {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Firearms::onSwitch);
    }

    private static final java.util.Map<ServerPlayer,Integer> SELECTED = new java.util.WeakHashMap<>();

    /** A change of the selected slot while sprinting is an intentional draw. Picking up an item is not. */
    private static void onSwitch(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        int selected = p.getInventory().selected;
        Integer previous = SELECTED.put(p,selected);
        if (previous == null || previous == selected || p.tickCount < 40 || !p.isSprinting() || !p.isAlive()
                || p.isSpectator() || p.isUsingItem() || p.containerMenu != p.inventoryMenu) return;
        ItemStack held = p.getMainHandItem();
        if (!held.is(SIDEARMS) || !supported(held) || !NicheActs.real(p) || !ExileSkills.has(p,"gunnery.snap_shot") || !loaded(p,held)) return;
        if (iron(held)) IronsPerks.draw(p);
        else NtglPerks.shoot(p,net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    static void secondGun(ServerPlayer p) {
        if (!supported(p.getMainHandItem()) || !supported(p.getOffhandItem())) return;
        if (iron(p.getOffhandItem())) IronsPerks.secondGun(p);
        else if (iron(p.getMainHandItem()) && loaded(p,p.getOffhandItem()))
            NtglPerks.shoot(p,net.minecraft.world.InteractionHand.OFF_HAND);
    }

    static void offHandCost(ServerPlayer p) {
        if (supported(p.getMainHandItem()) && !ExileSkills.has(p,"gunnery.two_guns"))
            com.cybersicilian.exile_core.stamina.Stamina.spend(p,4);
    }

    static boolean iron(ItemStack gun) {
        return ModList.get().isLoaded("irons_artifice") && IronsPerks.weapon(gun);
    }

    static boolean ntgl(ItemStack gun) {
        return ModList.get().isLoaded("ntgl") && NtglPerks.weapon(gun);
    }

    public static boolean supported(ItemStack gun) {
        return CombatEvents.isGun(gun) && (iron(gun) || ntgl(gun));
    }

    public static boolean sidearm(ItemStack gun) { return gun.is(SIDEARMS); }

    public static boolean loaded(ServerPlayer p, ItemStack gun) {
        return iron(gun) ? IronsPerks.count(gun) > 0 : ntgl(gun) && NtglPerks.loaded(gun,p);
    }

    public static boolean unload(ServerPlayer p, ItemStack gun) {
        return iron(gun) ? IronsPerks.unload(p,gun) : ntgl(gun) && NtglPerks.unload(gun,p);
    }

    public static boolean canFan(ServerPlayer p, ItemStack gun) {
        return gun.is(REVOLVERS) && (iron(gun) ? IronsPerks.count(gun)>1 : ntgl(gun) && NtglPerks.canFan(p,gun));
    }

    public static double shotSpeed(ServerPlayer p, ItemStack gun) {
        if (!loaded(p,gun)) return 0;
        return iron(gun) ? IronsPerks.speed(p,gun) : NtglPerks.shotSpeed(p,gun);
    }

    public static String contents(ServerPlayer p, ItemStack gun) {
        return iron(gun) ? IronsPerks.contents(gun) : NtglChamber.contents(p,gun);
    }

    public static boolean canTwin(ServerPlayer p, ItemStack gun) {
        return iron(gun) ? IronsPerks.capacity(gun) >= 2 : ntgl(gun) && NtglChamber.canTwin(p,gun);
    }

    public static boolean multiple(ServerPlayer p, ItemStack gun) {
        return ntgl(gun) && NtglChamber.multiple(p,gun);
    }

    public static boolean canSwap(ServerPlayer p, ItemStack gun, ItemStack other) {
        return ntgl(gun) && NtglChamber.canSwap(p,gun,other);
    }

    public static boolean swap(ServerPlayer p, ItemStack gun, ItemStack other) {
        return ntgl(gun) && NtglChamber.swap(p,gun,other);
    }

    public static boolean canWrap(ServerPlayer p, ItemStack gun, ItemStack round) {
        return iron(gun) ? IronsPerks.canWrap(p,gun,round) : ntgl(gun) && NtglChamber.canWrap(p,gun,round);
    }

    public static boolean wrap(ServerPlayer p, ItemStack gun, ItemStack round) {
        return iron(gun) ? IronsPerks.wrap(p,gun,round) : ntgl(gun) && NtglChamber.wrap(p,gun,round);
    }

    static boolean wrapped(ItemStack round) {
        return round.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag()
                .getBoolean(GunsmithingPerks.PAPER_KEY) || BuiltInRegistries.ITEM.getKey(round.getItem()).getPath().startsWith("paper_");
    }

    public static boolean wetRisk(LivingEntity shooter, ItemStack gun) {
        if (!BuiltInRegistries.ITEM.getKey(gun.getItem()).getPath().equals("flintlock")
                || !supported(gun) || !FeatKit.wetGear(shooter)) return false;
        if (shooter instanceof ServerPlayer p && NicheActs.real(p) && ExileSkills.has(p,"gunsmithing.percussion_lock")) return false;
        if (shooter.getOffhandItem().is(com.cybersicilian.exile_core.explosive.Explosives.SLOW_MATCH.get())) return false;
        return !FieldShots.primed(gun);
    }
}
