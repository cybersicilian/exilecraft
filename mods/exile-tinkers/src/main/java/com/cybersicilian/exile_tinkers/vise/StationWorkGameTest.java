package com.cybersicilian.exile_tinkers.vise;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.look.Looks;
import com.cybersicilian.exile_tinkers.prefab.LegendaryLoot;
import com.cybersicilian.exile_tinkers.prefab.LentItem;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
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
import net.neoforged.neoforge.common.util.FakePlayer;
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

    @GameTest(template = "empty")
    public static void repairingLegendaryGearKeepsItsGradeAndIdentity(GameTestHelper helper) {
        var smith = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "repair_test"));
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        ItemStack helm = mend(helper, smith, vise, "divine_helmet", "aegis", List.of(material("iron"), material("iron")));
        helper.assertTrue(ResourceLocation.parse("immersive_armors:divine").equals(Looks.of(helm)), "lost divine look");
        ItemStack sword = mend(helper, smith, vise, "solaris", "celestial_solaris",
                List.of(material("iron"), material("wood"), material("wood")));
        helper.assertTrue(sword.getItem() instanceof LentItem, "lost the lent weapon");
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("celestisynth:solaris")).ifPresent(source ->
                helper.assertTrue(((LentItem) sword.getItem()).source() == source, "lost Solaris skill source"));
        mend(helper, smith, vise, "frostbound", "celestial_frostbound",
                List.of(material("iron"), material("wood"), material("wood"), material("wood")));
        helper.succeed();
    }

    private static ItemStack mend(GameTestHelper helper, ServerPlayer smith, ViseBlockEntity vise, String name,
            String trait, List<MaterialVariant> materials) {
        Item base = BuiltInRegistries.ITEM.get(ExileTinkers.id(name));
        ItemStack built = ToolBuildHandler.buildItemFromMaterials((IModifiable) base, new MaterialNBT(materials));
        ToolStack worn = ToolStack.from(LegendaryLoot.grade(built, helper.getLevel().random));
        ModifierId grade = worn.getModifiers().getModifiers().stream().map(m -> m.getId())
                .filter(id -> id.getPath().startsWith("quality_")).findFirst().orElseThrow();
        worn.setDamage(worn.getCurrentDurability() / 2);
        int damage = worn.getDamage();
        helper.assertTrue(vise.clamp(smith, worn.createStack()), "cannot clamp " + name);
        helper.assertTrue(vise.lay(smith, part("repair_kit", "iron")), "cannot lay repair kit on " + name);
        helper.assertTrue(vise.strike(smith), "cannot repair " + name);
        ItemStack result = vise.unclamp(smith);
        helper.assertTrue(result.is(base), "repair replaced " + name);
        ToolStack fixed = ToolStack.from(result);
        helper.assertTrue(fixed.getDamage() < damage, "no repair on " + name);
        helper.assertTrue(fixed.getModifierLevel(grade) == 1, "lost grade on " + name);
        helper.assertTrue(fixed.getModifierLevel(new ModifierId(ExileTinkers.id(trait))) == 1, "lost " + trait);
        return result;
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
