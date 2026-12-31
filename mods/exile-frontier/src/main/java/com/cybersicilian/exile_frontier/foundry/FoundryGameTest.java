package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.ProgressGameTest;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_frontier.gametest.TestPlayers.TestPlayer;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #9 playtest, headless, against the Sunken Foundry the server built at startup: the world spawn is the Wake
 * Hall with the Foundry under it, a first-time player wakes in a pod, and at night the Archivist wakes the Keeper,
 * whose death drops the Keeper's Crucible and unseals the Descent. Killing the Keeper is permanent for the world,
 * so run this on a throwaway world (the GameTest server's, or a scratch dev server).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FoundryGameTest {
    private FoundryGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void wakeHallSpawnAndFirstPod(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FoundryData town = FoundryData.get(level.getServer());
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(town.foundryBuilt(), "the server did not build the Sunken Foundry");
        BlockPos spawn = level.getSharedSpawnPos();
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        double nearestPod = cryo.pods().stream().mapToDouble(p -> Math.sqrt(p.at().distSqr(spawn))).min().orElse(1e9);
        helper.assertTrue(nearestPod < 24.0, "the world spawn " + spawn + " is " + nearestPod + " blocks from a pod");
        helper.assertTrue(town.keeperPos().getY() < spawn.getY(),
                "the Keeper's hall " + town.keeperPos() + " is not under the Wake Hall " + spawn);

        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(spawn), "wake_test");
        helper.assertTrue(cryo.iteration(player.getUUID()) == 0, "a new player already has an Iteration");
        CryoWake.wake(player); // what the first login does (CryoWake.loggedIn, Iteration 0)
        helper.assertTrue(player.lastTeleport != null, "waking did not move the player");
        Vec3 to = player.lastTeleport.to();
        CryoData.Pod pod = cryo.pods().stream()
                .min(Comparator.comparingDouble(p -> Vec3.atBottomCenterOf(p.at()).distanceToSqr(to)))
                .orElseThrow();
        helper.assertTrue(Vec3.atBottomCenterOf(pod.at()).distanceTo(to) < 1.0, "the player woke at " + to + ", not in a pod");
        helper.assertTrue(level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be && be.busy()
                && be.sleeperName().equals("wake_test"), "the pod the player woke in is not cycling with them in it");
        helper.assertTrue(cryo.iteration(player.getUUID()) == 1, "the first wake is not Iteration 1");
        TestPlayers.remove(player);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void archivistWakesKeeperWhoseDeathOpensDescent(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FoundryData town = FoundryData.get(level.getServer());
        helper.assertTrue(!town.hasFlag(FoundryKeeperEntity.FLAG), "the Keeper already fell in this world");
        level.setDayTime(18000L);
        BlockPos keeperPos = town.keeperPos();
        level.getChunkAt(keeperPos);
        level.getChunkAt(town.descentPos());
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(keeperPos.above()), "keeper_test");

        helper.runAtTickTime(3, () -> {
            List<TownspersonEntity> archivists = level.getEntitiesOfClass(TownspersonEntity.class,
                    new AABB(keeperPos).inflate(64.0), r -> r.isBound()
                            && r.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false));
            helper.assertTrue(archivists.size() == 1, "expected the Archivist in his alcove, found " + archivists.size());
            TownspersonEntity archivist = archivists.get(0);
            helper.assertTrue(LocalSky.isNightAt(level, archivist.blockPosition()), "it is not night in the Archive");
            // The Descent test player records teleports but, as a FakePlayer, cannot earn advancements.
            ServerPlayer caller = ProgressGameTest.player(helper, "keeper_caller");
            caller.setPos(archivist.getX(), archivist.getY(), archivist.getZ());
            reachAct(helper, caller, 3);
            BoundCaptives.interact(archivist, caller);
            helper.assertTrue(keepers(level, keeperPos).isEmpty(), "the Archivist called the Keeper in Act 3");

            reachAct(helper, caller, 4);
            BoundCaptives.interact(archivist, caller);
            List<FoundryKeeperEntity> keepers = keepers(level, keeperPos);
            helper.assertTrue(keepers.size() == 1, "the Act 4 call woke " + keepers.size() + " Keepers");
            BoundCaptives.interact(archivist, caller);
            helper.assertTrue(keepers(level, keeperPos).size() == 1, "a second call woke another Keeper");

            // A sealed gate only knocks (a Cue, no message since the diegetic pass), so it must not move the player.
            useDescent(level, town, player);
            helper.assertTrue(player.lastTeleport == null && player.level().dimension() == Level.OVERWORLD,
                    "the Descent opened before the Keeper fell");
            keepers.get(0).kill();
        });
        helper.runAtTickTime(6, () -> {
            helper.assertTrue(town.hasFlag(FoundryKeeperEntity.FLAG), "the Keeper's death did not set its flag");
            List<ItemEntity> crucibles = level.getEntitiesOfClass(ItemEntity.class, new AABB(keeperPos).inflate(32.0),
                    e -> e.getItem().is(FrontierRegistries.COLD_CRUCIBLE.get()));   // crafted with the Gearwork Heart (#3567)
            helper.assertTrue(!crucibles.isEmpty(), "the Keeper dropped no Cold Crucible");
            boolean archivistLeft = level.getEntitiesOfClass(TownspersonEntity.class, new AABB(keeperPos).inflate(64.0),
                    r -> r.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false)).isEmpty();
            helper.assertTrue(archivistLeft, "the Archivist is still chained after the Keeper fell");
            useDescent(level, town, player);
        });
        helper.runAtTickTime(10, () -> {
            ResourceKey<Level> below = Below.dimension(level.getServer());
            if (town.descentOpen()) {
                // A see-through bridge opens a floor. The player still has to walk into the opening.
                helper.assertTrue(player.lastTeleport == null && town.landingIn(below) != null
                        && level.getBlockState(town.descentPos()).isAir(), "no open drop to the recorded landing");
            } else {
                helper.assertTrue(player.lastTeleport != null && player.lastTeleport.dimension() == below,
                        "the Descent did not send the player to " + below.location() + " after the Keeper fell");
            }
            TestPlayers.remove(player);
            KeepersHallCools.Census hot = KeepersHallCools.census(level, town);
            helper.assertTrue(hot.warmWorks() > 0 && hot.litFires() > 0 && hot.molten() > 0,
                    "the Keeper's Hall was not lit as a working forge before it cooled: " + hot);
        });
        // The hall goes cold over a minute from the fall (#1893): ladles and moulds set, fires out, no molten metal.
        helper.runAtTickTime(3 + KeepersHallCools.Step.BLACKENS.at + 20, () -> {
            KeepersHallCools.Census cold = KeepersHallCools.census(level, town);
            helper.assertTrue(cold.works() > 0 && cold.warmWorks() == 0, "the ladles and moulds did not go cold: " + cold);
            helper.assertTrue(cold.fires() > 0 && cold.litFires() == 0, "the campfires did not go out: " + cold);
            helper.assertTrue(cold.molten() == 0, "molten metal is left in the Keeper's Hall: " + cold);
            helper.assertTrue(town.hasFlag(KeepersHallCools.FLAG), "the hall's cold flag was not set");
            helper.succeed();
        });
    }

    /**
     * The landing below has an Ascent gate that takes you back up to the Descent chamber, and an Ascent gate anywhere
     * else (an older world's Nether pocket, once the Undergarden is the layer below) only knocks.
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void ascentWorksOnlyFromTheCurrentLanding(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        FoundryData town = FoundryData.get(overworld.getServer());
        ServerLevel below = Below.level(overworld.getServer());
        helper.assertTrue(below != null, "no layer below the overworld in this run");
        BlockPos landing = DescentGateBlock.landing(below, town);
        helper.assertTrue(town.landingDimension() == below.dimension(), "the landing is recorded in "
                + town.landingDimension().location() + ", not " + below.dimension().location());
        BlockPos ascent = landing.offset(-2, 0, 0);
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))),
                "ascent_test");
        if (town.ascentOpen()) {
            helper.assertTrue(town.descentOpen() && below.getBlockState(ascent).isAir()
                    && below.getBlockState(ascent.above()).isAir(), "the return doorway is blocked");
        } else {
            useGate(below, ascent, FrontierRegistries.ASCENT_GATE.get(), player);
            helper.assertTrue(player.lastTeleport != null && player.lastTeleport.dimension() == Level.OVERWORLD,
                    "the Ascent gate in the landing did not take the player back up");
        }

        TestPlayer stranger = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(1, 2, 1))),
                "stale_ascent_test");
        assertKnocks(helper, overworld, helper.absolutePos(new BlockPos(2, 2, 2)), stranger);
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        if (nether != null && nether != below) {
            assertKnocks(helper, nether, new BlockPos(0, 64, 0), stranger); // where older worlds' Nether pocket is
        }
        TestPlayers.remove(player);
        TestPlayers.remove(stranger);
        helper.succeed();
    }

    /** An Ascent gate set at {@code at} in a layer the landing isn't in moves nobody; the block is put back after. */
    private static void assertKnocks(GameTestHelper helper, ServerLevel level, BlockPos at, TestPlayer player) {
        BlockState was = level.getBlockState(at);
        level.setBlock(at, FrontierRegistries.ASCENT_GATE.get().defaultBlockState(), Block.UPDATE_ALL);
        useGate(level, at, FrontierRegistries.ASCENT_GATE.get(), player);
        level.setBlock(at, was, Block.UPDATE_ALL);
        helper.assertTrue(player.lastTeleport == null,
                "an Ascent gate in " + level.dimension().location() + ", outside the landing's layer, moved the player");
    }

    /** The Wake Hall has one Caretaker, nothing hurts it, and it walks to the pods. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theCaretakerKeepsTheHall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        BlockPos home = WakeDevices.caretaker(cryo.pods().get(0).at().getY() - 1);
        level.getChunkAt(home);
        helper.runAtTickTime(3, () -> {
            List<CaretakerEntity> found = level.getEntitiesOfClass(CaretakerEntity.class, new AABB(home).inflate(WakeHall.R * 2));
            helper.assertTrue(found.size() == 1, "expected one Caretaker in the Wake Hall, found " + found.size());
            CaretakerEntity caretaker = found.get(0);
            caretaker.hurt(level.damageSources().generic(), 100.0F);
            helper.assertTrue(caretaker.getHealth() == caretaker.getMaxHealth(), "the Caretaker was hurt");
            helper.assertTrue(com.cybersicilian.exile_core.cue.Dialogues.exists(CaretakerEntity.TALK),
                    "the Caretaker's dialogue tree didn't load (see the log for its problems)");
            for (CryoData.Pod pod : cryo.pods()) {
                Path path = caretaker.getNavigation().createPath(pod.at().relative(pod.out(), 3), 1);
                helper.assertTrue(path != null && path.canReach(), "the Caretaker can't walk to the pod at " + pod.at());
            }
            helper.succeed();
        });
    }

    /** Whatever its bay looks like, every pod opens on clear floor, and the supply barrels can be reached. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void podsAndSuppliesStandInTheOpen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        for (CryoData.Pod pod : cryo.pods()) {
            for (int step = 1; step <= 3; step++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos at = pod.at().relative(pod.out(), step).above(dy);
                    helper.assertTrue(level.getBlockState(at).getCollisionShape(level, at).max(Direction.Axis.Y) < 0.3,
                            level.getBlockState(at) + " stands in the way of the pod at " + pod.at());
                }
            }
        }
        for (BlockPos barrel : WakeHall.supplies(cryo.pods().get(0).at().getY() - 1)) {
            helper.assertTrue(level.getBlockEntity(barrel) instanceof Container, "no supply barrel at " + barrel);
            helper.assertTrue(Direction.Plane.HORIZONTAL.stream().anyMatch(d -> level.getBlockState(barrel.relative(d)).isAir()),
                    "the supply barrel at " + barrel + " is walled in");
        }
        helper.succeed();
    }

    /** The library in front of the Wake Hall holds four copies of every shelved book this game has. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void libraryHoldsFourOfEveryGuide(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        int y = cryo.pods().get(0).at().getY() - 1; // a sleeper stands one above the hall floor
        List<ItemStack> books = LibraryShelves.INSTANCE.books(level.registryAccess());
        helper.assertTrue(books.size() >= 2, "only " + books.size() + " books to shelve (the pack's own guides are two)");
        for (ItemStack book : books) {
            int copies = 0;
            for (WakeLibrary.Spot spot : WakeStalls.spots(y)) {
                if (level.getBlockEntity(spot.at()) instanceof Container shelf) {
                    for (int i = 0; i < shelf.getContainerSize(); i++) {
                        if (ItemStack.isSameItemSameComponents(shelf.getItem(i), book)) {
                            copies += shelf.getItem(i).getCount();
                        }
                    }
                }
            }
            helper.assertTrue(copies == WakeLibrary.COPIES,
                    "the library has " + copies + " copies of " + book.getHoverName().getString());
        }
        helper.succeed();
    }

    /**
     * Gepetto sits by the library door on a new world, his rag doll in his lap, carrying his table, and that table
     * loads and holds an atlas.
     * The roll is checked only where the atlas and the table's other items exist (the full pack, not every dev run).
     */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void gepettoCarriesAnAtlas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        helper.assertTrue(!cryo.pods().isEmpty(), "the Foundry has no cryopods");
        BlockPos at = WakeLibrary.gepettoAt(cryo.pods().get(0).at().getY() - 1);
        helper.assertTrue(level.getBlockState(at).is(FrontierRegistries.LOOTED_CORPSE.get()),
                "no Gepetto at " + at + ", but " + level.getBlockState(at));
        helper.assertTrue(level.getBlockEntity(at) instanceof com.cybersicilian.exile_frontier.corpse.LootedCorpseBlockEntity
                corpse && WakeLibrary.DOOR_CORPSE.equals(corpse.lootTable()), "Gepetto at " + at + " carries nothing");
        var gepetto = (com.cybersicilian.exile_frontier.corpse.LootedCorpseBlockEntity) level.getBlockEntity(at);
        helper.assertTrue(gepetto.keepsake() == FrontierRegistries.RAG_DOLL.get(), "no rag doll in Gepetto's lap");
        var mods = net.neoforged.fml.ModList.get();
        if (mods.isLoaded("exile_wilderness") && mods.isLoaded("farmersdelight")) {
            var table = level.getServer().reloadableRegistries().getLootTable(WakeLibrary.DOOR_CORPSE);
            helper.assertTrue(table != net.minecraft.world.level.storage.loot.LootTable.EMPTY,
                    WakeLibrary.DOOR_CORPSE.location() + " did not load");
            var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                    .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                            Vec3.atCenterOf(at))
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            var atlas = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("exile_wilderness", "atlas");
            helper.assertTrue(table.getRandomItems(params, 1L).stream().anyMatch(stack ->
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(atlas)),
                    "Gepetto's pockets hold no atlas");
        }
        helper.succeed();
    }

    /** #3243: waking after a death puts the creature that killed you, its gear and its effects on the cryopod panel. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void deathRecapShowsOnCryopodWake(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CryoData cryo = CryoData.get(level.getServer());
        BlockPos spawn = level.getSharedSpawnPos();
        TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(spawn), "recap_test");
        // Iteration 1: first wake has no last death
        CryoWake.wake(player);
        net.minecraft.world.entity.monster.Zombie killer = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        killer.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(net.minecraft.world.item.Items.IRON_AXE));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 200));
        com.cybersicilian.exile_core.bestiary.Bestiary.killedBy(player, level.damageSources().mobAttack(killer));
        killer.discard();
        // Iteration 2: waking in a pod loads the recap onto the pod and includes it in the client update tag
        CryoWake.wake(player);
        Vec3 to = player.lastTeleport.to();
        CryoData.Pod pod = cryo.pods().stream()
                .min(Comparator.comparingDouble(p -> Vec3.atBottomCenterOf(p.at()).distanceToSqr(to)))
                .orElseThrow();
        helper.assertTrue(level.getBlockEntity(pod.at()) instanceof CryopodBlockEntity be
                && "minecraft:zombie".equals(be.lastDeath().entity())
                && be.lastDeath().gear().contains("minecraft:iron_axe")
                && be.lastDeath().effects().contains("minecraft:weakness")
                && !be.getUpdateTag(level.registryAccess()).getCompound("LastDeath").isEmpty(),
                "cryopod did not load and sync the LastIteration recap on death wake");
        TestPlayers.remove(player);
        helper.succeed();
    }

    private static void reachAct(GameTestHelper helper, ServerPlayer player, int act) {
        var tab = ProgressTabs.INSTANCE.tabs().stream().filter(t -> t.act() == act).findFirst().orElseThrow();
        var root = helper.getLevel().getServer().getAdvancements().get(tab.root());
        helper.assertTrue(root != null, "missing act root " + tab.root());
        for (String criterion : root.value().criteria().keySet()) player.getAdvancements().award(root, criterion);
        helper.assertTrue(Acts.of(player) == act, "expected Act " + act + " after earning " + tab.root());
    }

    private static List<FoundryKeeperEntity> keepers(ServerLevel level, BlockPos at) {
        return level.getEntitiesOfClass(FoundryKeeperEntity.class, new AABB(at).inflate(48.0));
    }

    private static void useDescent(ServerLevel level, FoundryData town, TestPlayer player) {
        useGate(level, town.descentPos(), FrontierRegistries.DESCENT_GATE.get(), player);
    }

    private static void useGate(ServerLevel level, BlockPos gate, Block kind, TestPlayer player) {
        check(level.getBlockState(gate).is(kind), "no " + kind + " at " + gate + " (found " + level.getBlockState(gate) + ")");
        level.getBlockState(gate).useWithoutItem(level, player,
                new BlockHitResult(Vec3.atCenterOf(gate), Direction.UP, gate, false));
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new net.minecraft.gametest.framework.GameTestAssertException(message);
        }
    }
}
