package com.cybersicilian.exile_core.compat.curios;

import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.SingleKind;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.inventory.AccessorySlots;
import com.cybersicilian.exile_core.inventory.ExileInventoryMenu;
import com.cybersicilian.exile_core.inventory.KindSlots;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

/** The bodies of {@link KindSlotGameTest}; loaded only with Curios. */
final class KindSlotChecks {
    static final String ORE_BAG = "ore_bag", HOD = "hod";
    /** The perks that open them (DESIGN-CALLS "Single-kind perk slots (#265)"); how many each opens is data. */
    static final String CORE_SAMPLES = "exploration.core_samples", RUBBLE_FILL = "construction.rubble_fill",
            DRY_STONE = "construction.dry_stone";
    /** Building blocks from the pack's own mods and Chipped the hod must take (#2803); one per tag source. */
    private static final String[] PACK_BLOCKS = {"chipped:cobbled_stone", "exile_frontier:cobbled_foundry_stone",
            "exile_frontier:foundry_bricks", "exile_wilderness:chalk", "exile_wilderness:petrified_wood_bricks"};
    private static final GameProfile CARRIER =
            new GameProfile(UUID.fromString("a3307000-0000-4000-8000-000000000265"), "kind_slot_test");

    private KindSlotChecks() {}

    // Direct handler tests reset a shared fake. The two menus below use fresh player inventories.
    static ServerPlayer carrier(GameTestHelper helper, String... perks) {
        ServerPlayer p = FakePlayerFactory.get(helper.getLevel(), CARRIER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        Progress progress = ExileXp.of(p).progress();
        for (Skill s : new Skill[] {Skill.EXPLORATION, Skill.CONSTRUCTION}) {
            SkillTable.constellation(s).ifPresent(progress::resetConstellation);
        }
        for (String perk : perks) progress.restorePerk(perk);
        resize(p);
        for (String kind : new String[] {ORE_BAG, HOD}) {
            ICurioStacksHandler h = handler(p, kind);
            for (int i = 0; i < h.getSlots(); i++) h.getStacks().setStackInSlot(i, ItemStack.EMPTY);
        }
        return p;
    }

    static ICurioStacksHandler handler(ServerPlayer p, String kind) {
        return CuriosApi.getCuriosInventory(p).flatMap(inv -> inv.getStacksHandler(kind))
                .orElseThrow(() -> new IllegalStateException("players have no '" + kind + "' Curios slot"));
    }

    /** Resizes as the once-a-second tick would, then lets Curios apply it (it does so on the entity's own tick). */
    private static void resize(ServerPlayer p) {
        KindSlots.resize(p);
        handler(p, ORE_BAG).update();
        handler(p, HOD).update();
    }

    /** What the skill tables say {@code perks} open of {@code kind}. */
    private static int fromData(String kind, String... perks) {
        int n = 0;
        for (String perk : perks) n += SkillTable.grants(perk).getOrDefault(SingleKind.grant(kind), 0);
        return SingleKind.slots(n);
    }

    private static boolean takes(ServerPlayer p, String kind, ItemStack stack) {
        return CuriosApi.isStackValid(new SlotContext(kind, p, 0, false, true), stack);
    }

    static void perksOpenKindSlotsAsTheirGrantsSay(GameTestHelper helper) {
        ServerPlayer p = carrier(helper);
        if (handler(p, ORE_BAG).getSlots() != 0 || handler(p, HOD).getSlots() != 0) {
            helper.fail("With no perks the player has " + handler(p, ORE_BAG).getSlots() + " ore bag and "
                    + handler(p, HOD).getSlots() + " hod slots, expected none");
            return;
        }
        int ore = fromData(ORE_BAG, CORE_SAMPLES), hod = fromData(HOD, RUBBLE_FILL, DRY_STONE);
        if (ore < 1 || hod < 1) {
            helper.fail("The skill tables grant " + ore + " ore bag and " + hod + " hod slots from the chosen perks");
            return;
        }
        p = carrier(helper, CORE_SAMPLES, RUBBLE_FILL, DRY_STONE);
        if (handler(p, ORE_BAG).getSlots() != ore || handler(p, HOD).getSlots() != hod) {
            helper.fail("The perks opened " + handler(p, ORE_BAG).getSlots() + " ore bag and " + handler(p, HOD).getSlots()
                    + " hod slots; their grants say " + ore + " and " + hod);
            return;
        }
        p = carrier(helper, RUBBLE_FILL);
        if (handler(p, ORE_BAG).getSlots() != 0 || handler(p, HOD).getSlots() != fromData(HOD, RUBBLE_FILL)) {
            helper.fail("Losing perks left " + handler(p, ORE_BAG).getSlots() + " ore bag and "
                    + handler(p, HOD).getSlots() + " hod slots");
            return;
        }
        helper.succeed();
    }

    static void kindSlotTakesItsKindAndRefusesOthers(GameTestHelper helper) {
        ServerPlayer p = carrier(helper, CORE_SAMPLES, RUBBLE_FILL);
        ItemStack ore = new ItemStack(Items.IRON_ORE), raw = new ItemStack(Items.RAW_IRON);
        ItemStack stone = new ItemStack(Items.COBBLESTONE), planks = new ItemStack(Items.OAK_PLANKS);
        ItemStack sword = new ItemStack(Items.WOODEN_SWORD);
        if (!takes(p, ORE_BAG, ore) || !takes(p, ORE_BAG, raw)) {
            helper.fail("The ore bag refused iron ore or raw iron");
            return;
        }
        if (takes(p, ORE_BAG, stone) || takes(p, ORE_BAG, sword)) {
            helper.fail("The ore bag took cobblestone or a sword");
            return;
        }
        if (!takes(p, HOD, stone) || !takes(p, HOD, planks)) {
            helper.fail("The hod refused cobblestone or planks");
            return;
        }
        if (takes(p, HOD, raw) || takes(p, HOD, sword)) {
            helper.fail("The hod took raw iron or a sword");
            return;
        }
        for (String id : PACK_BLOCKS) {   // #2803: the pack's own stones and Chipped looks, each if its mod is in
            ItemStack block = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(ItemStack.EMPTY);
            if (!block.isEmpty() && !takes(p, HOD, block)) {
                helper.fail("The hod refused " + id);
                return;
            }
        }
        helper.succeed();
    }

    static void pickupsTopUpAKindSlot(GameTestHelper helper) {
        ServerPlayer p = carrier(helper, CORE_SAMPLES, RUBBLE_FILL);
        handler(p, ORE_BAG).getStacks().setStackInSlot(0, new ItemStack(Items.RAW_IRON, 5));
        p.getInventory().add(new ItemStack(Items.RAW_IRON, 3));
        if (handler(p, ORE_BAG).getStacks().getStackInSlot(0).getCount() != 8 || p.getInventory().countItem(Items.RAW_IRON) != 0) {
            helper.fail("Picking up 3 raw iron left the ore bag at " + handler(p, ORE_BAG).getStacks().getStackInSlot(0)
                    + " and " + p.getInventory().countItem(Items.RAW_IRON) + " in the bag");
            return;
        }
        p.getInventory().add(new ItemStack(Items.COBBLESTONE, 4));   // the hod is empty: an empty slot never fills itself
        if (!handler(p, HOD).getStacks().getStackInSlot(0).isEmpty() || p.getInventory().countItem(Items.COBBLESTONE) != 4) {
            helper.fail("Cobblestone went into the empty hod instead of the bag");
            return;
        }
        helper.succeed();
    }

    /**
     * #2803: shift-clicking a stack from the bag (the hotbar here) in the inventory puts it in an open kind slot that
     * takes it, and shift-clicking it there sends it back to the bag; an item the slot refuses stays out of it.
     */
    static void shiftClickMovesBetweenTheBagAndAKindSlot(GameTestHelper helper) {
        withHod(helper, p -> {
            var menu = new ExileInventoryMenu(0, p.getInventory(), AccessorySlots.column(p));
            checkMoves(helper, p, menu, ExileInventoryMenu.HOTBAR, ExileInventoryMenu.ACCESSORIES);
        });
    }

    /** A joined character has the real accessory column. No worn or ammo stacks carry over between clicks in other tests. */
    static void withHod(GameTestHelper helper, Consumer<ServerPlayer> check) {
        ServerPlayer p = MockPlayers.join(helper, "HodCarrier");
        try {
            p.getInventory().clearContent();
            Progress progress = ExileXp.of(p).progress();
            progress.restoreXp(Skill.CONSTRUCTION, XpCurve.xpForLevel(5));
            progress.restorePerk(RUBBLE_FILL);
            resize(p);
            helper.assertTrue(KindSlots.slotsFor(p, HOD) == 1 && handler(p, HOD).getSlots() == 1
                    && handler(p, ORE_BAG).getSlots() == 0, "Rubble Fill should open just one hod");
            check.accept(p);
        } finally {
            MockPlayers.leave(p);
        }
    }

    /** Both the ordinary inventory and the worn pack must take the stack, reload it intact and give it back. */
    static void checkMoves(GameTestHelper helper, ServerPlayer p, AbstractContainerMenu menu, int hotbar, int first) {
        var contents = handler(p, HOD).getStacks();
        ItemStack stone = new ItemStack(Items.COBBLESTONE, 16);
        helper.assertTrue(contents.getStackInSlot(0).isEmpty(), "Expected an empty hod");
        p.getInventory().setItem(0, stone.copy());
        menu.quickMoveStack(p, hotbar);
        ItemStack inHod = contents.getStackInSlot(0);
        helper.assertTrue(ItemStack.matches(stone, inHod) && p.getInventory().getItem(0).isEmpty(),
                "Shift-clicking 16 cobblestone from the hotbar left the hod at " + inHod);
        int hodAt = -1;
        for (int i = first; i < menu.slots.size() && hodAt < 0; i++) {
            if (menu.slots.get(i).getItem() == inHod) hodAt = i;
        }
        helper.assertTrue(hodAt >= 0, "The hod is missing from the menu");

        var saved = contents.serializeNBT(p.registryAccess());
        contents.setStackInSlot(0, ItemStack.EMPTY);
        helper.assertTrue(contents.getStackInSlot(0).isEmpty(), "Failed to clear the hod");
        contents.deserializeNBT(p.registryAccess(), saved);
        helper.assertTrue(ItemStack.matches(stone, menu.slots.get(hodAt).getItem()), "Expected 16 blocks after reload");
        menu.quickMoveStack(p, hodAt);
        helper.assertTrue(contents.getStackInSlot(0).isEmpty() && p.getInventory().countItem(Items.COBBLESTONE) == 16,
                "Shift-clicking the hod should return 16 blocks to the bag");

        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(Items.RAW_IRON, 4));
        menu.quickMoveStack(p, hotbar);
        helper.assertTrue(contents.getStackInSlot(0).isEmpty(), "Shift-clicking raw iron put it in the hod");
        helper.succeed();
    }
}
