package com.cybersicilian.exile_command.role;

import static com.cybersicilian.exile_command.role.RoleGameTest.barrel;
import static com.cybersicilian.exile_command.role.RoleGameTest.count;
import static com.cybersicilian.exile_command.role.RoleGameTest.floor;
import static com.cybersicilian.exile_command.role.RoleGameTest.person;
import static com.cybersicilian.exile_command.role.RoleGameTest.town;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.post.Alarms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Menders and the post's repair panel against real stores (#898, #899), fire as damage (#900), a player's own
 * repair in a battle training Siegecraft (#915), and the repair list shared with other crews (#1911). Each test mends a
 * block no other test uses, so a mender from a neighbouring test can't fill its gap or empty its barrel.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class MenderGameTest {
    private MenderGameTest() {
    }

    /** A zombie takes the block at {@code at} out of the town (through the mixin, so the ledger records it). */
    private static void broken(GameTestHelper h, BlockPos at, Block block) {
        h.setBlock(at, block);
        Zombie z = h.spawn(EntityType.ZOMBIE, at.east());
        h.getLevel().destroyBlock(h.absolutePos(at), false, z);
        z.discard();
    }

    /**
     * #915: a player putting back a broken wall block while the town is at battle trains Siegecraft, once; the same at
     * peace, or a different block, pays nothing.
     */
    @GameTest(template = "field")
    public static void repairingInABattleTrainsSiegecraft(GameTestHelper h) {
        floor(h);
        town(h, "Breachford");
        ServerLevel level = h.getLevel();
        BlockPos wall = new BlockPos(3, 1, 9), other = new BlockPos(5, 1, 9), calm = new BlockPos(7, 1, 9);
        broken(h, wall, Blocks.CRACKED_STONE_BRICKS);
        broken(h, other, Blocks.CRACKED_STONE_BRICKS);
        broken(h, calm, Blocks.CRACKED_STONE_BRICKS);
        DamageLedger ledger = DamageLedger.get(level);
        GapBook.Gap gap = ledger.at(h.absolutePos(wall)).orElse(null);
        if (gap == null) {
            h.fail("the broken wall should be in the ledger");
            return;
        }
        UUID town = Alarms.town(level, h.absolutePos(wall));
        if (DamageHooks.repairsInBattle(level, gap, Blocks.CRACKED_STONE_BRICKS.defaultBlockState())) h.fail("at peace a repair is no raid's");
        Alarms.set(level, town, Alarm.State.BATTLE);
        ServerPlayer p = MockPlayers.join(h, "sapper");
        BlockPos site = h.absolutePos(wall);
        BlockPos again = new BlockPos(9, 1, 9);
        class Breach implements Runnable {
            int phase;
            long before, once;
            GapBook.Gap renewed;

            @Override
            public void run() {
                boolean next = false;
                try {
                    switch (phase++) {
                        case 0 -> {
                            if (!DamageHooks.repairsInBattle(level, gap, Blocks.CRACKED_STONE_BRICKS.defaultBlockState()))
                                h.fail("the same block in battle is a repair");
                            if (DamageHooks.repairsInBattle(level, gap, Blocks.OAK_PLANKS.defaultBlockState()))
                                h.fail("another block is no repair");
                            before = ExileXp.of(p).xp(Skill.SIEGECRAFT);
                            AtomicBoolean seen = new AtomicBoolean();
                            Consumer<BlockEvent.EntityPlaceEvent> deny = event -> {
                                if (event.getEntity() == p && event.getLevel() == level && event.getPos().equals(site)) {
                                    seen.set(true);
                                    event.setCanceled(true);
                                }
                            };
                            NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, BlockEvent.EntityPlaceEvent.class, deny);
                            try {
                                h.assertTrue(!place(h, p, wall, Blocks.CRACKED_STONE_BRICKS) && seen.get(), "late veto missing");
                            } finally {
                                NeoForge.EVENT_BUS.unregister(deny);
                            }
                            h.assertTrue(level.isEmptyBlock(site) && ledger.at(site).orElse(null) == gap, "veto lost the breach");
                            h.assertTrue(ExileXp.of(p).xp(Skill.SIEGECRAFT) == before, "veto trained Siegecraft");
                        }
                        case 1 -> {
                            h.assertTrue(ledger.at(site).orElse(null) == gap && ExileXp.of(p).xp(Skill.SIEGECRAFT) == before,
                                    "canceled work was settled");
                            Alarms.set(level, town, Alarm.State.BATTLE);
                            h.assertTrue(place(h, p, wall, Blocks.CRACKED_STONE_BRICKS), "retry denied");
                        }
                        case 2 -> {
                            once = ExileXp.of(p).xp(Skill.SIEGECRAFT);
                            if (once <= before) h.fail("putting the wall back in battle should train Siegecraft");
                            if (ledger.at(site).isPresent()) h.fail("the repair should be struck off the ledger");
                            Alarms.set(level, town, Alarm.State.BATTLE);
                            level.removeBlock(site, false);
                            h.assertTrue(place(h, p, wall, Blocks.CRACKED_STONE_BRICKS), "repeat denied");
                            h.assertTrue(place(h, p, other, Blocks.OAK_PLANKS), "different block denied");
                            // A new gap can have the same position, state and tick as its predecessor.
                            broken(h, again, Blocks.CRACKED_STONE_BRICKS);
                            var old = ledger.at(h.absolutePos(again)).orElseThrow();
                            h.assertTrue(place(h, p, again, Blocks.CRACKED_STONE_BRICKS), "second site denied");
                            h.assertTrue(ledger.at(h.absolutePos(again)).orElse(null) == old, "gap retired before confirmation");
                            ledger.clear(h.absolutePos(again));
                            broken(h, again, Blocks.CRACKED_STONE_BRICKS);
                            renewed = ledger.at(h.absolutePos(again)).orElseThrow();
                            h.assertTrue(renewed != old, "expected a fresh gap");
                            h.setBlock(again, Blocks.CRACKED_STONE_BRICKS);
                        }
                        case 3 -> {
                            if (ExileXp.of(p).xp(Skill.SIEGECRAFT) != once)
                                h.fail("a repair pays once, and another block pays nothing");
                            h.assertTrue(ledger.at(h.absolutePos(other)).isEmpty(), "accepted redesign remains in the ledger");
                            h.assertTrue(ledger.at(h.absolutePos(again)).orElse(null) == renewed, "old callback erased a new gap");
                            Alarms.set(level, town, Alarm.State.PEACE);
                            h.assertTrue(place(h, p, calm, Blocks.CRACKED_STONE_BRICKS), "peaceful repair denied");
                        }
                        default -> {
                            if (ExileXp.of(p).xp(Skill.SIEGECRAFT) != once) h.fail("a repair at peace pays nothing");
                            h.assertTrue(ledger.at(h.absolutePos(calm)).isEmpty(), "peaceful repair remains open");
                            h.succeed();
                            return;
                        }
                    }
                    // Give the server task queue time to drain even when the tick overruns.
                    h.runAfterDelay(6, this);
                    next = true;
                } finally {
                    if (!next) {
                        ledger.clear(h.absolutePos(again));
                        Alarms.set(level, town, Alarm.State.PEACE);
                        MockPlayers.leave(p);
                    }
                }
            }
        }
        new Breach().run();
    }

    /** Use the real event bus and roll back the snapshot on refusal, as the construction order does. */
    private static boolean place(GameTestHelper h, ServerPlayer p, BlockPos at, Block block) {
        BlockPos abs = h.absolutePos(at);
        BlockSnapshot snap = BlockSnapshot.create(h.getLevel().dimension(), h.getLevel(), abs);
        h.assertTrue(h.getLevel().setBlockAndUpdate(abs, block.defaultBlockState()), "placement did not change the site");
        if (!EventHooks.onBlockPlace(p, snap, Direction.UP)) return true;
        h.assertTrue(snap.restore(snap.getFlags() | 2), "restore failed");
        return false;
    }

    /** #898: the mender walks to the barrel for the block before it carries it to the gap. */
    @GameTest(template = "field", timeoutTicks = 500)
    public static void aMenderFetchesFromTheStoreItWalksTo(GameTestHelper h) {
        floor(h);
        town(h, "Fetchley");
        BlockPos wall = new BlockPos(9, 1, 9);
        broken(h, wall, Blocks.CHISELED_STONE_BRICKS);
        BlockPos at = new BlockPos(1, 1, 1);
        BarrelBlockEntity stores = barrel(h, at, new ItemStack(Items.CHISELED_STONE_BRICKS, 1));
        TownspersonEntity mender = person(h, new BlockPos(9, 1, 7), "builder");
        Vec3 chest = Vec3.atCenterOf(h.absolutePos(at));
        AtomicBoolean visited = new AtomicBoolean(), fetching = new AtomicBoolean();
        h.onEachTick(() -> {
            if (mender.distanceToSqr(chest) <= 3.5 * 3.5) visited.set(true);
            if (Roles.task(mender) == Task.FETCHING) fetching.set(true);
        });
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.CHISELED_STONE_BRICKS, wall);
            if (count(stores, Items.CHISELED_STONE_BRICKS) != 0) h.fail("the bricks should have come from the barrel");
            if (!visited.get()) h.fail("the mender should have walked to the barrel for the bricks");
            if (!fetching.get()) h.fail("the roster should have shown the mender fetching");
        });
    }

    /**
     * #899: the panel counts the stores menders reach from the gap, not the post's own box: a barrel by the gap but
     * outside the post's box covers the need; emptied, the need shows.
     */
    @GameTest(template = "field")
    public static void thePanelCountsTheStoresMendersReach(GameTestHelper h) {
        floor(h);
        town(h, "Lackwell");
        BlockPos wall = new BlockPos(9, 1, 9);
        broken(h, wall, Blocks.MOSSY_STONE_BRICKS);
        BarrelBlockEntity stores = barrel(h, new BlockPos(6, 1, 9), new ItemStack(Items.MOSSY_STONE_BRICKS, 1));
        BlockPos gap = h.absolutePos(wall);
        BlockPos post = gap.east(30); // its 31-block box reaches the gap but not the barrel, 33 blocks west
        ResourceLocation bricks = BuiltInRegistries.ITEM.getKey(Items.MOSSY_STONE_BRICKS);
        try {
            if (Repairs.pending(h.getLevel(), post, 31) < 1) h.fail("the post should see the broken wall");
            if (Repairs.missing(h.getLevel(), post, 31).containsKey(bricks))
                h.fail("the barrel by the wall should cover it: " + Repairs.missing(h.getLevel(), post, 31));
            stores.clearContent();
            if (Repairs.missing(h.getLevel(), post, 31).getOrDefault(bricks, 0) != 1)
                h.fail("with the barrel empty the panel should lack one brick: " + Repairs.missing(h.getLevel(), post, 31));
            h.succeed();
        } finally {
            DamageLedger.get(h.getLevel()).clear(gap);
        }
    }

    /** Spots the test crew has taken, and spots it was held off ({@link #aGapAnotherCrewTookIsLeftToIt}). */
    private static final java.util.Set<BlockPos> CREW_TOOK = java.util.concurrent.ConcurrentHashMap.newKeySet(),
            CREW_HELD = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final AtomicBoolean CREW = new AtomicBoolean();

    /**
     * #1911: a gap another crew has taken (as MineTorio's robots take a promised ghost) is left to it, and the gap the
     * mender takes holds the crews off it. The test crew answers only for this test's two spots.
     */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void aGapAnotherCrewTookIsLeftToIt(GameTestHelper h) {
        if (!CREW.getAndSet(true)) {
            com.cybersicilian.exile_core.api.RepairCrews.register(new com.cybersicilian.exile_core.api.RepairCrews.Crew() {
                @Override
                public boolean claimed(ServerLevel level, BlockPos pos) {
                    return CREW_TOOK.contains(pos);
                }

                @Override
                public void hold(ServerLevel level, BlockPos pos, long until) {
                    if (until > level.getGameTime()) CREW_HELD.add(pos.immutable());
                }
            });
        }
        floor(h);
        town(h, "Twicemend");
        BlockPos theirs = new BlockPos(9, 1, 9), ours = new BlockPos(9, 1, 5);
        broken(h, theirs, Blocks.DEEPSLATE_BRICKS);
        broken(h, ours, Blocks.DEEPSLATE_TILES);
        BarrelBlockEntity bricks = barrel(h, new BlockPos(1, 1, 1), new ItemStack(Items.DEEPSLATE_BRICKS, 1));
        barrel(h, new BlockPos(1, 1, 3), new ItemStack(Items.DEEPSLATE_TILES, 1));
        CREW_TOOK.add(h.absolutePos(theirs));
        person(h, new BlockPos(9, 1, 7), "builder");
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.DEEPSLATE_TILES, ours);
            if (!CREW_HELD.contains(h.absolutePos(ours))) h.fail("taking the gap should hold the other crews off it");
            h.assertBlockNotPresent(Blocks.DEEPSLATE_BRICKS, theirs);
            if (count(bricks, Items.DEEPSLATE_BRICKS) != 1) h.fail("the crew's gap should be left to the crew, its bricks unspent");
            if (DamageLedger.get(h.getLevel()).at(h.absolutePos(theirs)).isEmpty()) h.fail("the crew's gap stays on the list");
            CREW_TOOK.remove(h.absolutePos(theirs));
            DamageLedger.get(h.getLevel()).clear(h.absolutePos(theirs));
        });
    }

    /**
     * #900: fire burning planks out in town puts them in the ledger. The GameTest server keeps fire off, so this turns
     * doFireTick on for its own run and back as it was after.
     */
    @GameTest(template = "field", timeoutTicks = 600)
    public static void fireBurningPlanksOutIsRecorded(GameTestHelper h) {
        GameRules.BooleanValue fireTick = h.getLevel().getGameRules().getRule(GameRules.RULE_DOFIRETICK);
        boolean was = fireTick.get();
        Runnable restore = () -> fireTick.set(was, h.getLevel().getServer());
        fireTick.set(true, h.getLevel().getServer());
        h.runAfterDelay(590, restore);
        floor(h);
        town(h, "Cinderby");
        for (int x = 4; x <= 6; x++) {
            for (int z = 4; z <= 6; z++) {
                h.setBlock(x, 1, z, Blocks.OAK_PLANKS);
                h.setBlock(x, 2, z, Blocks.FIRE);
            }
        }
        DamageLedger ledger = DamageLedger.get(h.getLevel());
        h.succeedWhen(() -> {
            for (int x = 4; x <= 6; x++) {
                for (int z = 4; z <= 6; z++) {
                    var d = ledger.at(h.absolutePos(new BlockPos(x, 1, z)));
                    if (d.isPresent() && d.get().state().is(Blocks.OAK_PLANKS)) {
                        restore.run();
                        return;
                    }
                }
            }
            h.fail("a burnt-out plank should be in the ledger");
        });
    }
}
