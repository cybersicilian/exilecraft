package com.matthewperiut.clay.upgrade;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.soldier.SoldierDollEntity;
import com.matthewperiut.clay.network.SyncUpgradesPayload;
import com.matthewperiut.clay.upgrade.armor.SoldierLeatherUpgrade;
import com.matthewperiut.clay.upgrade.extension.SoldierFlintUpgrade;
import com.matthewperiut.clay.upgrade.extension.SoldierWoolUpgrade;
import com.matthewperiut.clay.upgrade.hand.SoldierStickUpgrade;
import com.matthewperiut.clay.upgrade.misc.SoldierGlowstoneUpgrade;
import com.matthewperiut.clay.upgrade.misc.SoldierGoldIngotUpgrade;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The fixed set of soldier upgrades and the rules for adding and removing them. Upstream kept these in an
 * Architectury registry; nothing else registers upgrades, so a plain table keyed by upstream's ids does the job.
 */
public final class Upgrades {
    public static final String NBT_LIST = "soldier_upgrades";
    public static final String NBT_ID = "soldier_upgrades_id";

    public static final ISoldierUpgrade STICK = new SoldierStickUpgrade();
    public static final ISoldierUpgrade GLOWSTONE = new SoldierGlowstoneUpgrade();
    public static final ISoldierUpgrade FLINT = new SoldierFlintUpgrade();
    public static final ISoldierUpgrade WOOL = new SoldierWoolUpgrade();
    public static final ISoldierUpgrade LEATHER = new SoldierLeatherUpgrade();
    public static final ISoldierUpgrade GOLD_INGOT = new SoldierGoldIngotUpgrade();

    private static final Map<ResourceLocation, ISoldierUpgrade> BY_ID;
    private static final Map<Item, ISoldierUpgrade> BY_ITEM;

    static {
        Map<ResourceLocation, ISoldierUpgrade> byId = new LinkedHashMap<>();
        Map<Item, ISoldierUpgrade> byItem = new LinkedHashMap<>();
        for (ISoldierUpgrade upgrade : List.of(STICK, GLOWSTONE, FLINT, WOOL, LEATHER, GOLD_INGOT)) {
            byId.put(upgrade.getUpgradeIdentifier(), upgrade);
            byItem.put(upgrade.getUpgradeItem().getItem(), upgrade);
        }
        BY_ID = Collections.unmodifiableMap(byId);
        BY_ITEM = Collections.unmodifiableMap(byItem);
    }

    private Upgrades() {
    }

    public static ISoldierUpgrade byId(ResourceLocation id) {
        return BY_ID.get(id);
    }

    /** The upgrade this stack grants. Any wool counts as the wool upgrade (upstream only matched white wool). */
    public static ISoldierUpgrade byItem(ItemStack stack) {
        ISoldierUpgrade upgrade = BY_ITEM.get(stack.getItem());
        return upgrade == null && stack.is(ItemTags.WOOL) ? WOOL : upgrade;
    }

    public static boolean canApply(SoldierDollEntity soldier, ItemStack stack) {
        ISoldierUpgrade upgrade = byItem(stack);
        return upgrade != null && upgrade.canUpgrade(stack, soldier);
    }

    /** Gives the soldier the upgrade this stack grants; true when it took. */
    public static boolean apply(SoldierDollEntity soldier, ItemStack stack) {
        ISoldierUpgrade upgrade = byItem(stack);
        if (upgrade == null || !upgrade.canUpgrade(stack, soldier)) {
            return false;
        }
        soldier.addUpgrade(upgrade, new CompoundTag());
        upgrade.onAdd(soldier);
        if (upgrade.shouldSyncToClient()) {
            SyncUpgradesPayload.send(soldier, true, upgrade);
        }
        return true;
    }

    public static void remove(SoldierDollEntity soldier, ISoldierUpgrade upgrade) {
        upgrade.onRemove(soldier);
        soldier.removeUpgrade(upgrade);
        for (ISoldierUpgrade dependent : List.copyOf(soldier.upgrades())) {
            if (dependent.dependsOn() == upgrade && soldier.upgrades().contains(dependent)) {
                remove(soldier, dependent);
            }
        }
        if (upgrade.shouldSyncToClient()) {
            SyncUpgradesPayload.send(soldier, false, upgrade);
        }
    }

    public static void read(SoldierDollEntity soldier, CompoundTag tag) {
        ResourceLocation id = ResourceLocation.tryParse(tag.getString(NBT_ID));
        ISoldierUpgrade upgrade = id == null ? null : byId(id);
        if (upgrade == null) {
            ClayMod.LOGGER.warn("Soldier {} has an unknown upgrade {}", soldier.getUUID(), tag.getString(NBT_ID));
            return;
        }
        soldier.addUpgrade(upgrade, new CompoundTag());
        upgrade.readCustomNBTData(soldier, tag);
        upgrade.onLoad(soldier);
    }

    public static CompoundTag write(SoldierDollEntity soldier, ISoldierUpgrade upgrade) {
        CompoundTag tag = new CompoundTag();
        tag.putString(NBT_ID, upgrade.getUpgradeIdentifier().toString());
        upgrade.writeCustomNBTData(soldier, tag);
        return tag;
    }
}
