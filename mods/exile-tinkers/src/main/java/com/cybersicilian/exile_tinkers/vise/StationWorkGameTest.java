package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/**
 * The Tinker Station's work by hand (#2559): at the vise a repair kit mends a worn pickaxe, redstone (with the rest of
 * the smith's stack) seats Haste, a copper head swaps in for the wooden one and the old head comes back, and a book
 * and quill engraves a name; on a bench, plate armour is put together from its parts.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class StationWorkGameTest {
    private static final ModifierId HASTE = new ModifierId(ResourceLocation.fromNamespaceAndPath("tconstruct", "haste"));

    private StationWorkGameTest() {
    }

    @GameTest(template = "empty")
    public static void theViseRepairsModifiesSwapsAndNames(GameTestHelper helper) {
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        smith.getInventory().clearContent();
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        Item pickaxe = item("pickaxe");
        helper.assertTrue(pickaxe instanceof IModifiable, "tconstruct:pickaxe is a Tinkers tool");
        ItemStack pick = ToolBuildHandler.buildItemFromMaterials((IModifiable) pickaxe,
                new MaterialNBT(List.of(material("wood"), material("wood"), material("wood"))));
        ToolStack worn = ToolStack.from(pick);
        worn.setDamage(worn.getCurrentDurability() / 2);
        int damage = worn.getDamage();
        helper.assertTrue(vise.clamp(smith, pick), "the vise clamps a Tinkers pickaxe");

        helper.assertTrue(vise.lay(smith, part("repair_kit", "wood")), "a wooden repair kit lays on the pickaxe");
        helper.assertTrue(vise.strike(smith), "the hammer works the repair kit in");
        helper.assertTrue(ToolStack.from(vise.clamped()).getDamage() < damage, "the pickaxe is mended");

        smith.getInventory().add(new ItemStack(Items.REDSTONE, 63));
        helper.assertTrue(vise.lay(smith, new ItemStack(Items.REDSTONE)), "redstone lays on the pickaxe");
        helper.assertTrue(vise.strike(smith), "the hammer works the redstone in");
        helper.assertTrue(ToolStack.from(vise.clamped()).getModifierLevel(HASTE) >= 1, "the pickaxe has Haste");
        helper.assertTrue(smith.getInventory().countItem(Items.REDSTONE) < 63, "the smith's stack went in with it");

        helper.assertTrue(vise.lay(smith, part("pick_head", "copper")), "a copper head lays on the pickaxe");
        helper.assertTrue(vise.strike(smith), "the hammer swaps the head");
        ToolStack swapped = ToolStack.from(vise.clamped());
        helper.assertTrue(swapped.getMaterials().get(0).getVariant().getId().toString().equals("tconstruct:copper"), "the head is copper");
        helper.assertTrue(swapped.getModifierLevel(HASTE) >= 1, "Haste stays through the swap");
        helper.assertTrue(smith.getInventory().items.stream().anyMatch(s -> s.is(item("pick_head"))),
                "the wooden head comes back");

        ItemStack book = new ItemStack(Items.WRITABLE_BOOK);
        book.set(DataComponents.WRITABLE_BOOK_CONTENT,
                new WritableBookContent(List.of(Filterable.passThrough("Gutbuster"))));
        // Rerun pass 4 (2026-12-14): the book lay and the strike worked, yet the pickaxe had no name. Engraving is the
        // last fitter registered, so a fitter before it took the book: the message names which, and what it left.
        String taker = Vise.fitters(vise.clamped()).stream().filter(f -> f.fits(vise.clamped(), book))
                .map(f -> f.getClass().getSimpleName()).toList()
                + ", station recipes " + StationWork.takers(vise.clamped(), book)
                + ", the page reads " + Engraving.name(book);
        helper.assertTrue(vise.lay(smith, book), "a book and quill lays on the pickaxe");
        helper.assertTrue(vise.strike(smith), "the hammer engraves the name");
        // The takers come first: the results file keeps about 250 letters of a message, and pass 5's ended inside the
        // modifier list, before them. Read with Tinkers' own Writable in mind (a book and quill at the station gives a
        // tool one more upgrade slot): if "tconstruct:writable" is among the modifiers and a station recipe is named
        // here, the station's work took the book before Engraving, which is a design call and not a test fault.
        helper.assertTrue(vise.clamped().getHoverName().getString().equals("Gutbuster"), "the pickaxe is named (fitters"
                + " that take the book, first one works: " + taker + "; Writable on it "
                + (ToolStack.isInitialized(vise.clamped()) ? ToolStack.from(vise.clamped()).getModifierLevel(
                        new ModifierId(ResourceLocation.fromNamespaceAndPath("tconstruct", "writable"))) : -1)
                + "; it reads '" + vise.clamped().getHoverName().getString() + "', its custom name "
                + vise.clamped().get(DataComponents.CUSTOM_NAME) + ", in the jaws " + vise.clamped() + " with modifiers "
                + (ToolStack.isInitialized(vise.clamped()) ? ToolStack.from(vise.clamped()).getModifiers().getModifiers() : "none")
                + ")");
        // The book comes back with its page written, so match the item, not a blank book's components (#3570, run
        // 2026-12-16: the name took, and a blank-book match failed).
        helper.assertTrue(smith.getInventory().hasAnyMatching(s -> s.is(Items.WRITABLE_BOOK)), "the book comes back");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void plateArmourIsPutTogetherOnABench(GameTestHelper helper) {
        List<ItemStack> laid = List.of(part("chestplate_plating", "copper"), part("maille", "copper"));
        List<Plan> plans = ToolPlans.plans(helper.getLevel(), laid);
        helper.assertTrue(plans.stream().anyMatch(p -> p.output() == item("plate_chestplate") && !p.build().isEmpty()),
                "copper plating and maille make a plate chestplate on a bench: " + plans);
        helper.succeed();
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", path));
    }

    private static MaterialVariant material(String path) {
        return MaterialVariant.of(MaterialVariantId.parse("tconstruct:" + path));
    }

    private static ItemStack part(String path, String material) {
        return ((IMaterialItem) item(path)).withMaterial(MaterialVariantId.parse("tconstruct:" + material));
    }
}
