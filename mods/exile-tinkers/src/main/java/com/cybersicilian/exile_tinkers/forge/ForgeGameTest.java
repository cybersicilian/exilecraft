package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile.rules.forging.Temper;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * #141's done check, headless: a steel head heated, struck on a steel anvil, quenched and tempered comes out a
 * Tinkers part, and the tool built from it carries its quality and temper. Also the Act 0 tier (cold copper on a
 * stone anvil, quality capped low) and the gates (steel refuses a softer anvil, iron refuses to be struck cold).
 * Strikes go through {@link WorkpieceBlockEntity#strike} with explicit game times, so no ticking is needed.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ForgeGameTest {
    private static final ResourceLocation WATER = ExileTinkers.id("water");

    private ForgeGameTest() {
    }

    @GameTest(template = "empty",batch="perk_verbs")
    public static void onlyTheTreatedPartAddsASpringBack(GameTestHelper helper) {
        ItemStack head=new ItemStack(item("tconstruct:pick_head"));
        var raw=new Forged(ForgeQuality.PLAIN,Optional.of(Temper.SOFT),"Test",ResourceLocation.parse("tconstruct:steel"));
        var edge=raw.quenched(Temper.STRAW,true);
        helper.assertTrue(edge.differential() && !raw.quenched(Temper.STRAW,false).differential()
                && !edge.withTemper(Temper.SOFT).differential(),"only the trained straw quench");
        head.set(Forge.FORGED.get(),edge);
        IModifiable pickaxe=(IModifiable)item("tconstruct:pickaxe");
        ToolStack tool=ToolStack.from(ToolBuildHandler.buildItemRandomMaterials(pickaxe,helper.getLevel().random));
        ForgedTools.apply(tool,List.of(head,ItemStack.EMPTY),Optional.empty());
        var edgeId=ForgedTools.temperModifier(Temper.STRAW);
        var back=ForgedTools.temperModifier(Temper.BLUE);
        helper.assertTrue(tool.getUpgrades().getLevel(edgeId)==1 && tool.getUpgrades().getLevel(back)==1,"both traits");
        PartGrades.swap(tool,0,new ItemStack(item("tconstruct:pick_head")));
        helper.assertTrue(tool.getUpgrades().getLevel(back)==0,"removing the treated part removes the extra trait");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void steelHeadHeatedStruckQuenchedTempered(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        while (ExileSkills.level(smith, Skill.SMITHING) < Smith.TEMPERING_LEVEL) {
            ExileXp.grantLevel(smith, Skill.SMITHING);
        }
        long now = level.getGameTime();
        ItemStack steel = new ItemStack(item("tconstruct:steel_ingot"), 2);
        ForgeEvents.heat(steel, HeatLevel.HOT.celsius(), 200, now, 0);
        WorkpieceBlockEntity piece = lay(helper, Forge.STEEL_ANVIL.get().defaultBlockState(), steel, now);
        ItemStack head = forge(helper, smith, piece, now + 10);
        if (head == null) {
            return;
        }
        Forged forged = head.get(Forge.FORGED.get());
        if (!head.is(item("tconstruct:pick_head")) || forged == null || forged.quality() != ForgeQuality.SUPERIOR
                || !"tconstruct:steel".equals(IMaterialItem.getMaterialFromStack(head).toString())
                || forged.temper().orElse(null) != Temper.SOFT || !head.has(Forge.HEAT.get())) {
            helper.fail("expected a hot, soft, Superior steel pick head, got " + head + " " + forged);
            return;
        }
        ForgeTable.Metal metal = ForgeTable.metalFor(head).orElseThrow();
        ForgeTable.Quench water = new ForgeTable.Quench(WATER, null, List.of(), 0.0, 0);
        long quenchAt = now + 200;
        double temp = Heat.of(head, quenchAt);
        Temper expected = Temper.at(temp, metal.workTemp());
        ForgeEvents.quench(smith, head, metal, water, helper.absolutePos(BlockPos.ZERO), quenchAt);
        Forged quenched = head.get(Forge.FORGED.get());
        if (quenched == null || quenched.temper().orElse(null) != expected || expected == Temper.SOFT
                || head.has(Forge.HEAT.get())) {
            helper.fail("quench at " + (int) temp + " °C: expected " + expected + ", got " + quenched);
            return;
        }
        // Assembly: the tool built from the head with a Superior fit carries its grade and temper (the head alone
        // is laid in here, so the grade is the head's and the fit's, both Superior).
        IModifiable pickaxe = (IModifiable) item("tconstruct:pickaxe");
        ToolStack tool = ToolStack.from(ToolBuildHandler.buildItemRandomMaterials(pickaxe, level.random));
        if (!ForgedTools.apply(tool, List.of(head, ItemStack.EMPTY), Optional.of(ForgeQuality.SUPERIOR))
                || tool.getUpgrades().getLevel(ForgedTools.qualityModifier(ForgeQuality.SUPERIOR)) != 1
                || tool.getUpgrades().getLevel(ForgedTools.temperModifier(expected)) != 1) {
            helper.fail("the tool did not take the forged head's quality and temper: " + tool.getUpgrades());
            return;
        }
        // A part swap at the station re-grades it (#393): a Plain head with the Superior fit kept gives Fine.
        PartGrades.swap(tool, 0, new ItemStack(item("tconstruct:pick_head")));
        if (tool.getUpgrades().getLevel(ForgedTools.qualityModifier(ForgeQuality.FINE)) != 1
                || tool.getUpgrades().getLevel(ForgedTools.qualityModifier(ForgeQuality.SUPERIOR)) != 0) {
            helper.fail("swapping in a Plain head did not re-grade the tool to Fine: " + tool.getUpgrades());
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void chalkTopUpLiftAndFinish(GameTestHelper h) {
        ServerPlayer smith = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "chalk_test"));
        long now = h.getLevel().getGameTime();
        WorkpieceBlockEntity piece = lay(h, Blocks.STONE.defaultBlockState(), new ItemStack(Items.COPPER_INGOT), now);
        h.assertTrue(piece.chalk(smith, now), "First tap should reveal a target");
        Work preview = piece.piece().get(Forge.WORK.get());
        h.assertTrue(preview != null && !preview.started(), "Chalking scored a blow");
        int wheel = ForgeTable.partsFor(ForgeTable.metalFor(piece.piece()).orElseThrow()).size();
        for (int i = 0; i < wheel && !piece.piece().get(Forge.WORK.get()).result().equals(
                ResourceLocation.parse("tconstruct:pick_head")); i++) piece.cycle(smith, now);
        Work pick = piece.piece().get(Forge.WORK.get());
        h.assertTrue(pick.result().equals(ResourceLocation.parse("tconstruct:pick_head")), "No copper pick available");
        ItemStack other = piece.piece().copy();
        h.assertTrue(!piece.add(smith, other, now) && other.getCount() == 1, "A second workpiece became loose stock");
        ItemStack loose = new ItemStack(Items.COPPER_INGOT, 2);
        piece.add(smith, loose, now);
        piece.add(smith, loose, now);
        h.assertTrue(loose.getCount() == 1 && piece.piece().getCount() == 2, "Expected exactly one ingot added");
        h.assertTrue(pick.equals(piece.piece().get(Forge.WORK.get())), "Adding metal lost the outline");
        int[] at = DrawGrid.bestBlow(pick.draw());
        h.assertTrue(piece.blow(smith, at[0], at[1], now + 10) == WorkpieceBlockEntity.Strike.STRUCK,
                "Could not draw the funded outline");
        Work struck = piece.piece().get(Forge.WORK.get());
        ItemStack lifted = piece.takePiece();
        ForgeEvents.heat(lifted, HeatLevel.FIRE.celsius(), 120, now + 140, 0);
        piece.lay(lifted, now + 140);
        h.assertTrue(struck.equals(piece.piece().get(Forge.WORK.get())), "Reheating erased the blow");
        ItemStack made = forge(h, smith, piece, now + 150);
        h.assertTrue(made != null && made.is(item("tconstruct:pick_head")), "Wrong part after resuming");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void ironFlareLeavesTimeToCarry(GameTestHelper h) {
        double work = ForgeTable.metalFor(new ItemStack(Items.IRON_INGOT)).orElseThrow().workTemp();
        ServerPlayer smith = FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(
                java.util.UUID.randomUUID(), "fire_test"));
        smith.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_INGOT, 4));
        ForgeEvents.heatInHand(smith, net.minecraft.world.InteractionHand.MAIN_HAND,
                ForgeTable.metalFor(smith.getMainHandItem()).orElseThrow(), HeatLevel.FIRE,
                h.absolutePos(new BlockPos(1, 1, 1)), h.getLevel().getGameTime());
        h.assertTrue(smith.getMainHandItem().getCount() == 1 && smith.getMainHandItem().has(Forge.HEAT.get())
                && smith.getInventory().countItem(Items.IRON_INGOT) == 4, "Heating did not separate one ingot");
        double fire = HeatLevel.FIRE.celsius();
        double ready = ForgeEvents.carryHeat(work, fire, 0);
        ItemStack iron = smith.getMainHandItem();
        long start = h.getLevel().getGameTime(), now = start;
        while (Heat.of(iron, now) < ready && now - start < 400) {
            now += ForgeEvents.HEAT_STEP;
            ForgeEvents.heatInHand(smith, net.minecraft.world.InteractionHand.MAIN_HAND,
                    ForgeTable.metalFor(iron).orElseThrow(), HeatLevel.FIRE, h.absolutePos(new BlockPos(1, 1, 1)), now);
        }
        h.assertTrue(now - start < 400 && Heat.of(iron, now + 80) >= work, "Iron chilled before the first blow");
        h.assertTrue(ForgeEvents.carryHeat(work, work - 1, 0) == work, "A weak fire gave a false flare");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void coldCopperOnAStoneAnvil(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        long now = level.getGameTime();
        WorkpieceBlockEntity piece = lay(helper, Blocks.STONE.defaultBlockState(), new ItemStack(Items.COPPER_INGOT, 2),
                now);
        ItemStack head = forge(helper, smith, piece, now + 10);
        if (head == null) {
            return;
        }
        Forged forged = head.get(Forge.FORGED.get());
        if (!head.is(item("tconstruct:pick_head")) || forged == null || forged.quality().atLeast(ForgeQuality.FINE)
                || forged.temper().isPresent()
                || !"tconstruct:copper".equals(IMaterialItem.getMaterialFromStack(head).toString())) {
            helper.fail("expected a Plain-or-worse copper pick head with no temper, got " + head + " " + forged);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anvilAndHeatGates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        long now = level.getGameTime();
        ItemStack steel = new ItemStack(item("tconstruct:steel_ingot"), 2);
        ForgeEvents.heat(steel, HeatLevel.HOT.celsius(), 200, now, 0);
        int required = ForgeTable.metalFor(steel).orElseThrow().anvil();
        helper.assertTrue(AnvilMetal.requirement(required).getString().contains("Steel Anvil"),
                "steel should point the smith to a Steel Anvil");
        WorkpieceBlockEntity onIron = lay(helper, Forge.IRON_ANVIL.get().defaultBlockState(), steel, now);
        if (onIron.blow(smith, 9, 3, now + 10) != WorkpieceBlockEntity.Strike.NONE) {
            helper.fail("steel was struck on an iron anvil");
            return;
        }
        WorkpieceBlockEntity coldIron = lay(helper, new BlockPos(3, 1, 1), Forge.IRON_ANVIL.get().defaultBlockState(),
                new ItemStack(Items.IRON_INGOT, 2), now);
        // The first blow below working heat is knocked back with the heat mark and chalks nothing (#2677); the next
        // chalks the first part (a pick head, its lump at (9, 3)) and lands on the lump, cold.
        WorkpieceBlockEntity.Strike warned = coldIron.blow(smith, 9, 3, now + 10);
        if (warned != WorkpieceBlockEntity.Strike.NONE || coldIron.piece().has(Forge.WORK.get())) {
            helper.fail("the first cold blow should be knocked back: " + warned + " " + coldIron.piece().get(Forge.WORK.get()));
            return;
        }
        WorkpieceBlockEntity.Strike cold = coldIron.blow(smith, 9, 3, now + 10 + WorkpieceBlockEntity.STRIKE_TICKS);
        Work struck = coldIron.piece().get(Forge.WORK.get());
        if (cold != WorkpieceBlockEntity.Strike.STRUCK || struck == null || !struck.draw().cracked().has(9, 3)) {
            helper.fail("cold iron should crack where it is struck: " + cold + " " + struck);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aThinnedPixelShowsOnTheHead(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        long now = level.getGameTime();
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 2);
        ForgeEvents.heat(iron, HeatLevel.HOT.celsius(), 200, now, 0);
        WorkpieceBlockEntity piece = lay(helper, Forge.IRON_ANVIL.get().defaultBlockState(), iron, now);
        piece.cycle(smith, now);
        if (piece.blow(smith, 9, 3, now + 1) != WorkpieceBlockEntity.Strike.STRUCK) {
            helper.fail("the blow on the lump was refused");
            return;
        }
        ItemStack head = forge(helper, smith, piece, now + 1);
        if (head == null) {
            return;
        }
        Forged forged = head.get(Forge.FORGED.get());
        Carved marks = head.get(Forge.CARVED.get());
        if (forged == null || forged.quality().atLeast(ForgeQuality.SUPERIOR) || marks == null
                || !marks.rough().has(9, 3) || !marks.missing().isEmpty()) {
            helper.fail("expected a head below Superior, thinned at (9, 3) and whole; got " + forged + " " + marks);
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void ironHelmetPlatingOnTheWheel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer smith = FakePlayerFactory.getMinecraft(level);
        smith.getInventory().clearContent();
        long now = level.getGameTime();
        ItemStack iron = new ItemStack(Items.IRON_INGOT, 3);
        ForgeEvents.heat(iron, HeatLevel.HOT.celsius(), 400, now, 0);
        WorkpieceBlockEntity piece = lay(helper, Forge.IRON_ANVIL.get().defaultBlockState(), iron, now);
        ResourceLocation plating = ResourceLocation.parse("tconstruct:helmet_plating");
        // Once round the whole wheel: the gun forms keep growing it (#1009), so no fixed turn count holds.
        int wheel = ForgeTable.metalFor(piece.piece()).map(m -> ForgeTable.partsFor(m).size()).orElse(0);
        for (int turns = 0; turns < wheel; turns++) {
            piece.cycle(smith, now);
            Work work = piece.piece().get(Forge.WORK.get());
            if (work != null && work.result().equals(plating)) {
                break;
            }
        }
        Work chosen = piece.piece().get(Forge.WORK.get());
        if (chosen == null || !chosen.result().equals(plating)) {
            helper.fail("no helmet plating on the iron wheel: " + chosen);
            return;
        }
        ItemStack made = forge(helper, smith, piece, now + 1);
        if (made == null) {
            return;
        }
        if (!made.is(item("tconstruct:helmet_plating"))
                || !"tconstruct:iron".equals(IMaterialItem.getMaterialFromStack(made).toString())) {
            helper.fail("expected an iron helmet plating, got " + made);
            return;
        }
        helper.succeed();
    }

    /** The Materials tab's metals have rows; the cobalt family needs a Blazing fire and the steel anvil (#305). */
    @GameTest(template = "empty")
    public static void everyForgeableMetalHasARow(GameTestHelper helper) {
        for (String id : List.of("copper", "bronze", "iron", "steel", "rose_gold", "electrum", "lead", "silver",
                "amethyst_bronze", "bellbronze", "scorchsteel", "cobalt", "manyullyn", "hepatizon")) {
            if (ForgeTable.metal(ExileTinkers.id(id)).isEmpty()) {
                helper.fail("no forging row for " + id);
                return;
            }
        }
        ForgeTable.Metal cobalt = ForgeTable.metalFor(new ItemStack(item("tconstruct:cobalt_ingot"))).orElse(null);
        if (cobalt == null || cobalt.workTemp() <= HeatLevel.HOT.celsius()
                || cobalt.workTemp() > HeatLevel.BLAZING.celsius() || cobalt.anvil() < 2) {
            helper.fail("cobalt should work only from a Blazing fire, on the steel anvil: " + cobalt);
            return;
        }
        ForgeTable.Metal scorch = ForgeTable.metal(ExileTinkers.id("scorchsteel")).orElseThrow();
        if (!scorch.quenchIn().equals(List.of(ExileTinkers.id("lava")))) {
            helper.fail("scorchsteel quenches in lava only: " + scorch.quenchIn());
            return;
        }
        helper.succeed();
    }

    private static WorkpieceBlockEntity lay(GameTestHelper helper, BlockState anvil, ItemStack metal, long now) {
        return lay(helper, new BlockPos(1, 1, 1), anvil, metal, now);
    }

    static WorkpieceBlockEntity lay(GameTestHelper helper, BlockPos at, BlockState anvil, ItemStack metal,
                                            long now) {
        helper.setBlock(at, anvil);
        BlockPos top = at.above();
        helper.setBlock(top, Forge.WORKPIECE.get().defaultBlockState().setValue(WorkpieceBlock.FACING, Direction.EAST));
        WorkpieceBlockEntity entity = (WorkpieceBlockEntity) helper.getBlockEntity(top);
        entity.lay(metal, now);
        return entity;
    }

    /** Picks the first part on the wheel (unless one is chosen) and draws it out blow by blow; the part made. */
    static ItemStack forge(GameTestHelper helper, ServerPlayer smith, WorkpieceBlockEntity piece, long now) {
        if (piece.piece().get(Forge.WORK.get()) == null) {
            piece.cycle(smith, now);
        }
        Work work = piece.piece().get(Forge.WORK.get());
        if (work == null) {
            helper.fail("no part was chosen");
            return null;
        }
        WorkpieceBlockEntity.Strike last = WorkpieceBlockEntity.Strike.NONE;
        for (int[] at = DrawGrid.bestBlow(work.draw()); at != null && last != WorkpieceBlockEntity.Strike.DONE; ) {
            now += WorkpieceBlockEntity.STRIKE_TICKS;
            last = piece.blow(smith, at[0], at[1], now);
            if (last == WorkpieceBlockEntity.Strike.NONE) {
                helper.fail("the blow at (" + at[0] + ", " + at[1] + ") was refused");
                return null;
            }
            Work after = piece.piece().get(Forge.WORK.get());
            at = after == null ? null : DrawGrid.bestBlow(after.draw());
        }
        if (last != WorkpieceBlockEntity.Strike.DONE) {
            helper.fail("the piece was not finished");
            return null;
        }
        for (ItemStack stack : smith.getInventory().items) {
            if (stack.has(Forge.FORGED.get())) {
                return stack;
            }
        }
        helper.fail("the smith holds no forged part");
        return null;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
