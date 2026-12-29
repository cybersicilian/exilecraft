package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.town.Townsperson;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The town ledger's steps (process registry: town_ledger, #2571): the book reads the town, beads used on the desk go
 * into your account there, and the drawer draws the whole account into your purse.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownLedgerGameTest {
    private static final int BEADS = 5;

    private TownLedgerGameTest() {}

    @GameTest(template = "empty", batch = "town_ledger")
    public static void beadsGoInAndTheDrawerPaysOut(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos rel = new BlockPos(1, 2, 1);
        BlockPos at = helper.absolutePos(rel);
        helper.setBlock(rel.below(), Blocks.STONE);
        helper.setBlock(rel, CommonsRegistries.TOWN_LEDGER.get());   // faces north: the drawer is on its north face
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.found(level, at, "Ledger test");
        // the book is the desk's top; the drawer sits low on its north face (TownLedgerBlock's part, as it faces north)
        BlockHitResult book = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 14 / 16.0, 0.5), Direction.UP, at, false);
        BlockHitResult drawer = new BlockHitResult(Vec3.atLowerCornerOf(at).add(0.5, 5.5 / 16, 2 / 16.0), Direction.NORTH, at, false);
        ServerPlayer p = MockPlayers.join(helper, "ledger_keeper");
        try {
            UUID account = Characters.id(p);
            // 1: the book reads the town
            if (!p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, book).consumesAction()) {
                helper.fail("using the book should read the town");
                return;
            }
            // 2: beads used on the desk go into your account at this town
            ItemStack beads = new ItemStack(CommonsRegistries.GARNET_BEAD.get(), BEADS);
            p.setItemInHand(InteractionHand.MAIN_HAND, beads);
            p.gameMode.useItemOn(p, level, beads, InteractionHand.MAIN_HAND, book);
            long paidIn = BEADS * Coins.Kind.GARNET.value;
            if (!beads.isEmpty() || data.balance(town, account) != paidIn) {
                helper.fail("the beads should be paid in: " + beads.getCount() + " left, account " + data.balance(town, account));
                return;
            }
            // 3: the drawer, empty-handed, draws the whole account into your purse
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            long purse = Purse.balance(p);
            p.gameMode.useItemOn(p, level, ItemStack.EMPTY, InteractionHand.MAIN_HAND, drawer);
            if (data.balance(town, account) != 0 || Purse.balance(p) != purse + paidIn) {
                helper.fail("the drawer should draw " + paidIn + " into the purse: account " + data.balance(town, account)
                        + ", purse " + (Purse.balance(p) - purse));
                return;
            }
            helper.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty", batch = "town_ledger")
    public static void townBookKeepsPersonalRecordsPrivate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        var data = SettlementData.get(level.getServer());
        var town = data.found(level, h.absolutePos(new BlockPos(0, 1, 0)), "Old Bell");
        var unknown = data.found(level, town.center.offset(400, 0, 0), "Old Bell");
        UUID id = town.settlement.id, court = UUID.randomUUID();
        var reader = MockPlayers.join(h, "town_reader");
        var other = MockPlayers.join(h, "town_guest");
        var was = Courts.installed();
        try {
            UUID me = Characters.id(reader);
            var person = new Townsperson(UUID.randomUUID(), null);
            person.relationships.put(me, 38);
            person.relationships.put(Characters.id(other), -12);
            town.settlement.people.add(person);
            data.deposit(town, me, 123);
            Courts.install(new Courts.Provider() {
                public List<Courts.Court> over(ServerLevel at, UUID townId) {
                    return List.of(new Courts.Court(court, Component.literal("High Court"), 1, Optional.empty()));
                }
                public List<Courts.Court> at(ServerLevel at, BlockPos pos) { return List.of(); }
            });
            Law.addHeat(level, id, me, 1, Optional.empty());
            Law.addWarrant(level, court, me, 6);
            var read = new TownBook.Read(id, 0, 42);
            var view = TownBook.view(reader, read, false, TownBook.Tab.CRIME);
            var entry = view.towns().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
            var guest = TownBook.view(other, read, false, TownBook.Tab.TOWN);
            var theirs = guest.towns().stream().filter(e -> e.id().equals(id)).findFirst().orElseThrow();
            if (entry.standing() != 38 || entry.heat() != 6 || theirs.standing() != -12 || theirs.heat() != 0
                    || data.balance(town, me) != 123 || Law.ownHeat(level, id, me) != 1) {
                h.fail("the reader's standing, balance and effective heat must stay separate");
                return;
            }
            var guessed = TownBook.view(reader, new TownBook.Read(unknown.settlement.id, Integer.MAX_VALUE, 43),
                    false, TownBook.Tab.TOWN);
            if (guessed.towns().stream().anyMatch(e -> e.id().equals(unknown.settlement.id))
                    || guessed.selected().equals(unknown.settlement.id)) {
                h.fail("a warrant or a guessed id must not reveal an unknown town");
                return;
            }
            if (TownBook.markets(reader).test(unknown)) {
                h.fail("a known namesake must not expose a second market");
                return;
            }
            TownBook.mention(reader, unknown.settlement.id);
            if (!TownBook.markets(reader).test(unknown) || TownBook.markets(other).test(unknown)
                    || TownBook.view(reader, read, false, TownBook.Tab.TOWN).towns().stream()
                            .anyMatch(e -> e.id().equals(unknown.settlement.id))) {
                h.fail("a mention reveals only market news and only to its listener");
                return;
            }
            var pin = new net.minecraft.nbt.CompoundTag();
            pin.putString("kind", "rumour");
            pin.putString("name", "Old Bell");
            pin.putInt("x", unknown.center.getX());
            pin.putInt("z", unknown.center.getZ());
            pin.putString("dim", "test:elsewhere");
            var marks = new net.minecraft.nbt.CompoundTag();
            marks.put("rumour:1", pin);
            other.getPersistentData().put(com.cybersicilian.exile_core.ledger.LedgerPlaces.KEY, marks);
            if (TownBook.markets(other).test(unknown)) {
                h.fail("a rumour from another dimension exposed this town");
                return;
            }
            pin.putString("dim", unknown.dimension);
            if (!TownBook.markets(other).test(unknown)) {
                h.fail("the named, pinned market must be visible");
                return;
            }
            TownBook.visit(reader, unknown.settlement.id);
            var known = TownBook.view(reader, new TownBook.Read(unknown.settlement.id, 0, 44), true, TownBook.Tab.TOWN);
            if (!known.selected().equals(unknown.settlement.id) || known.lines().stream()
                    .map(TownBook.Line::tab).distinct().count() != TownBook.Tab.values().length) {
                h.fail("a visit should unlock all four sections, even for a namesake town");
                return;
            }
            // More than a board of faces and more than a window of towns. Only one knows either reader.
            for (int i = 0; i < TownBook.WINDOW; i++) {
                var resident = new Townsperson(UUID.randomUUID(), null);
                resident.profession = "farmer";
                town.settlement.people.add(resident);
            }
            town.settlement.freeBedrooms = 3;
            town.settlement.freeBeds = 7;
            view = TownBook.view(reader, read, false, TownBook.Tab.TOWN);
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(),
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            try {
                TownBook.View.CODEC.encode(buf, view);
                var decoded = TownBook.View.CODEC.decode(buf);
                var rows = decoded.lines().stream().filter(line -> line.tab() == TownBook.Tab.TOWN).toList();
                int roll = rows.indexOf(new TownBook.Line(TownBook.Tab.TOWN, TownBook.Style.HEADING,
                        TownBook.tr("roll"), Component.empty()));
                long names = rows.stream().skip(roll + 1L).filter(line -> line.style() == TownBook.Style.FACT).count();
                if (roll < 0 || names != town.settlement.population()
                        || rows.stream().noneMatch(line -> line.label().equals(TownBook.tr("rooms"))
                                && line.value().getString().equals("3"))) {
                    h.fail("every resident must be listed, with open places from the room survey");
                    return;
                }
                if (buf.isReadable() || !decoded.towns().equals(view.towns()) || !decoded.selected().equals(id)
                        || decoded.lines().size() != view.lines().size() || decoded.ticket() != 42) {
                    h.fail("the register and translated details should survive transport");
                    return;
                }
            } finally {
                buf.release();
            }
        } finally {
            Courts.install(was);
            MockPlayers.leave(other);
            MockPlayers.leave(reader);
        }
        h.succeed();
    }
}
