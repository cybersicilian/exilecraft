package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * The textile room (#1188): the room joins by tag around the loom (storage through a block touching it); dyeing at a
 * dye vat in the room pays Tailoring XP, and a vat out of the room, or a plain water cauldron in it, pays nothing. The
 * vat case needs Amendments ({@code -PwithAmendments}); without it, it logs and passes. It calls the hook
 * {@code mixin/DyeVatMixin} reaches; the mixin itself is seen working only in the pack.
 *
 * <p>The room as a hub (#2676): a leather pick sends the courier to hang a barked hide from the shelf on a rack in the
 * drying yard; the rack takes the same time as one hung by hand, the board's drying chip and the rack's look-at both
 * give its rate, and once dry the courier sets the leather on the shelf by the loom. Needs Chipped and Twilight Forest
 * ({@code -PwithChipped -PwithTwilight}); without them it logs and passes.
 *
 * <p>A dyed pick (#2740): a red leather cap picked at the loom is carried off the shelf to the room's red vat, dyed
 * there through the vat's own use (the same red as a cap dipped by hand), set on the shelf by the loom, and pays its
 * picker the hand's Tailoring; its row shows a red-dye chip. Needs Chipped and Amendments ({@code -PwithAmendments}).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TextileRoomGameTest {
    private TextileRoomGameTest() {}

    private static final BlockPos LOOM = new BlockPos(2, 1, 2);

    /** Chipped's loom table, the room's hub (#2413); air without Chipped. */
    private static Block loomTable() {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("chipped", "loom_table"));
    }

    private static boolean noLoomTable(GameTestHelper h) {
        if (loomTable() != Blocks.AIR) return false;
        ExileCore.LOGGER.info("TextileRoomGameTest: no loom table without Chipped; run with -PwithChipped");
        h.succeed();
        return true;
    }

    @GameTest(template = "empty")
    public static void theRoomJoinsByTagAroundTheLoom(GameTestHelper h) {
        if (noLoomTable(h)) return;
        h.setBlock(LOOM, loomTable());
        h.setBlock(LOOM.east(), Blocks.BARREL);
        h.setBlock(LOOM.east(2), Blocks.CHEST);   // touches the barrel, not the loom
        Workshop.Layout room = TextileRoom.room(h.getLevel(), h.absolutePos(LOOM.east(2)));
        h.assertTrue(room.has(TextileRoom.LOOM), "from the far shelf, the room has its loom: " + room.kinds());
        h.assertTrue(room.has(WorkshopScanner.STORAGE), "the shelves join the room: " + room.kinds());
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dyeingAtAVatInTheRoomPaysTailoring(GameTestHelper h) {
        Block vat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("amendments", "dye_cauldron"));
        if (noLoomTable(h)) return;
        if (vat == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileRoomGameTest: no dye vat without Amendments; run with -PwithAmendments");
            h.succeed();
            return;
        }
        ServerPlayer p = MockPlayers.join(h, "exile_dyer");
        try {
            h.setBlock(LOOM.above(3), vat);   // no loom touches it
            BlockPos out = h.absolutePos(LOOM.above(3));
            h.assertFalse(TextileRoom.dyed(p, h.getLevel(), out, h.getLevel().getBlockState(out)), "a vat with no loom pays nothing");

            h.setBlock(LOOM, loomTable());
            h.setBlock(LOOM.west(), Blocks.WATER_CAULDRON);
            BlockPos water = h.absolutePos(LOOM.west());
            h.assertFalse(TextileRoom.dyed(p, h.getLevel(), water, h.getLevel().getBlockState(water)), "a water cauldron is no dye vat");

            h.setBlock(LOOM.east(), vat);
            BlockPos in = h.absolutePos(LOOM.east());
            long before = ExileXp.of(p).xp(Skill.TAILORING);
            h.assertTrue(TextileRoom.dyed(p, h.getLevel(), in, h.getLevel().getBlockState(in)), "the room's vat pays");
            h.assertTrue(ExileXp.of(p).xp(Skill.TAILORING) > before, "dyeing in the textile room trains Tailoring");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aHideTheLoomHangsDriesInTheRacksOwnTimeAndShowsItsRate(GameTestHelper h) {
        Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack"));
        if (noLoomTable(h)) return;
        if (rack == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileRoomGameTest: no drying rack without Twilight Forest; run with -PwithTwilight");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        h.setBlock(LOOM, loomTable());
        h.setBlock(LOOM.east(), Blocks.BARREL);   // the shelf by the loom
        h.setBlock(LOOM.west(3), rack);           // the drying yard: in reach, touching nothing of the room
        BlockPos loom = h.absolutePos(LOOM), yard = h.absolutePos(LOOM.west(3)), shelf = h.absolutePos(LOOM.east());
        IItemHandler barrel = level.getCapability(Capabilities.ItemHandler.BLOCK, shelf, null);
        h.assertTrue(barrel != null, "the barrel has no item handler");
        barrel.insertItem(0, new ItemStack(CampfireRegistry.BARKED_HIDE.get()), false);

        List<TextileHub.Pick> picks = TextileHub.picks(level, loom);
        int leather = -1;
        for (int i = 0; i < picks.size(); i++) if (picks.get(i).product().is(Items.LEATHER)) leather = i;
        h.assertTrue(leather >= 0, "the loom offers leather from a barked hide on the shelf: " + picks);
        CompoundTag hub = new CompoundTag();
        h.assertTrue(TextileHub.pick(level, loom, hub, leather, null), "the pick queues a job");
        for (int i = 0; i < 400 && DryingRacks.read(level, yard).empty(); i++) TextileHub.tick(level, loom, hub);
        DryingRacks.Rack hung = DryingRacks.read(level, yard);
        h.assertTrue(hung.hung().is(CampfireRegistry.BARKED_HIDE.get()), "the courier hung the hide: " + hung.hung());
        h.assertTrue(count(barrel, CampfireRegistry.BARKED_HIDE.get()) == 0, "the hide came off the shelf");

        // The same hide hung by hand on a second rack: the rack's time is the same, the recipe's own.
        h.setBlock(LOOM.west(3).north(2), rack);
        BlockPos byHand = h.absolutePos(LOOM.west(3).north(2));
        ServerPlayer p = MockPlayers.join(h, "exile_tanner");
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CampfireRegistry.BARKED_HIDE.get()));
            level.getBlockState(byHand).useItemOn(p.getMainHandItem(), level, p, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(byHand), Direction.UP, byHand, false));
        } finally {
            MockPlayers.leave(p);
        }
        DryingRacks.Rack hand = DryingRacks.read(level, byHand);
        h.assertTrue(!hand.empty() && hand.total() == hung.total() && hung.total() > 0,
                "the hub's hide takes the rack's own time: " + hung.total() + " ticks, by hand " + hand.total());

        // The board's drying chip and the rack's look-at both give the rate.
        List<MachinePanel.Job> jobs = TextileHub.jobs(level, loom, hub);
        h.assertTrue(jobs.size() == 2, "the hub's hide and the hand's are two rows: " + jobs.size());
        MachinePanel.Job row = jobs.stream().filter(j -> yard.equals(j.at())).findFirst().orElse(null);
        h.assertTrue(row != null && row.chips().stream().anyMatch(c -> c.kind() == ProcessJob.Kind.WORK
                && c.status() == ProcessJob.Status.RUNNING && c.figure().contains("×")), "the drying chip shows time left and rate");
        Tell tell = DryingRacks.tell(level, yard);
        h.assertTrue(tell != null && tell.figures().stream().anyMatch(f -> f.line().equals(DryingRacks.RATE_LINE)),
                "the rack's look-at gives its rate");

        // Dried (its clock run to the end), the courier takes the leather to the shelf by the loom.
        BlockEntity be = level.getBlockEntity(yard);
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        tag.putInt("dry_time", tag.getInt("total_dry_time"));
        be.loadWithComponents(tag, level.registryAccess());
        h.onEachTick(() -> TextileHub.tick(level, loom, hub));
        h.succeedWhen(() -> h.assertTrue(count(barrel, Items.LEATHER) == 1, "the leather is on the shelf by the loom"));
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void aDyedPickIsDyedAtTheVatAsByHandAndShelved(GameTestHelper h) {
        Block vat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("amendments", "dye_cauldron"));
        if (noLoomTable(h)) return;
        if (vat == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileRoomGameTest: no dye vat without Amendments; run with -PwithAmendments");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        h.setBlock(LOOM, loomTable());
        h.setBlock(LOOM.east(), Blocks.BARREL);
        h.setBlock(LOOM.west(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        BlockPos loom = h.absolutePos(LOOM), shelf = h.absolutePos(LOOM.east()), at = h.absolutePos(LOOM.west());
        IItemHandler barrel = level.getCapability(Capabilities.ItemHandler.BLOCK, shelf, null);
        h.assertTrue(barrel != null, "the barrel has no item handler");
        ServerPlayer picker = MockPlayers.join(h, "exile_dye_picker"), hand = MockPlayers.join(h, "exile_dye_hand"),
                ref = MockPlayers.join(h, "exile_dye_ref");
        try {
            use(level, hand, at, new ItemStack(Items.RED_DYE));   // the hand's way to a vat: red dye into the water
            h.assertTrue(TextileDye.colour(level, at).orElse(null) == DyeColor.RED, "the water became a red vat: " + level.getBlockState(at));
            long refBefore = ExileXp.of(ref).xp(Skill.TAILORING);
            TextileRoom.dyed(ref, level, at, level.getBlockState(at));
            long handPays = ExileXp.of(ref).xp(Skill.TAILORING) - refBefore;

            hand.getInventory().clearContent();
            use(level, hand, at, new ItemStack(Items.LEATHER_HELMET));   // a cap dipped by hand
            ItemStack byHand = ItemStack.EMPTY;
            for (int i = 0; i < hand.getInventory().getContainerSize(); i++)
                if (hand.getInventory().getItem(i).has(DataComponents.DYED_COLOR)) byHand = hand.getInventory().getItem(i);
            h.assertTrue(!byHand.isEmpty(), "the hand dyed a cap at the vat");

            barrel.insertItem(0, new ItemStack(Items.LEATHER_HELMET), false);
            List<TextileHub.Pick> picks = TextileHub.picks(level, loom);
            int red = -1;
            for (int i = 0; i < picks.size(); i++) if (picks.get(i).product().is(Items.LEATHER_HELMET) && "red".equals(picks.get(i).dye())) red = i;
            h.assertTrue(red >= 0, "the loom offers a red cap from the shelf and the red vat: " + picks);
            CompoundTag hub = new CompoundTag();
            long before = ExileXp.of(picker).xp(Skill.TAILORING);
            h.assertTrue(TextileHub.pick(level, loom, hub, red, picker.getUUID()), "the pick queues a job");
            h.assertTrue(TextileHub.jobs(level, loom, hub).get(0).chips().stream()
                    .anyMatch(c -> c.kind() == ProcessJob.Kind.CARRY && c.icon().is(Items.RED_DYE)), "the row shows a dye chip in its colour");

            for (int i = 0; i < 400 && dyed(barrel).isEmpty(); i++) TextileHub.tick(level, loom, hub);
            ItemStack shelved = dyed(barrel);
            h.assertTrue(!shelved.isEmpty(), "the dyed cap is on the shelf by the loom");
            h.assertTrue(count(barrel, Items.LEATHER_HELMET) == 1, "one cap went out and one came back");
            h.assertTrue(java.util.Objects.equals(shelved.get(DataComponents.DYED_COLOR), byHand.get(DataComponents.DYED_COLOR)),
                    "the vat dyed it as it dyes by hand: " + shelved.get(DataComponents.DYED_COLOR) + " vs " + byHand.get(DataComponents.DYED_COLOR));
            long gained = ExileXp.of(picker).xp(Skill.TAILORING) - before;
            h.assertTrue(gained > 0 && gained == handPays, "the picker is paid the hand's Tailoring: " + gained + ", by hand " + handPays);
            h.succeed();
        } finally {
            MockPlayers.leave(picker);
            MockPlayers.leave(hand);
            MockPlayers.leave(ref);
        }
    }

    /** Leather takes a plain dye on the grid (#2747): the rule a dye vat dyes by, so the dye road has a rack product to dye. */
    @GameTest(template = "empty")
    public static void leatherTakesADyeOnTheGrid(GameTestHelper h) {
        ItemStack red = TextileDye.dyed(h.getLevel(), new ItemStack(Items.LEATHER), DyeColor.RED);
        h.assertTrue(red.is(Items.LEATHER) && red.get(DataComponents.BASE_COLOR) == DyeColor.RED, "red dye makes red leather: " + red);
        ItemStack blue = TextileDye.dyed(h.getLevel(), red, DyeColor.BLUE);
        h.assertTrue(blue.get(DataComponents.BASE_COLOR) == DyeColor.BLUE, "dyed leather takes another dye: " + blue);
        h.succeed();
    }

    /**
     * Clothes cut from dyed leather keep its colour (#2787, {@code exile_core:shaped_colour}): a belt, shoes and gloves of
     * red leather are red; of plain leather, their own colour (no {@code base_color}).
     */
    @GameTest(template = "empty")
    public static void clothesCutFromDyedLeatherKeepItsColour(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ItemStack red = TextileDye.dyed(level, new ItemStack(Items.LEATHER), DyeColor.RED), cord = new ItemStack(Items.STRING);
        for (ItemStack leather : List.of(red, new ItemStack(Items.LEATHER))) {
            DyeColor want = leather.get(DataComponents.BASE_COLOR);
            ItemStack e = ItemStack.EMPTY;
            record Cut(String id, CraftingInput in) {}
            for (Cut cut : List.of(new Cut("belt", CraftingInput.of(3, 1, List.of(leather, cord, leather))),
                    new Cut("shoes", CraftingInput.of(3, 2, List.of(leather, cord, leather, leather, e, leather))),
                    new Cut("gloves", CraftingInput.of(3, 2, List.of(leather, e, leather, cord, e, cord))))) {
                CraftingInput in = cut.in();
                ItemStack out = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, in, level)
                        .map(r -> r.value().assemble(in, level.registryAccess())).orElse(ItemStack.EMPTY);
                h.assertTrue(BuiltInRegistries.ITEM.getKey(out.getItem()).equals(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "clothes/" + cut.id())),
                        "the grid cuts " + cut.id() + " from leather: " + out);
                h.assertTrue(out.get(DataComponents.BASE_COLOR) == want, cut.id() + " of " + (want == null ? "plain" : want.getName())
                        + " leather is " + (want == null ? "its own colour" : want.getName()) + ": " + out.get(DataComponents.BASE_COLOR));
            }
        }
        h.succeed();
    }

    /**
     * The rack road dyed (#2747): a red leather pick hangs a barked hide from the shelf on the yard's rack, and once dry
     * the courier carries the leather to the room's red vat, which dyes it as it dyes leather dipped by hand, then sets
     * it on the shelf by the loom. The red card shows only once a vat of the room holds red. Needs Chipped, Twilight
     * Forest and Amendments ({@code -PwithChipped -PwithTwilight -PwithAmendments}).
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void aDyedRackPickHangsDriesAndIsDyedAtTheVat(GameTestHelper h) {
        Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack"));
        Block vat = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("amendments", "dye_cauldron"));
        if (noLoomTable(h)) return;
        if (rack == Blocks.AIR || vat == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileRoomGameTest: the dyed rack road needs Twilight Forest and Amendments; run with -PwithTwilight -PwithAmendments");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        h.setBlock(LOOM, loomTable());
        h.setBlock(LOOM.east(), Blocks.BARREL);
        h.setBlock(LOOM.north(), Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, 3));
        h.setBlock(LOOM.west(3), rack);   // the drying yard: in reach, touching nothing of the room
        BlockPos loom = h.absolutePos(LOOM), shelf = h.absolutePos(LOOM.east()), at = h.absolutePos(LOOM.north()),
                yard = h.absolutePos(LOOM.west(3));
        IItemHandler barrel = level.getCapability(Capabilities.ItemHandler.BLOCK, shelf, null);
        h.assertTrue(barrel != null, "the barrel has no item handler");
        barrel.insertItem(0, new ItemStack(CampfireRegistry.BARKED_HIDE.get()), false);
        h.assertTrue(redLeather(TextileHub.picks(level, loom)) < 0, "no red card while no vat holds red");

        ServerPlayer hand = MockPlayers.join(h, "exile_rack_dye_hand");
        ItemStack byHand = ItemStack.EMPTY;
        try {
            use(level, hand, at, new ItemStack(Items.RED_DYE));   // the hand's way to a vat: red dye into the water
            h.assertTrue(TextileDye.colour(level, at).orElse(null) == DyeColor.RED, "the water became a red vat: " + level.getBlockState(at));
            hand.getInventory().clearContent();
            use(level, hand, at, new ItemStack(Items.LEATHER));   // leather dipped by hand
            for (int i = 0; i < hand.getInventory().getContainerSize(); i++)
                if (hand.getInventory().getItem(i).has(DataComponents.BASE_COLOR)) byHand = hand.getInventory().getItem(i).copy();
        } finally {
            MockPlayers.leave(hand);
        }
        h.assertTrue(byHand.get(DataComponents.BASE_COLOR) == DyeColor.RED, "the hand dyed leather red at the vat: " + byHand);

        List<TextileHub.Pick> picks = TextileHub.picks(level, loom);
        int red = redLeather(picks);
        h.assertTrue(red >= 0, "the loom offers red leather from a barked hide and the red vat: " + picks);
        h.assertTrue(picks.get(red).product().get(DataComponents.BASE_COLOR) == DyeColor.RED, "the card shows the leather red");
        CompoundTag hub = new CompoundTag();
        h.assertTrue(TextileHub.pick(level, loom, hub, red, null), "the pick queues a job");
        for (int i = 0; i < 400 && DryingRacks.read(level, yard).empty(); i++) TextileHub.tick(level, loom, hub);
        h.assertTrue(DryingRacks.read(level, yard).hung().is(CampfireRegistry.BARKED_HIDE.get()), "the courier hung the hide");

        BlockEntity be = level.getBlockEntity(yard);   // dried: its clock run to the end
        CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        tag.putInt("dry_time", tag.getInt("total_dry_time"));
        be.loadWithComponents(tag, level.registryAccess());
        ItemStack dipped = byHand;
        h.onEachTick(() -> TextileHub.tick(level, loom, hub));   // the rack turns the hide to leather on its own tick
        h.succeedWhen(() -> {
            ItemStack shelved = shelvedRed(barrel);
            h.assertTrue(!shelved.isEmpty(), "the red leather is on the shelf by the loom");
            h.assertTrue(ItemStack.isSameItemSameComponents(shelved, dipped), "the vat dyed it as it dyes by hand: " + shelved + " vs " + dipped);
            h.assertTrue(count(barrel, Items.LEATHER) == 1, "one leather, dyed, and nothing plain left behind");
        });
    }

    private static int redLeather(List<TextileHub.Pick> picks) {
        for (int i = 0; i < picks.size(); i++) if (picks.get(i).product().is(Items.LEATHER) && "red".equals(picks.get(i).dye())) return i;
        return -1;
    }

    private static ItemStack shelvedRed(IItemHandler items) {
        for (int i = 0; i < items.getSlots(); i++)
            if (items.getStackInSlot(i).is(Items.LEATHER) && items.getStackInSlot(i).get(DataComponents.BASE_COLOR) == DyeColor.RED) return items.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    /** {@code p} uses {@code stack} on {@code at} as a click does: the use event, then the block's own use. */
    private static void use(ServerLevel level, ServerPlayer p, BlockPos at, ItemStack stack) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        p.gameMode.useItemOn(p, level, stack, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
    }

    private static ItemStack dyed(IItemHandler items) {
        for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).has(DataComponents.DYED_COLOR)) return items.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    private static int count(IItemHandler items, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < items.getSlots(); i++) if (items.getStackInSlot(i).is(item)) n += items.getStackInSlot(i).getCount();
        return n;
    }
}
