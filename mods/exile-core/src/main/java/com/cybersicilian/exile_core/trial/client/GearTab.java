package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TridentItem;

/**
 * The inventory as it stands, beside every item in the game (the creative list, then anything it leaves out): click an
 * item, then the slots it goes in; shift gives a full stack, shift on an item puts it straight in (armour on, the rest in
 * the first empty slot), a right click empties a slot.
 */
final class GearTab implements TrialScreen.Tab {
    private static final int S = 18, WEAPON = 1, ARMOUR = 2, TOOL = 4, FOOD = 8, POTION = 16, CONFIRM_MS = 4000;
    /** Armour slots top to bottom, then the off hand; each with the empty slot's mark. */
    private static final int[] SIDE = {39, 38, 37, 36, 40};
    private static final ResourceLocation[] SIDE_MARKS = {InventoryMenu.EMPTY_ARMOR_SLOT_HELMET, InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE,
            InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS, InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS, InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD};
    private static final String[] HELP = {"Click an item, then slots.", "Shift: a full stack.", "Shift-click an item: straight in.",
            "Click a filled slot: copy it.", "Right-click a slot: empty it."};

    private final Consumer<String> note;
    private final TrialSearch<ItemStack> search = new TrialSearch<>("Find an item, or a mod by its id", GearTab::words, () -> {});
    private final Map<ItemStack, Integer> kinds = new IdentityHashMap<>();
    @Nullable private List<ItemStack> items;
    private List<ListSearch.Filter<ItemStack>> filters = List.of();
    private ItemStack held = ItemStack.EMPTY;
    private long clearAsked;

    GearTab(Consumer<String> note) { this.note = note; }

