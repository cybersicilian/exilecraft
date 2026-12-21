package com.cybersicilian.exile_tinkers.trophy;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.registry.TinkersItems;
import com.cybersicilian.exile_tinkers.vise.Vise;
import com.cybersicilian.exile_tinkers.vise.ViseBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Starforge transfer (Act 11, #2987): setting the Starforge Plate on a gunsmith's vise lets a smith lift one
 * trophy part's modifier onto a tool of another archetype for one Echo Glass, without spending an upgrade slot or
 * consuming the trophy part, and refuses a second transfer onto the same tool or a same-archetype transfer.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class StarforgeGameTest {
    private static final ModifierId DISPLACE = new ModifierId(ExileTinkers.id("displace"));
    private static final ModifierId BRIGHT = new ModifierId(ExileTinkers.id("bright"));
    private static final ModifierId TOLLING = new ModifierId(ExileTinkers.id("tolling"));

    private StarforgeGameTest() {}

    @GameTest(template = "empty")
    public static void starforgeLiftsOneTrophyModifierAndRefusesSecond(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_frontier")) {
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        smith.getInventory().clearContent();
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);

        ItemStack sword = buildWoodenSword(helper);
        int freeSlotsBefore = ToolStack.from(sword).getFreeSlots(SlotType.UPGRADE);
        ItemStack rangedTrophy = TinkersParts.part(ResourceLocation.parse("tconstruct:bow_limb"), "exile_tinkers:gale_brass");
        ItemStack magicTrophy = TinkersParts.part(ExileTinkers.id("focus_crystal"), "exile_tinkers:choir_prism");
        helper.assertFalse(rangedTrophy.isEmpty(), "Gale Brass bow limb trophy builds");
        helper.assertFalse(magicTrophy.isEmpty(), "Choir Prism focus crystal trophy builds");

        // A trophy can also be a normal station recipe ingredient, so laying it alone does not prove a transfer.
        // Check the station's gate directly; the successful strike below exercises the actual transfer path.
        helper.assertTrue(vise.clamp(smith, sword), "vise clamps the sword");
        helper.assertFalse(vise.lit(), "a plain vise cannot perform Starforge work");

        assertUnreadyViseDoesNotTransfer(helper, smith, new BlockPos(3, 1, 1), false, magicTrophy);
        assertUnreadyViseDoesNotTransfer(helper, smith, new BlockPos(5, 1, 1), true, magicTrophy);

        // Upgrade the vise with the Archon's Starforge Plate.
        ItemStack plate = new ItemStack(TinkersItems.STARFORGE_PLATE.get());
        helper.assertTrue(vise.setStarforge(smith, plate), "Starforge Plate upgrades the vise");
        helper.assertTrue(plate.isEmpty(), "Starforge Plate is consumed on install");
        helper.assertTrue(vise.isStarforge(), "vise is now a Starforge");

        // The Starforge takes all three Echo Cores, one from each Echo, before it lifts anything (#3454).
        helper.assertFalse(vise.lit(), "a Starforge with no Echo Core works");
        ItemStack fall = new ItemStack(TinkersItems.ECHO_CORE_FALL.get());
        helper.assertTrue(vise.setCore(smith, fall) && fall.isEmpty(), "the Fall's core is set and spent");
        helper.assertFalse(vise.setCore(smith, new ItemStack(TinkersItems.ECHO_CORE_FALL.get())), "it took a second core of the Fall");
        helper.assertTrue(vise.setCore(smith, new ItemStack(TinkersItems.ECHO_CORE_CHORD.get())), "the Chord's core is set");
        helper.assertFalse(vise.lit(), "two cores lit the Starforge");
        helper.assertTrue(vise.setCore(smith, new ItemStack(TinkersItems.ECHO_CORE_VOICE.get())), "the Voice's core is set");
        helper.assertTrue(vise.lit() && vise.cores() == TinkersItems.ECHO_CORES, "three cores did not light the Starforge");

        // Without Echo Glass, the strike refuses cleanly and keeps the trophy laid.
        helper.assertTrue(vise.lay(smith, rangedTrophy.copy()), "Starforge accepts the ranged trophy on a melee sword");
        helper.assertFalse(vise.strike(smith), "strike refuses without Echo Glass");
        helper.assertFalse(StarforgeTransfer.isStarforged(vise.clamped()), "sword is not starforged without fuel");

        // With Echo Glass, the strike lifts Displace as a free upgrade, consumes 1 Echo Glass, and returns the trophy.
        smith.getInventory().add(new ItemStack(TinkersItems.ECHO_GLASS.get(), 2));
        helper.assertTrue(vise.strike(smith), "strike lifts the ranged trophy modifier onto the melee sword");
        ToolStack lifted = ToolStack.from(vise.clamped());
        helper.assertTrue(lifted.getModifierLevel(DISPLACE) >= 1, "sword gained Displace from Gale Brass");
        helper.assertTrue(lifted.getFreeSlots(SlotType.UPGRADE) == freeSlotsBefore, "Starforge transfer spends no upgrade slot");
        helper.assertTrue(StarforgeTransfer.isStarforged(vise.clamped()), "sword carries exile_tinkers:starforged");
        helper.assertTrue(countItem(smith, TinkersItems.ECHO_GLASS.get()) == 1, "one Echo Glass was consumed");
        helper.assertTrue(hasStack(smith, rangedTrophy), "the trophy part was kept and returned to the smith");

        // A second transfer onto the same tool is refused and spends no Echo Glass.
        helper.assertTrue(vise.lay(smith, magicTrophy.copy()), "second trophy can be laid on the Starforge");
        helper.assertFalse(vise.strike(smith), "Starforge refuses a second transfer onto an already-starforged tool");
        helper.assertTrue(ToolStack.from(vise.clamped()).getModifierLevel(BRIGHT) == 0, "second modifier was not added");
        helper.assertTrue(countItem(smith, TinkersItems.ECHO_GLASS.get()) == 1, "no Echo Glass spent on refusal");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void starforgeRefusesSameArchetype(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_frontier")) {
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        smith.getInventory().clearContent();
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        helper.assertTrue(vise.setStarforge(smith, new ItemStack(TinkersItems.STARFORGE_PLATE.get())),
                "Starforge Plate upgrades the vise");
        for (int core = 0; core < TinkersItems.ECHO_CORES; core++) {
            helper.assertTrue(vise.setCore(smith, new ItemStack(TinkersItems.echoCore(core))), "Echo Core " + core + " is set");
        }

        ItemStack sword = buildWoodenSword(helper);
        ItemStack meleeTrophy = TinkersParts.part(ResourceLocation.parse("tconstruct:hammer_head"), "exile_tinkers:tolling_bell");
        helper.assertFalse(meleeTrophy.isEmpty(), "Tolling Bell hammer head trophy builds");

        smith.getInventory().add(new ItemStack(TinkersItems.ECHO_GLASS.get(), 1));
        helper.assertTrue(vise.clamp(smith, sword), "vise clamps the melee sword");
        helper.assertTrue(vise.lay(smith, meleeTrophy.copy()), "Starforge lays the melee trophy for checking");
        helper.assertFalse(vise.strike(smith), "Starforge refuses a same-archetype transfer");
        helper.assertTrue(ToolStack.from(vise.clamped()).getModifierLevel(TOLLING) == 0, "Tolling was not added to a melee sword");
        helper.assertFalse(StarforgeTransfer.isStarforged(vise.clamped()), "same-archetype refusal does not mark starforged");
        helper.assertTrue(countItem(smith, TinkersItems.ECHO_GLASS.get()) == 1, "no Echo Glass spent on same-archetype refusal");
        helper.succeed();
    }

    /** #1175: a sword of trophy parts from three rungs is woken with an Echo Glass, and its echoes take turns. */
    @GameTest(template = "empty")
    public static void aToolOfThreeRungsWakesItsLineage(GameTestHelper helper) {
        if (!ModList.get().isLoaded("exile_frontier")) {
            helper.succeed();
            return;
        }
        ServerPlayer smith = FakePlayerFactory.getMinecraft(helper.getLevel());
        smith.getInventory().clearContent();
        BlockPos at = new BlockPos(1, 1, 1);
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        helper.assertTrue(vise.setStarforge(smith, new ItemStack(TinkersItems.STARFORGE_PLATE.get())), "the vise is a Starforge");
        for (int core = 0; core < TinkersItems.ECHO_CORES; core++) {
            helper.assertTrue(vise.setCore(smith, new ItemStack(TinkersItems.echoCore(core))), "Echo Core " + core + " is set");
        }

        Item swordItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:sword"));
        java.util.function.Function<List<String>, ItemStack> sword = mats -> ToolBuildHandler.buildItemFromMaterials(
                (IModifiable) swordItem, new MaterialNBT(mats.stream()
                        .map(m -> MaterialVariant.of(MaterialVariantId.parse(m))).toList()));
        // rungs 1, 5 and 10; two parts of one rung and wood make only two
        ItemStack two = sword.apply(List.of("exile_tinkers:tolling_bell", "exile_tinkers:gale_brass", "tconstruct:wood"));
        ItemStack three = sword.apply(List.of("exile_tinkers:tolling_bell", "exile_tinkers:gale_brass", "exile_tinkers:choir_prism"));
        helper.assertTrue(LineageTool.check(two).equals(java.util.Optional.of(LineageTool.Refusal.TOO_FEW_RUNGS)),
                "two rungs are not a lineage");
        helper.assertTrue(LineageTool.keepers(three).size() == 3 && LineageTool.check(three).isEmpty(),
                "three rungs are, got " + LineageTool.keepers(three));

        helper.assertTrue(vise.clamp(smith, three), "the Starforge clamps the sword");
        helper.assertTrue(vise.lay(smith, new ItemStack(TinkersItems.ECHO_GLASS.get())), "an Echo Glass lies on it");
        helper.assertTrue(vise.strike(smith), "a blow wakes the lineage");
        ItemStack woken = vise.clamped();
        helper.assertTrue(LineageTool.woken(woken), "the sword is woken");
        helper.assertTrue(LineageTool.check(woken).equals(java.util.Optional.of(LineageTool.Refusal.ALREADY_WOKEN)),
                "and can't be woken twice");

        net.minecraft.world.entity.monster.Zombie foe = helper.spawnWithNoFreeWill(
                net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(2, 1, 2));
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, woken);
        LineageTool.echo(smith, woken, foe);
        LineageTool.echo(smith, woken, foe);
        helper.assertTrue(ToolStack.from(woken).getPersistentData().getInt(LineageTool.LINEAGE) == 2,
                "each echo passes the turn to the next keeper");
        helper.succeed();
    }

    private static void assertUnreadyViseDoesNotTransfer(GameTestHelper helper, ServerPlayer smith, BlockPos at,
                                                        boolean withPlate, ItemStack trophy) {
        helper.setBlock(at, Vise.VISE.get());
        ViseBlockEntity vise = (ViseBlockEntity) helper.getBlockEntity(at);
        if (withPlate) {
            helper.assertTrue(vise.setStarforge(smith, new ItemStack(TinkersItems.STARFORGE_PLATE.get())),
                    "plate upgrades the second vise");
        }
        helper.assertTrue(vise.clamp(smith, buildWoodenSword(helper)), "unready vise clamps a sword");
        smith.getInventory().add(new ItemStack(TinkersItems.ECHO_GLASS.get()));
        int fuel = countItem(smith, TinkersItems.ECHO_GLASS.get());
        if (vise.lay(smith, trophy.copy())) {
            vise.strike(smith); // A normal station recipe may accept the part independently of the Starforge.
        }
        helper.assertFalse(StarforgeTransfer.isStarforged(vise.clamped()), "unready vise did not transfer a trophy");
        helper.assertTrue(countItem(smith, TinkersItems.ECHO_GLASS.get()) == fuel, "unready vise did not spend Echo Glass");
        smith.getInventory().clearContent();
    }

    private static ItemStack buildWoodenSword(GameTestHelper helper) {
        Item sword = BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:sword"));
        helper.assertTrue(sword instanceof IModifiable, "tconstruct:sword is a Tinkers tool");
        MaterialVariant wood = MaterialVariant.of(MaterialVariantId.parse("tconstruct:wood"));
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) sword, new MaterialNBT(List.of(wood, wood, wood)));
    }

    private static int countItem(ServerPlayer player, Item item) {
        int count = 0;
        for (ItemStack s : player.getInventory().items) {
            if (s.is(item)) count += s.getCount();
        }
        return count;
    }

    private static boolean hasStack(ServerPlayer player, ItemStack target) {
        for (ItemStack s : player.getInventory().items) {
            if (!s.isEmpty() && ItemStack.isSameItemSameComponents(s, target)) return true;
        }
        return false;
    }
}
