package com.cybersicilian.exile_core.vanity;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.vanity.VanityContainer.VanitySlot;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.dye.DyeSlot;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The inventory gains the vanity and dye slots without moving vanilla's, and so does survival's; vanity shows over
 * armour unless its row is hidden; the places beside the armour take their own clothes; a banner becomes a cloak, and
 * shears recut it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class VanityGameTest {
    private VanityGameTest() {}

    @GameTest(template = "empty")
    public static void theInventoryHasVanitySlotsAfterVanillas(GameTestHelper helper) {
        InventoryMenu menu = helper.makeMockPlayer(GameType.SURVIVAL).inventoryMenu;
        int vanilla = Vanity.OFFHAND_INDEX + 1;
        helper.assertTrue(menu.slots.size() == vanilla + VanityItems.SIZE, "menu has " + menu.slots.size() + " slots");
        for (int i = 0; i < vanilla; i++) helper.assertFalse(menu.slots.get(i) instanceof VanitySlot, "vanilla slot " + i + " kept");
        for (int i = vanilla; i < vanilla + VanityItems.PLACES; i++) helper.assertTrue(menu.slots.get(i) instanceof VanitySlot, "slot " + i + " is vanity");
        for (int i = vanilla + VanityItems.PLACES; i < menu.slots.size(); i++) helper.assertTrue(menu.slots.get(i) instanceof DyeSlot, "slot " + i + " is a dye slot");
        Slot offhand = menu.slots.get(Vanity.OFFHAND_INDEX);
        helper.assertTrue(offhand.x == Vanity.OFFHAND_X && offhand.y == Vanity.BOTTOM_Y, "offhand moved below the grid");
        helper.succeed();
    }

    /**
     * Survival's inventory (#1564) carries the vanity and dye slots last, and shift-clicks them like vanilla's: a dye
     * from the hotbar to the first empty dye slot (the head's is taken, so the chest's), a cloak to the back, a
     * vanity-only cosmetic to its place (when the dev run has one: the tag's items come from other mods), and gear never
     * into a vanity place; out of a dye slot back to the bag.
     */
    @GameTest(template = "empty")
    public static void theSurvivalInventoryShiftClicksLooksAndDyes(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        VanityItems items = player.getData(Vanity.ITEMS.get());
        items.set(VanityItems.dyeIndex(Place.HEAD), new ItemStack(Items.BLUE_DYE));
        Inventory inv = player.getInventory();
        inv.setItem(0, new ItemStack(Items.RED_DYE, 3));
        inv.setItem(1, CloakItem.of(DyeColor.GREEN));
        inv.setItem(2, new ItemStack(Items.IRON_HELMET));
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
        ExileInventoryMenu menu = new ExileInventoryMenu(0, inv, List.of());
        int first = menu.slots.size() - VanityItems.SIZE;
        helper.assertTrue(menu.slots.get(first) instanceof VanitySlot && menu.slots.get(menu.slots.size() - 1) instanceof DyeSlot,
                "the vanity and dye slots come last");

        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
        helper.assertTrue(items.dye(Place.CHEST).is(Items.RED_DYE) && items.dye(Place.CHEST).getCount() == 1, "one red dye in the chest row");
        helper.assertTrue(inv.getItem(0).getCount() == 2, "the rest stay in the hotbar");
        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 1);
        helper.assertTrue(Vanity.cape(player).is(Vanity.CLOAK.get()) && inv.getItem(1).isEmpty(), "the cloak went on the back");
        menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 2);
        helper.assertTrue(items.get(Place.HEAD).isEmpty(), "a helmet never shift-clicks into the vanity head");
        BuiltInRegistries.ITEM.getTag(Vanity.VANITY_ONLY).flatMap(t -> t.stream().findFirst()).ifPresent(only -> {
            inv.setItem(3, new ItemStack(only));
            menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR + 3);
            helper.assertTrue(items.all().stream().anyMatch(s -> s.is(only)), "the vanity-only cosmetic went to its place");
        });

        Slot chest = menu.slots.stream().filter(s -> s instanceof DyeSlot d && d.row() == Place.CHEST).findFirst().orElseThrow();
        menu.quickMoveStack(player, chest.index);
        helper.assertTrue(items.dye(Place.CHEST).isEmpty() && inv.getItem(0).getCount() == 3, "the dye went back to the bag");
        helper.succeed();
    }

    /** Species reads the actual head equipment to apply the imprinted mob's disguise. */
    @GameTest(template = "empty")
    public static void wickedMaskUsesTheRealHeadSlot(GameTestHelper helper) {
        if (ModList.get().isLoaded("species")) {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Inventory inv = player.getInventory();
            ExileInventoryMenu menu = new ExileInventoryMenu(0, inv, List.of());
            ItemStack mask = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("species:wicked_mask")).orElseThrow());
            inv.setItem(0, mask.copy());
            menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
            helper.assertTrue(inv.getItem(0).isEmpty() && ItemStack.matches(player.getItemBySlot(EquipmentSlot.HEAD), mask)
                    && player.getData(Vanity.ITEMS.get()).get(Place.HEAD).isEmpty(), "Wicked Mask is equipped for imprinting");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void disguisesUseHeadVanityOverAHelmet(GameTestHelper helper) {
        if (!ModList.get().isLoaded("simplehats")) {
            helper.succeed();
            return;
        }
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Inventory inv = player.getInventory();
        ItemStack helmet = new ItemStack(Items.IRON_HELMET);
        player.setItemSlot(EquipmentSlot.HEAD, helmet);
        ExileInventoryMenu menu = new ExileInventoryMenu(0, inv, List.of());
        Slot head = menu.slots.stream().filter(s -> s instanceof VanitySlot v && v.place() == Place.HEAD)
                .findFirst().orElseThrow();
        VanityItems items = player.getData(Vanity.ITEMS.get());
        for (String id : List.of("simplehats:grandmadisguise", "simplehats:disguise",
                "simplehats:gnome_clover_wig", "simplehats:ghostmask")) {
            ItemStack hat = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow());
            hat.set(DataComponents.CUSTOM_NAME, Component.literal("Keepsake"));
            helper.assertTrue(head.isActive() && head.mayPlace(hat) && !Vanity.fits(Place.CHEST, hat, player), id);
            helper.assertFalse(menu.slots.get(ExileInventoryMenu.ARMOR).mayPlace(hat), "no armour from a cosmetic");
            inv.setItem(0, hat.copy());
            menu.quickMoveStack(player, ExileInventoryMenu.HOTBAR);
            helper.assertTrue(inv.getItem(0).isEmpty() && ItemStack.matches(Vanity.shown(player, EquipmentSlot.HEAD, helmet), hat),
                    "shift-click shows the original disguise: " + id);
            items.toggle(Place.HEAD);
            helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, helmet).isEmpty(), "hide the disguise");
            items.toggle(Place.HEAD);
            menu.quickMoveStack(player, head.index);
            helper.assertTrue(!head.hasItem() && inv.items.stream().filter(s -> ItemStack.matches(s, hat)).count() == 1
                    && player.getItemBySlot(EquipmentSlot.HEAD) == helmet && Vanity.shown(player, EquipmentSlot.HEAD, helmet) == helmet,
                    "taking off the disguise returns one stack and reveals the same helmet");
            inv.removeItemNoUpdate(inv.findSlotMatchingItem(hat));
        }
        for (String id : List.of("simplehats:hatbag_common", "simplehats:hatscraps_common", "simplehats:hatdisplay")) {
            ItemStack other = new ItemStack(BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).orElseThrow());
            helper.assertFalse(head.mayPlace(other), id + " is not a hat");
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vanityIsShownOverArmourAndCapesOnlyOnTheBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack worn = new ItemStack(Items.IRON_HELMET), look = new ItemStack(Items.LEATHER_HELMET);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn) == worn, "no vanity shows the armour");
        player.getData(Vanity.ITEMS.get()).set(Place.HEAD.ordinal(), look);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn) == look, "vanity head shown over the helmet");
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.MAINHAND, worn) == worn, "hands are not vanity");
        ItemStack cloak = CloakItem.of(DyeColor.RED);
        helper.assertTrue(Vanity.fits(Place.CAPE, cloak, player), "a cloak goes on the back");
        helper.assertFalse(Vanity.fits(Place.CAPE, look, player), "a helmet is not a cape");
        helper.assertFalse(Vanity.fits(Place.HEAD, cloak, player), "a cloak is not a hat");
        helper.assertFalse(Vanity.fits(Place.FEET, look, player), "a helmet is not boots");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aHiddenRowShowsNothingAndBesidePlacesTakeTheirClothes(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        VanityItems items = player.getData(Vanity.ITEMS.get());
        ItemStack worn = new ItemStack(Items.IRON_HELMET);
        items.toggle(Place.HEAD);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn).isEmpty(), "a hidden head row hides the helmet too");
        items.toggle(Place.HEAD);
        helper.assertTrue(Vanity.shown(player, EquipmentSlot.HEAD, worn) == worn, "shown again");
        ItemStack monocle = new ItemStack(BuiltInRegistries.ITEM.get(Vanity.id("clothes/monocle")));
        helper.assertTrue(Vanity.fits(Place.FACE, monocle, player), "a monocle goes on the face");
        helper.assertFalse(Vanity.fits(Place.WAIST, monocle, player), "a monocle is not a belt");
        helper.assertFalse(Vanity.fits(Place.NECK, worn, player), "a helmet is not a necklace");
        items.set(Place.FACE.ordinal(), monocle);
        items.toggle(Place.FACE);
        helper.assertTrue(Vanity.worn(player, Place.FACE).isEmpty() && items.get(Place.FACE) == monocle,
                "a hidden face row is still worn, only not shown");
        helper.succeed();
    }

    /**
     * Outfits (#2152): wearing another puts the worn one away whole (places, dyes, hidden rows) and brings that one out,
     * nothing through the bag; a save (death's copy, a relog) keeps all three and which is worn.
     */
    @GameTest(template = "empty")
    public static void outfitsSwapWholeAndSurviveASave(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        VanityItems items = player.getData(Vanity.ITEMS.get());
        ItemStack hat = new ItemStack(Items.LEATHER_HELMET), cloak = CloakItem.of(DyeColor.RED);
        items.set(Place.HEAD.ordinal(), hat);
        items.set(VanityItems.dyeIndex(Place.HEAD), new ItemStack(Items.BLUE_DYE));
        items.toggle(Place.CAPE);
        int bag = player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum();

        helper.assertTrue(items.wearOutfit(1), "outfit two comes out");
        helper.assertTrue(items.outfit() == 1 && items.get(Place.HEAD).isEmpty() && !items.hidden(Place.CAPE), "outfit two is bare");
        helper.assertTrue(items.kept(0, Place.HEAD.ordinal()) == hat, "outfit one is put away whole");
        items.set(Place.CAPE.ordinal(), cloak);
        helper.assertFalse(items.wearOutfit(1), "the outfit worn is not swapped for itself");

        VanityItems loaded = new VanityItems();
        loaded.deserializeNBT(helper.getLevel().registryAccess(), items.serializeNBT(helper.getLevel().registryAccess()));
        helper.assertTrue(loaded.outfit() == 1 && loaded.get(Place.CAPE).is(Vanity.CLOAK.get()), "a save keeps the outfit worn");
        helper.assertTrue(loaded.wearOutfit(0), "outfit one comes back");
        helper.assertTrue(loaded.get(Place.HEAD).is(Items.LEATHER_HELMET) && loaded.dye(Place.HEAD).is(Items.BLUE_DYE)
                && loaded.hidden(Place.CAPE), "with its dye and its hidden cape row");
        helper.assertTrue(loaded.kept(1, Place.CAPE.ordinal()).is(Vanity.CLOAK.get()), "and outfit two keeps the cloak");
        helper.assertTrue(player.getInventory().items.stream().mapToInt(ItemStack::getCount).sum() == bag, "nothing went through the bag");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void shearsRecutACloakAndAreKept(GameTestHelper helper) {
        ItemStack cloak = CloakItem.of(DyeColor.RED);
        CloakCutRecipe recipe = new CloakCutRecipe(CraftingBookCategory.EQUIPMENT);
        CraftingInput input = CraftingInput.of(2, 1, List.of(cloak, new ItemStack(Items.SHEARS)));
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "cloak + shears matches");
        ItemStack cut = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(CloakItem.cut(cut) == CloakItem.cut(cloak).next(), "the next cut");
        helper.assertTrue(CloakItem.color(cut) == DyeColor.RED, "the cloak keeps its colour");
        helper.assertTrue(recipe.getRemainingItems(input).get(1).is(Items.SHEARS), "the shears are kept");
        helper.assertFalse(recipe.matches(CraftingInput.of(1, 1, List.of(cloak)), helper.getLevel()), "no shears, no cut");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aBannerAndCordageMakeACloakOfItsDesign(GameTestHelper helper) {
        ItemStack banner = new ItemStack(Items.BLUE_BANNER);
        BannerPatternLayers patterns = new BannerPatternLayers.Builder()
                .add(helper.getLevel().registryAccess().holderOrThrow(BannerPatterns.CROSS), DyeColor.YELLOW).build();
        banner.set(DataComponents.BANNER_PATTERNS, patterns);
        CloakRecipe recipe = new CloakRecipe(CraftingBookCategory.EQUIPMENT);
        CraftingInput input = CraftingInput.of(2, 1, List.of(banner, new ItemStack(Items.STRING)));
        helper.assertTrue(recipe.matches(input, helper.getLevel()), "banner + string matches");
        ItemStack cloak = recipe.assemble(input, helper.getLevel().registryAccess());
        helper.assertTrue(cloak.is(Vanity.CLOAK.get()), "makes a cloak");
        helper.assertTrue(CloakItem.color(cloak) == DyeColor.BLUE, "cloak keeps the banner colour");
        helper.assertTrue(CloakItem.patterns(cloak).equals(patterns), "cloak keeps the banner pattern");
        CraftingInput twoCords = CraftingInput.of(3, 1, List.of(banner, new ItemStack(Items.STRING), new ItemStack(Items.STRING)));
        helper.assertFalse(recipe.matches(twoCords, helper.getLevel()), "exactly one cordage");
        helper.succeed();
    }
}
