package com.cybersicilian.exile_core.pickpocket;

import static com.cybersicilian.exile.rules.pickpocket.PickpocketRules.POCKETS;

import com.cybersicilian.exile.rules.pickpocket.PickpocketRules;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import com.cybersicilian.exile_core.progress.CutItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/**
 * What a mark carries (#1430). {@value PickpocketRules#POCKETS} pockets, kept in the mark's persistent data under
 * {@code exile_pockets}, filled from the loot table {@code <entity namespace>:pickpocket/<entity path>} (a townsperson's
 * {@code exile_commons:pickpocket/townsperson}, a skeleton's {@code minecraft:pickpocket/skeleton}) and topped up a day
 * after the last fill, so pockets are finite. A hostile's two hands follow its pockets, slots
 * {@value PickpocketRules#POCKETS} and {@code POCKETS + 1}: a zombie's held item is liftable. A boss (Master Thief) has
 * one pocket, one roll of its own drops, filled once and never again.
 */
final class Pockets {
    private Pockets() {}

    static final String KEY = "exile_pockets";
    static final int HANDS = 2;

    /** The pocket view: {@link PickpocketRules#POCKETS} pockets, then the hands for a hostile. Fills them first. */
    static List<ItemStack> view(ServerLevel level, LivingEntity mark, Mark kind, ServerPlayer thief) {
        List<ItemStack> out = stored(level, mark, kind, thief);
        if (kind == Mark.HOSTILE) {
            out.add(liftable(mark.getItemBySlot(EquipmentSlot.MAINHAND)).copy());
            out.add(liftable(mark.getItemBySlot(EquipmentSlot.OFFHAND)).copy());
        }
        return out;
    }

    /** A hand's item as the thief sees it: empty when the pack cuts it (a skeleton's vanilla bow stays its own). */
    private static ItemStack liftable(ItemStack held) {
        return CutItems.cut(held) ? ItemStack.EMPTY : held;
    }

    static int hands(Mark kind) {
        return kind == Mark.HOSTILE ? HANDS : 0;
    }

    /** Takes what is in slot {@code i} out of the mark (a pocket or a hand); empty when there is nothing. */
    static ItemStack take(ServerLevel level, LivingEntity mark, Mark kind, int i) {
        if (i >= POCKETS) {
            if (kind != Mark.HOSTILE || i >= POCKETS + HANDS) return ItemStack.EMPTY;
            EquipmentSlot hand = i == POCKETS ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            ItemStack held = liftable(mark.getItemBySlot(hand));
            if (!held.isEmpty()) mark.setItemSlot(hand, ItemStack.EMPTY);
            return held;
        }
        List<ItemStack> pockets = read(level.registryAccess(), mark);
        if (i < 0 || i >= pockets.size()) return ItemStack.EMPTY;
        ItemStack out = pockets.set(i, ItemStack.EMPTY);
        write(level.registryAccess(), mark, pockets, filled(mark));
        return out;
    }

    /** Slips {@code stack} into the first empty pocket; false when every pocket is full. */
    static boolean put(ServerLevel level, LivingEntity mark, ItemStack stack) {
        List<ItemStack> pockets = read(level.registryAccess(), mark);
        for (int i = 0; i < pockets.size(); i++) {
            if (pockets.get(i).isEmpty()) {
                pockets.set(i, stack);
                write(level.registryAccess(), mark, pockets, filled(mark));
                return true;
            }
        }
        return false;
    }

    /** Whether a pocket is free for a plant. */
    static boolean roomFor(ServerLevel level, LivingEntity mark) {
        return read(level.registryAccess(), mark).stream().anyMatch(ItemStack::isEmpty);
    }

    /** The pockets, topped up from the mark's table when a day has passed since the last fill. */
    private static List<ItemStack> stored(ServerLevel level, LivingEntity mark, Mark kind, ServerPlayer thief) {
        HolderLookup.Provider reg = level.registryAccess();
        List<ItemStack> pockets = read(reg, mark);
        long now = level.getGameTime();
        if (!PickpocketRules.refill(filled(mark), now)) return pockets;
        List<ItemStack> rolled = roll(level, mark, kind, thief);
        int r = 0;
        for (int i = 0; i < pockets.size() && r < rolled.size(); i++) {
            if (pockets.get(i).isEmpty()) pockets.set(i, rolled.get(r++));
        }
        // a boss is robbed once: it never refills
        write(reg, mark, pockets, kind == Mark.BOSS ? Long.MAX_VALUE : now);
        return pockets;
    }

    /**
     * Takes everything the pockets hold (filled first when due) and leaves them empty: a fallen mark's pockets turned
     * out by Looting (#1501). A boss's one pocket is still filled only once.
     */
    static List<ItemStack> empty(ServerLevel level, LivingEntity mark, Mark kind, ServerPlayer thief) {
        List<ItemStack> out = new ArrayList<>(stored(level, mark, kind, thief));
        out.removeIf(ItemStack::isEmpty);
        List<ItemStack> none = new ArrayList<>();
        for (int i = 0; i < POCKETS; i++) none.add(ItemStack.EMPTY);
        write(level.registryAccess(), mark, none, filled(mark));
        return out;
    }

    /** The table a mark's pockets fill from: {@code <entity namespace>:pickpocket/<entity path>}. */
    static ResourceKey<LootTable> table(LivingEntity mark) {
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(mark.getType());
        return ResourceKey.create(Registries.LOOT_TABLE,
                ResourceLocation.fromNamespaceAndPath(type.getNamespace(), "pickpocket/" + type.getPath()));
    }

    private static List<ItemStack> roll(ServerLevel level, LivingEntity mark, Mark kind, ServerPlayer thief) {
        ResourceKey<LootTable> key = kind == Mark.BOSS ? mark.getLootTable() : table(mark);
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, mark)
                .withParameter(LootContextParams.ORIGIN, mark.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().playerAttack(thief))
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, thief)
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, thief)
                .withLuck(thief.getLuck())
                .create(LootContextParamSets.ENTITY);
        List<ItemStack> drops = new ArrayList<>(level.getServer().reloadableRegistries().getLootTable(key).getRandomItems(params));
        drops.removeIf(ItemStack::isEmpty);
        if (kind == Mark.BOSS && drops.size() > 1) return List.of(drops.get(level.random.nextInt(drops.size())));
        return drops;
    }

    private static long filled(LivingEntity mark) {
        CompoundTag t = mark.getPersistentData().getCompound(KEY);
        return t.contains("filled") ? t.getLong("filled") : -1;
    }

    static List<ItemStack> read(HolderLookup.Provider reg, LivingEntity mark) {
        List<ItemStack> out = new ArrayList<>();
        ListTag items = mark.getPersistentData().getCompound(KEY).getList("items", Tag.TAG_COMPOUND);
        for (int i = 0; i < POCKETS; i++) out.add(i < items.size() ? ItemStack.parseOptional(reg, items.getCompound(i)) : ItemStack.EMPTY);
        return out;
    }

    private static void write(HolderLookup.Provider reg, LivingEntity mark, List<ItemStack> pockets, long filled) {
        ListTag items = new ListTag();
        for (ItemStack s : pockets) items.add(s.saveOptional(reg));
        CompoundTag t = new CompoundTag();
        t.put("items", items);
        t.putLong("filled", filled);
        mark.getPersistentData().put(KEY, t);
    }
}
