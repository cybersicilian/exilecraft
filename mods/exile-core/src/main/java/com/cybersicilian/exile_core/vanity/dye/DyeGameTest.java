package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vanity.Vanity;
import com.cybersicilian.exile_core.vanity.VanityItems;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.vanity.VanityPayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Kinds load; a dye in a slot keeps through save and the payload; shift-click finds the dye slots; the recipes make the right dyes; mordants shift placed blocks. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DyeGameTest {
    private DyeGameTest() {}

    private static Holder<DyeKind> kind(GameTestHelper helper, String id) {
        ResourceKey<DyeKind> key = ResourceKey.create(DyeKind.REGISTRY, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, id));
        return helper.getLevel().registryAccess().holderOrThrow(key);
    }

    @GameTest(template = "empty")
    public static void theKindsLoadFromTheGeneratedFiles(GameTestHelper helper) {
        int kinds = helper.getLevel().registryAccess().registryOrThrow(DyeKind.REGISTRY).size();
        helper.assertTrue(kinds >= 112, "only " + kinds + " dye kinds loaded");
        DyeKind heart = kind(helper, "heartsblood").value();
        helper.assertTrue(heart.program() == DyeProgram.STATUS && heart.reads().equals(Optional.of(DyeKind.Reads.HEALTH)), "Heartsblood reads health");
        helper.assertTrue(heart.colours().size() == 3, "Heartsblood has three colours");
        DyeKind bright = kind(helper, "bright_red").value();
        helper.assertTrue(bright.program() == DyeProgram.BRIGHT && bright.colour(0) == 0xB02E26, "Bright Red is red, brightened");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aRowDyeKeepsThroughSaveAndThePayload(GameTestHelper helper) {
        RegistryAccess access = helper.getLevel().registryAccess();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack dye = WearableDyeItem.of(kind(helper, "heartsblood"));
        VanityItems items = player.getData(Vanity.ITEMS.get());
        items.set(VanityItems.dyeIndex(Place.CHEST), dye.copy());
        helper.assertTrue(ItemStack.matches(Dyes.dye(player, Place.CHEST), dye), "the chest row wears the dye");

        VanityItems loaded = new VanityItems();
        loaded.deserializeNBT(access, items.serializeNBT(access));
        helper.assertTrue(ItemStack.matches(loaded.dye(Place.CHEST), dye), "the dye keeps through a save");

        NonNullList<ItemStack> before = NonNullList.withSize(VanityItems.PLACES, ItemStack.EMPTY);
        before.set(Place.HEAD.ordinal(), new ItemStack(Items.LEATHER_HELMET));
        CompoundTag old = ContainerHelper.saveAllItems(new CompoundTag(), before, access);
        loaded.deserializeNBT(access, old);
        helper.assertTrue(loaded.get(Place.HEAD).is(Items.LEATHER_HELMET), "a save from before the dyes keeps its places");
        for (Place p : Place.values()) helper.assertTrue(loaded.dye(p).isEmpty(), "and has no dyes");

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), access);
        VanityPayload.CODEC.encode(buf, VanityPayload.of(player));
        List<ItemStack> sent = VanityPayload.CODEC.decode(buf).stacks();
        helper.assertTrue(sent.size() == VanityItems.SIZE, "the payload carries the places and the dyes");
        helper.assertTrue(ItemStack.matches(sent.get(VanityItems.dyeIndex(Place.CHEST)), dye), "the payload carries the chest dye");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDyeShiftClicksIntoTheFirstEmptyDyeSlot(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        InventoryMenu menu = player.inventoryMenu;
        player.getInventory().setItem(9, new ItemStack(Items.RED_DYE, 3));
        menu.quickMoveStack(player, 9);
        helper.assertTrue(Dyes.dye(player, Place.HEAD).is(Items.RED_DYE), "the red dye went to the head row");
        helper.assertTrue(Dyes.dye(player, Place.CHEST).isEmpty(), "one dye per click");
        helper.assertTrue(player.getInventory().getItem(9).getCount() == 2, "the rest stay in the bag");
        Slot chest = menu.slots.stream().filter(s -> s instanceof DyeSlot d && d.row() == Place.CHEST).findFirst().orElseThrow();
        helper.assertFalse(chest.mayPlace(new ItemStack(Items.IRON_HELMET)), "a helmet is not a dye");
        helper.assertTrue(chest.mayPlace(WearableDyeItem.blend(List.of(0xFF0000, 0x0000FF))), "a wearable dye goes in");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aDyeAMordantAndABottleMakeTheMordantedKind(GameTestHelper helper) {
        assertMakes(helper, List.of(new ItemStack(Items.RED_DYE), new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.NAUTILUS_SHELL)), "lustre_red");
        ItemStack alum = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "alum")));
        assertMakes(helper, List.of(new ItemStack(Items.BLUE_DYE), alum, new ItemStack(Items.GLASS_BOTTLE)), "bright_blue");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void twoToFourDyesAndABottleMakeABlend(GameTestHelper helper) {
        ItemStack made = craft(helper, List.of(new ItemStack(Items.YELLOW_DYE), new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.RED_DYE)));
        DyeBlend blend = WearableDyeItem.blendOf(made);
        helper.assertTrue(blend != null && blend.colours().equals(List.of(0xFED83D, 0xB02E26)), "yellow then red, in grid order: " + blend);
        helper.assertTrue(blend.at(0f) == 0xFED83D && blend.at(1f) == 0xB02E26, "yellow at the feet, red at the head");
        helper.assertTrue(craft(helper, List.of(new ItemStack(Items.RED_DYE), new ItemStack(Items.GLASS_BOTTLE))).isEmpty(), "one dye is no blend");
        List<ItemStack> five = List.of(new ItemStack(Items.RED_DYE), new ItemStack(Items.RED_DYE), new ItemStack(Items.RED_DYE),
                new ItemStack(Items.RED_DYE), new ItemStack(Items.RED_DYE), new ItemStack(Items.GLASS_BOTTLE));
        helper.assertTrue(craft(helper, five).isEmpty(), "five dyes is too many");
        // without the bottle two dyes are vanilla's dye mixing (red and blue make purple), never a blend
        ItemStack mixed = craft(helper, List.of(new ItemStack(Items.RED_DYE), new ItemStack(Items.BLUE_DYE)));
        helper.assertFalse(mixed.is(Dyes.WEARABLE_DYE.get()), "a blend needs its bottle, made " + mixed);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aMordantShiftsAPlacedBlockWithinTheSixteen(GameTestHelper helper) {
        var bright = Mordanting.shifted(net.minecraft.world.level.block.Blocks.RED_WOOL.defaultBlockState(), Mordanting.Mordant.BRIGHT);
        helper.assertTrue(bright != null && bright.is(net.minecraft.world.level.block.Blocks.PINK_WOOL), "alum lifts red wool to pink: " + bright);
        var candle = net.minecraft.world.level.block.Blocks.BROWN_CANDLE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true).setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3);
        var ink = Mordanting.shifted(candle, Mordanting.Mordant.DEEP);
        helper.assertTrue(ink != null && ink.is(net.minecraft.world.level.block.Blocks.BLACK_CANDLE)
                && ink.getValue(net.minecraft.world.level.block.CandleBlock.LIT) && ink.getValue(net.minecraft.world.level.block.CandleBlock.CANDLES) == 3,
                "green vitriol takes brown to black and keeps the candle's state: " + ink);
        helper.assertTrue(Mordanting.shifted(net.minecraft.world.level.block.Blocks.WHITE_WOOL.defaultBlockState(), Mordanting.Mordant.AGED) == null,
                "tannin leaves white alone");
        helper.assertTrue(Mordanting.shifted(net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Mordanting.Mordant.BRIGHT) == null,
                "stone is no coloured block");
        helper.succeed();
    }

    private static void assertMakes(GameTestHelper helper, List<ItemStack> grid, String kind) {
        ItemStack made = craft(helper, grid);
        Holder<DyeKind> k = WearableDyeItem.kind(made);
        helper.assertTrue(k != null && k.is(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, kind)), grid + " should make " + kind + ", made " + made);
        helper.assertTrue(WearableDyeItem.blendOf(made) == null, "a mordanted dye is not a blend");
    }

    /** What the crafting grid makes from {@code items} laid in one row (two rows past three), or empty. */
    private static ItemStack craft(GameTestHelper helper, List<ItemStack> items) {
        int w = Math.min(3, items.size()), h = (items.size() + 2) / 3;
        List<ItemStack> cells = new java.util.ArrayList<>(items);
        while (cells.size() < w * h) cells.add(ItemStack.EMPTY);
        CraftingInput input = CraftingInput.of(w, h, cells);
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(r -> r.value().assemble(input, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }
}
