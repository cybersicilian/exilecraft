package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.api.OffhandUse;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.CraftingRegistry;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.food.CookingPerks;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.gametest.Handwork;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HandRecipesGameTest {
    private HandRecipesGameTest() {}

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void offhandNotesFollowTools(GameTestHelper h) {
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.BRUSH))
                .contains("exile_core.ledger.offhand.brush"), "Brush action missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.SHEARS))
                .contains("exile_core.ledger.offhand.shears"), "Shears action missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.FISHING_ROD))
                .contains("exile_core.ledger.offhand.rod"), "Rod action missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.SPYGLASS))
                .contains("exile_core.ledger.offhand.loupe"), "Loupe action missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.SHIELD))
                .contains("exile_core.ledger.offhand.shield"), "Shield action missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.FLINT_AND_STEEL))
                .contains("exile_core.ledger.offhand.generic"), "Tagged igniter missing");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.IRON_AXE))
                .containsAll(List.of("exile_core.ledger.offhand.strip", "exile_core.ledger.offhand.feather")),
                "An axe should show both its normal use and its hand recipe");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.IRON_PICKAXE)).isEmpty(), "Mining alone is main-hand only");
        h.assertTrue(OffhandUse.notes(new ItemStack(Items.STICK)).isEmpty(), "Plain stick has no action");
        h.succeed();
    }
    private static final BlockPos AT = new BlockPos(2, 1, 2);

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aLoomNeedsTheLeatherAndFastener(GameTestHelper h) {
        h.setBlock(AT, CraftingRegistry.STATIONS.get(StationKind.SEWING_TABLE).get());
        var p = MockPlayers.join(h, "loom_hand");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(AT.south());
            MockPlayers.trained(p, feet, Skill.TAILORING, 1);
            p.getInventory().clearContent();
            var fasteners = new ItemStack(Items.IRON_INGOT, 2);
            p.setItemInHand(InteractionHand.OFF_HAND, fasteners);
            var hides = new ItemStack(Items.LEATHER, 2);
            Handwork.use(h, p, AT, hides, Direction.SOUTH);
            h.assertTrue(hides.getCount() == 2 && fasteners.getCount() == 2
                    && !p.getInventory().contains(TailoringPerks::isFittedSaddle), "short a hide, keep both stacks");
            hides.grow(1);
            Handwork.use(h, p, AT, hides, Direction.SOUTH);
            h.assertTrue(hides.isEmpty() && fasteners.getCount() == 1
                    && p.getInventory().contains(TailoringPerks::isFittedSaddle), "a new character can finish a saddle");
            MockPlayers.trained(p, feet, Skill.TAILORING, 99, TailoringPerks.SADDLER);
            hides = new ItemStack(Items.LEATHER, 2);
            Handwork.use(h, p, AT, hides, Direction.SOUTH);
            h.assertTrue(hides.isEmpty() && fasteners.isEmpty() && p.getInventory().countItem(Items.SADDLE) == 2,
                    "Saddler saves one hide and still pays for the fastener");
            return null;
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void skillChangesCoverageAndPreservesTheRemainder(GameTestHelper h) {
        var p = MockPlayers.join(h, "wrap_hand");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(AT.south());
            for (boolean trained : new boolean[]{false, true}) {
                p.getInventory().clearContent();
                if (trained) {
                    MockPlayers.trained(p, feet, Skill.CONSTRUCTION, 99, ConstructionCraftPerks.ONE_WAY_PANE);
                    MockPlayers.trained(p, feet, Skill.COOKING, 99, CookingPerks.CANNER, CookingPerks.TRAIL_RATIONS);
                } else p.moveTo(feet.getCenter());
                var panes = new ItemStack(Items.GLASS_PANE, 5);
                var silver = new ItemStack(Items.IRON_NUGGET);
                Handwork.stack(p, panes, silver);
                h.assertTrue(silver.isEmpty() && panes.getCount() == (trained ? 1 : 4)
                        && p.getInventory().contains(ConstructionCraftPerks::isOneWayPane), "silvered glass and spare panes");
                for (boolean bottle : new boolean[]{false, true}) {
                    var meals = new ItemStack(Items.COOKED_BEEF, 5);
                    var stamp = FoodStamp.of(FoodStacks.today(p.level()), 2, 17, new Spoilage.Shelf(2, 8, true));
                    meals.set(ExileFood.STAMP.get(), stamp);
                    var wrap = new ItemStack(bottle ? Items.GLASS_BOTTLE : Items.PAPER);
                    Handwork.stack(p, meals, wrap);
                    int n = trained ? (bottle ? 2 : 4) : 1;
                    h.assertTrue(wrap.isEmpty() && meals.getCount() == 5 - n && stamp.equals(meals.get(ExileFood.STAMP.get())),
                            "only the selected portions leave the stack");
                    h.assertTrue(p.getInventory().contains(s -> s.is(Items.COOKED_BEEF) && s.getCount() == n
                            && CookingPerks.canned(s) == bottle && s.get(ExileFood.STAMP.get()).shelf().neverSpoils()),
                            "the packed servings keep");
                }
            }
            return null;
        });
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void anEarlyChipAlwaysWorksAndPracticeExtendsTheWindow(GameTestHelper h) {
        h.setBlock(AT, Blocks.CALCITE);
        var p = MockPlayers.join(h, "chip_hand");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(AT.south());
            MockPlayers.trained(p, feet, Skill.ARCANA, 1);
            var body = Spellcraft.body();
            if (body == com.cybersicilian.exile_core.spellcraft.SpellBody.NONE) return null;
            h.assertTrue(body.maxMana(p) >= 10, "a fresh body can pay for a bed");
            body.addMana(p, body.maxMana(p));
            var bud = h.absolutePos(AT.above());
            var marks = FieldMarks.get(h.getLevel());
            try {
                var seed = new ItemStack(Items.AMETHYST_SHARD);
                float before = body.mana(p);
                Handwork.use(h, p, AT, seed);
                h.assertTrue(seed.isEmpty() && body.mana(p) == before - 10 && marks.sites.containsKey(bud.asLong()),
                        "a new character can pay for a bed");
                var chip = new ItemStack(Items.ECHO_SHARD);
                Handwork.use(h, p, AT.above(), chip);
                var core = marks.sites.get(bud.asLong()).getCompound(CrystalGrowth.CORE);
                h.assertTrue(chip.isEmpty() && CrystalGrowth.stats(core).schools().size() == 2, "a small bud takes another school");
                core.remove(ArcanaCraftPerks.BICHROME_KEY);
                h.setBlock(AT.above(), Blocks.LARGE_AMETHYST_BUD);
                chip = new ItemStack(Items.ECHO_SHARD);
                Handwork.use(h, p, AT.above(), chip);
                h.assertTrue(chip.getCount() == 1 && CrystalGrowth.stats(core).schools().size() == 1, "late, keep the chip");
                MockPlayers.trained(p, feet, Skill.ARCANA, 99, ArcanaCraftPerks.BICHROME);
                Handwork.use(h, p, AT.above(), chip);
                h.assertTrue(chip.isEmpty() && CrystalGrowth.stats(core).schools().size() == 2, "Bichrome works one stage later");
                return null;
            } finally {
                marks.sites.remove(bud.asLong());
                marks.setDirty();
            }
        });
    }
}