    @Override
    public String name() { return "Gear"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.IRON_CHESTPLATE); }

    @Override
    public void update(TrialView v) {}

    boolean holding() { return !held.isEmpty(); }

    private static String words(ItemStack s) {
        return s.getHoverName().getString() + " " + BuiltInRegistries.ITEM.getKey(s.getItem());
    }

    /** Every item once, built the first time the tab is drawn. */
    private List<ItemStack> items(LocalPlayer p) {
        if (items != null) return items;
        CreativeModeTabs.tryRebuildTabContents(p.connection.enabledFeatures(), true, p.level().registryAccess());
        List<ItemStack> out = new ArrayList<>();
        Set<Item> seen = new HashSet<>();
        for (ItemStack s : CreativeModeTabs.searchTab().getDisplayItems()) {
            out.add(s);
            seen.add(s.getItem());
        }
        for (Item item : BuiltInRegistries.ITEM) if (item != Items.AIR && seen.add(item)) out.add(new ItemStack(item));
        for (ItemStack s : out) kinds.put(s, kind(p, s));
        filters = List.of(filter("weapon", Items.IRON_SWORD, "Weapons", WEAPON), filter("armour", Items.IRON_CHESTPLATE, "Armour", ARMOUR),
                filter("tool", Items.IRON_PICKAXE, "Tools", TOOL), filter("food", Items.BREAD, "Food", FOOD),
                filter("potion", Items.POTION, "Potions", POTION));
        return items = List.copyOf(out);
    }

    private ListSearch.Filter<ItemStack> filter(String id, Item icon, String name, int bit) {
        return new ListSearch.Filter<>("kind", id, icon, Component.literal(name), s -> (kinds.getOrDefault(s, 0) & bit) != 0);
    }

    private static int kind(LocalPlayer p, ItemStack s) {
        Item item = s.getItem();
        boolean hits = s.getAttributeModifiers().modifiers().stream().anyMatch(e -> e.attribute().value() == Attributes.ATTACK_DAMAGE.value());
        int k = hits || item instanceof ProjectileWeaponItem || item instanceof TridentItem || item instanceof MaceItem ? WEAPON : 0;
        if (p.getEquipmentSlotForItem(s).getType() == EquipmentSlot.Type.HUMANOID_ARMOR) k |= ARMOUR;
        if (s.has(DataComponents.TOOL)) k |= TOOL;
        if (s.has(DataComponents.FOOD)) k |= FOOD;
        if (s.has(DataComponents.POTION_CONTENTS)) k |= POTION;
        return k;
    }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        int iw = 22 + 9 * S;
        inventory(c, p.getInventory(), x, y);
        int hy = y + SIDE.length * S + 6;
        for (String line : HELP) {
            c.g().drawString(c.font(), line, x, hy, TrialUi.MUTED, false);
            hy += 10;
        }
        boolean sure = TrialScreen.now() - clearAsked < CONFIRM_MS;
        TrialUi.button(c, x, hy + 4, sure ? "Sure? Click again" : "Empty the inventory", sure, TrialUi.tip("Every slot emptied",
                "Your own inventory is kept from the first trial change; Restore brings it back."), () -> {
            if (TrialScreen.now() - clearAsked < CONFIRM_MS) {
                TrialScreen.act(Verb.CLEAR);
                clearAsked = 0;
            } else {
                clearAsked = TrialScreen.now();
            }
        });
        browser(c, items(p), x + iw + 10, y, w - iw - 10, h);
        if (!held.isEmpty()) {
            c.g().pose().pushPose();
            c.g().pose().translate(0, 0, 232);
            c.g().renderItem(held, c.mx() - 8, c.my() - 8);
            c.g().pose().popPose();
        }
    }

    private void inventory(TrialUi.Ctx c, Inventory inv, int x, int y) {
        for (int i = 0; i < SIDE.length; i++) slot(c, inv, SIDE[i], x, y + i * S, SIDE_MARKS[i]);
        int gx = x + 22;
        for (int i = 9; i < 36; i++) slot(c, inv, i, gx + (i % 9) * S, y + (i / 9 - 1) * S, null);
        for (int i = 0; i < 9; i++) slot(c, inv, i, gx + i * S, y + 3 * S + 4, null);
    }

    private void slot(TrialUi.Ctx c, Inventory inv, int index, int x, int y, @Nullable ResourceLocation mark) {
        DuskArt.slot(c.g(), x, y, S, S);
        ItemStack s = inv.getItem(index);
        if (s.isEmpty() && mark != null) {
            c.g().setColor(1f, 1f, 1f, 0.35f);
            c.g().blit(x + 1, y + 1, 0, 16, 16, Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(mark));
            c.g().setColor(1f, 1f, 1f, 1f);
        } else {
            c.g().renderItem(s, x + 1, y + 1);
            c.g().renderItemDecorations(c.font(), s, x + 1, y + 1);
        }
        if (c.over(x, y, S, S)) {
            c.g().fill(x + 1, y + 1, x + S - 1, y + S - 1, 0x40FFFFFF);
            if (!s.isEmpty()) c.spots().item = s;
        }
        c.spots().add(x, y, S, S, () -> place(index, s), () -> TrialScreen.gear(index, ItemStack.EMPTY), null);
    }

    private void place(int index, ItemStack there) {
        if (!held.isEmpty()) {
            TrialScreen.gear(index, held.copyWithCount(Screen.hasShiftDown() ? held.getMaxStackSize() : 1));
        } else if (!there.isEmpty()) {
            held = there.copyWithCount(1);
            note.accept("Holding a copy of " + there.getHoverName().getString() + ": click slots to place it, right-click to let go.");
        }
    }

    private void browser(TrialUi.Ctx c, List<ItemStack> all, int x, int y, int w, int h) {
        int top = search.draw(c, x, y, w, all, filters) + 2;
        int cols = Math.max(1, (w - 4) / S), fit = Math.max(1, (y + h - top) / S);
        List<ItemStack> kept = search.kept();
        int lines = (kept.size() + cols - 1) / cols, from = search.from(lines, fit, x, top, w, fit * S);
        for (int r = from; r < Math.min(lines, from + fit); r++) {
            for (int col = 0; col < cols; col++) {
                int i = r * cols + col;
                if (i >= kept.size()) break;
                ItemStack s = kept.get(i);
                int sx = x + col * S, sy = top + (r - from) * S;
                if (c.over(sx, sy, S, S)) {
                    c.g().fill(sx, sy, sx + S, sy + S, TrialUi.HOVER);
                    c.spots().item = s;
                }
                c.g().renderItem(s, sx + 1, sy + 1);
                c.spots().add(sx, sy, S, S, () -> pick(s), null, null);
            }
        }
        TrialUi.bar(c, x + w - 2, top, fit * S, from, fit, lines);
        if (kept.isEmpty()) c.g().drawString(c.font(), "No item fits.", x + 4, top + 4, TrialUi.MUTED, false);
    }

    private void pick(ItemStack s) {
        if (Screen.hasShiftDown()) give(s);
        else held = s.copyWithCount(1);
    }

    /** Straight in: armour to its slot, a shield to an empty off hand, the rest to the first empty slot. */
    private void give(ItemStack s) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        Inventory inv = p.getInventory();
        EquipmentSlot eq = p.getEquipmentSlotForItem(s);
        int slot = eq.getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? 36 + eq.getIndex()
                : eq == EquipmentSlot.OFFHAND && inv.getItem(40).isEmpty() ? 40 : inv.getFreeSlot();
        if (slot < 0) note.accept("No empty slot: right-click one to empty it.");
        else TrialScreen.gear(slot, s.copyWithCount(s.getMaxStackSize()));
    }

    @Override
    public void blur() { search.blur(); }

    @Override
    public boolean key(int key, int scan, int mods) { return search.key(key, scan, mods); }

    @Override
    public boolean typed(char ch, int mods) { return search.typed(ch, mods); }

    @Override
    public boolean scrolled(double mx, double my, double dy) { return search.scrolled(mx, my, dy); }

    @Override
    public boolean missed(int button) {
        if (button != 1 || held.isEmpty()) return false;
        held = ItemStack.EMPTY;
        return true;
    }

    @Override
    public boolean escape() {
        if (held.isEmpty()) return false;
        held = ItemStack.EMPTY;
        return true;
    }
}
