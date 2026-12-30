package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.api.MockPlayers;
import dan200.computercraft.shared.turtle.blocks.TurtleBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registered by ProgramDesk only when CC: Tweaked is present. */
@PrefixGameTestTemplate(false)
public final class ProgrammingGameTest {
    private ProgrammingGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void notesFollowTheFileAndNeverItsReplacement(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var authors = ProgramAuthors.get(server);
        int id = -3705;
        var writer = UUID.randomUUID();
        try {
            ProgramAuthors.written(server, id, "/shop/a.lua", writer);
            var file = authors.file(id, "shop//a.lua");
            h.assertTrue(file.notes().annotate(3, "light the furnace"), "note rejected");
            ProgramAuthors.ran(server, id, "shop/a.lua");
            h.assertTrue(file.notes().opened() == 1 && file.paidDay() == Long.MIN_VALUE, "sleeping author");
            ProgramAuthors.carried(server, id, "shop/a.lua", "shop/b", false);
            ProgramAuthors.carried(server, id, "shop/b", "shop/c", true);
            var copied = authors.file(id, "/shop/c").notes();
            h.assertTrue(authors.file(id, "shop/b") == null && copied.read().equals("3 light the furnace"),
                    "move lost notes or left an orphan");
            copied.annotate(3, "-");
            var data = new CompoundTag();
            file.notes().save(data);
            h.assertTrue(LineNotes.load(data).read().equals("3 light the furnace") && copied.read().isEmpty(),
                    "edits aliased another program or failed to persist");
            ProgramAuthors.written(server, id, "shop/a.lua", UUID.randomUUID());
            h.assertTrue(authors.file(id, "shop/a.lua").notes().read().isEmpty(), "kept another author's notes");
            ProgramAuthors.carried(server, id, "shop", "archive", true);
            h.assertTrue(authors.file(id, "archive/c") != null && authors.file(id, "shop/c") == null,
                    "a folder move orphaned the program");
            authors.deleted(id, "archive");
            h.assertTrue(authors.file(id, "archive/c") == null, "a deleted directory kept a program");
            authors.deleted(id, "shop");
            h.assertTrue(authors.file(id, "shop/a.lua") == null && authors.file(id, "shop/c") == null,
                    "a deleted directory kept notes");
        } finally {
            authors.deleted(id, "archive");
            authors.deleted(id, "shop");
            ProgramAuthors.ran(server, id, "shop/a.lua");
        }
        h.succeed();
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void compassFollowsOneMovingTurtleWithItsCargo(GameTestHelper h) {
        var level = h.getLevel();
        var local = new BlockPos(1, 1, 1);
        var a = h.absolutePos(local);
        var b = h.absolutePos(local.east());
        var c = h.absolutePos(local.south());
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("computercraft", "turtle_normal"));
        h.setBlock(local, block);
        var p = MockPlayers.join(h, "Pilot");
        var other = MockPlayers.join(h, "Rival");
        var compass = new ItemStack(Items.COMPASS);
        try {
            p.moveTo(h.absolutePos(local.south(2)).getCenter());
            other.moveTo(h.absolutePos(local.east(2)).getCenter());
            block.setPlacedBy(level, a, level.getBlockState(a), p, new ItemStack(block));
            var turtle = (TurtleBlockEntity) level.getBlockEntity(a);
            turtle.createServerComputer();
            var brain = turtle.getAccess();
            brain.setFuelLevel(42);
            var cargo = new ItemStack(Items.EMERALD, 7);
            brain.getInventory().setItem(8, cargo.copy());
            h.assertTrue(!TurtleLinks.available(other, compass, a, false, true)
                    && TurtleLinks.available(p, compass, a, false, false) && !TurtleLinks.bound(compass)
                    && TurtleLinks.available(p, compass, a, false, true), "wrong owner or preview bound turtle");
            var duplicate = compass.copy();
            h.assertTrue(brain.teleportTo(level, b) && !TurtleLinks.available(other, compass, c, false, true)
                    && !TurtleLinks.available(p, compass, b, false, true), "bad move or invalid recall");
            h.assertTrue(TurtleLinks.available(p, compass, c, false, true)
                    && level.isEmptyBlock(a) && level.isEmptyBlock(b)
                    && level.getBlockEntity(c) instanceof TurtleBlockEntity arrived && arrived.getAccess() == brain
                    && brain.getFuelLevel() == 42 && ItemStack.matches(cargo, brain.getInventory().getItem(8)),
                    "recall lost the machine, fuel or cargo");
            h.assertTrue(TurtleLinks.available(p, compass, c, true, true) && !TurtleLinks.bound(compass)
                    && !TurtleLinks.available(p, duplicate, b, false, true), "unlink left a live stamp");
        } finally {
            if (TurtleLinks.bound(compass)) TurtleLinks.available(p, compass, c, true, true);
            MockPlayers.leave(other);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
