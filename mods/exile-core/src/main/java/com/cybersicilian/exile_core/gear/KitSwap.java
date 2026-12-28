package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hints.GameplayDiscovery;
import com.cybersicilian.exile_core.vanity.VanityContainer;
import com.cybersicilian.exile_core.vanity.VanityItems;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Kit swap at an armour stand (#2192; Ian's card, 2026-12-04: Terraria's loadouts as a thing in the world). Sneak-use
 * any armour stand with an empty hand and your kit trades places with the stand's, both ways at once: the four armour
 * pieces (worn on the stand, where they show), every accessory slot the accessory mod gives you (the pool, the shield,
 * the back, ammo; {@link Slots}) and your vanity rows with their dyes. The stand keeps its accessories and vanity in its
 * own data, one kit per stand, so a hall of stands is a loadout room. A piece your body can't wear where the stand holds
 * it (a barred vanity place, a slot you haven't opened) stays on the stand, and yours stays on you, so nothing is ever
 * lost or made twice. A stand broken with a kit on it drops the whole kit.
 */
public final class KitSwap {
    /** The stand's own data: its accessories by slot kind, and its vanity rows. */
    static final String KIT = "exile_kit", ACCESSORIES = "accessories", VANITY = "vanity";
    /** The mirage brew's double ({@code alchemy/AlchemyInstants}): an armour stand that is no stand. */
    private static final String MIRAGE = "exile_core.mirage";
    private static final EquipmentSlot[] ARMOUR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /** The accessory mod's slots, read and written by kind and index. Set once by its compat; none without one. */
    public interface Slots {
        /** The slot kinds a kit carries for {@code player} (all but the hidden machinery ones). */
        List<String> kinds(Player player);

        int size(Player player, String kind);

        ItemStack get(Player player, String kind, int index);

        void set(Player player, String kind, int index, ItemStack stack);

        /** Whether {@code stack} may be worn there by {@code player}. */
        boolean fits(Player player, String kind, int index, ItemStack stack);
    }

    private static volatile Slots slots = null;

    public static void provide(Slots s) { slots = s; }

    /** The accessory mod's slots, or null without one (boss-trial loadouts read and write them too, #2076). */
    public static @Nullable Slots slots() { return slots; }

    @SubscribeEvent
    public void use(PlayerInteractEvent.EntityInteractSpecific event) {
        Player player = event.getEntity();
        if (!(event.getTarget() instanceof ArmorStand stand) || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty() || stand.isMarker() || stand.getTags().contains(MIRAGE)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getHand() != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer sp)) return;
        swap(sp, stand);
        Cue.took((ServerLevel) sp.level(), stand.blockPosition());
    }

    /** A stand broken (not unloaded) with a kit on it: the kit's accessories and vanity drop where it stood. */
    @SubscribeEvent
    public void broken(EntityLeaveLevelEvent event) {
        Entity e = event.getEntity();
        if (!(e instanceof ArmorStand stand) || e.level().isClientSide || e.getRemovalReason() != Entity.RemovalReason.KILLED) return;
        CompoundTag kit = stand.getPersistentData().getCompound(KIT);
        HolderLookup.Provider reg = e.registryAccess();
        CompoundTag acc = kit.getCompound(ACCESSORIES);
        for (String kind : acc.getAllKeys()) for (ItemStack s : read(acc.getList(kind, Tag.TAG_COMPOUND), reg)) drop(stand, s);
        for (ItemStack s : read(kit.getList(VANITY, Tag.TAG_COMPOUND), reg)) drop(stand, s);
        stand.getPersistentData().remove(KIT);
    }

    /** Trades {@code player}'s kit with the one {@code stand} holds. */
    public static void swap(ServerPlayer player, ArmorStand stand) {
        boolean swapped = false;
        for (EquipmentSlot slot : ARMOUR) {
            ItemStack mine = player.getItemBySlot(slot), its = stand.getItemBySlot(slot);
            if (mine.isEmpty() && its.isEmpty() || !its.isEmpty() && !its.canEquip(slot, player)) continue;
            if (!player.isCreative() && EnchantmentHelper.has(mine, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            player.setItemSlot(slot, its);
            stand.setItemSlot(slot, mine);
            swapped = true;
        }
        HolderLookup.Provider reg = player.registryAccess();
        CompoundTag kit = stand.getPersistentData().getCompound(KIT);
        Slots s = slots;
        if (s != null) {
            CompoundTag acc = kit.getCompound(ACCESSORIES);
            for (String kind : s.kinds(player)) {
                List<ItemStack> held = read(acc.getList(kind, Tag.TAG_COMPOUND), reg);
                for (int i = 0; i < s.size(player, kind); i++) {
                    while (held.size() <= i) held.add(ItemStack.EMPTY);
                    ItemStack mine = s.get(player, kind, i), its = held.get(i);
                    if (mine.isEmpty() && its.isEmpty() || !its.isEmpty() && !s.fits(player, kind, i, its)) continue;
                    s.set(player, kind, i, its);
                    held.set(i, mine);
                    swapped = true;
                }
                acc.put(kind, write(held, reg));
            }
            kit.put(ACCESSORIES, acc);
        }
        VanityContainer vanity = new VanityContainer(player, () -> false);
        List<ItemStack> looks = read(kit.getList(VANITY, Tag.TAG_COMPOUND), reg);
        for (int i = 0; i < VanityItems.SIZE; i++) {
            while (looks.size() <= i) looks.add(ItemStack.EMPTY);
            ItemStack mine = vanity.getItem(i), its = looks.get(i);
            if (mine.isEmpty() && its.isEmpty() || !its.isEmpty() && !vanity.canPlaceItem(i, its)) continue;
            vanity.setItem(i, its);
            looks.set(i, mine);
            swapped = true;
        }
        kit.put(VANITY, write(looks, reg));
        stand.getPersistentData().put(KIT, kit);
        if (swapped) GameplayDiscovery.LOADOUT.record(player);
    }

    /** Stacks from a list where each sits at its own index; a gap is an empty stack. */
    public static List<ItemStack> read(ListTag list, HolderLookup.Provider reg) {
        List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < list.size(); i++) out.add(ItemStack.parseOptional(reg, list.getCompound(i)));
        return out;
    }

    public static ListTag write(List<ItemStack> stacks, HolderLookup.Provider reg) {
        ListTag out = new ListTag();
        for (ItemStack s : stacks) out.add(s.isEmpty() ? new CompoundTag() : s.save(reg));
        return out;
    }

    private static void drop(ArmorStand stand, ItemStack s) {
        if (!s.isEmpty()) Block.popResource(stand.level(), stand.blockPosition(), s);
    }
}
