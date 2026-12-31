package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CrimeActs;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.vehicle.ChestBoat;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The crime skills' unlocks, perks and bonuses that need no law (#1501): Looting's held search and what it turns up,
 * Plundering's hauls, the dead a robbed grave wakes, Arson's slow burn and what a fire does, and No Escape. Camps and
 * crypts are structures the empty template has none of, so Weigh the Hoard, Fresh Earth, Quiet Spade, Let Them Lie and
 * Witching Hour are left to a world (#1448-style look check on #1501).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CrimePerksGameTest {
    private CrimePerksGameTest() {}

    /** Holds a search over {@code at} the way a client does (a use every four ticks) until it finishes, then {@code then}. */
    public static void hold(GameTestHelper h, ServerPlayer p, BlockPos at, Runnable then) {
        step(h, p, at, Looting.searchTicks(p) / 4 + 1, then);
    }

    private static void step(GameTestHelper h, ServerPlayer p, BlockPos at, int left, Runnable then) {
        Looting.search(p, h.getLevel(), at);
        if (left <= 0) then.run();
        else h.runAfterDelay(4, () -> step(h, p, at, left - 1, then));
    }

    static ServerPlayer player(GameTestHelper h, String name, String skill, int level, String... perks) {
        ServerPlayer p = MockPlayers.join(h, name);
        p.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));
        if (level > 0) ExileXp.of(p).progress().restoreXp(Skill.require(skill), XpCurve.xpForLevel(level));
        for (String perk : perks) ExileXp.of(p).progress().restorePerk(perk);
        return p;
    }

    static <T extends Mob> T still(GameTestHelper h, EntityType<T> type, int x, int z) {
        T m = h.spawn(type, new BlockPos(x, 2, z));
        m.setNoAi(true);
        return m;
    }

    static boolean has(ServerPlayer p, net.minecraft.world.item.Item item) {
        return p.getInventory().countItem(item) > 0;
    }

    /** Plants {@code stack} in a mob's pockets, freshly filled, as Pickpocketing keeps them. */
    static void pocket(ServerLevel level, Mob m, ItemStack stack) {
        ListTag items = new ListTag();
        items.add(stack.save(level.registryAccess()));
        CompoundTag t = new CompoundTag();
        t.put("items", items);
        t.putLong("filled", level.getGameTime());
        m.getPersistentData().put("exile_pockets", t);
    }

    static void done(GameTestHelper h, String failure, ServerPlayer... players) {
        for (ServerPlayer p : players) MockPlayers.leave(p);
        if (failure != null) h.fail(failure);
        else h.succeed();
    }

    // ---- Looting -----------------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void aSearchTakesAMomentAndQuickHandsHalvesIt(GameTestHelper h) {
        ServerPlayer slow = player(h, "cp_slow", "looting", 0), quick = player(h, "cp_quick", "looting", 0, Looting.QUICK_HANDS);
        h.runAfterDelay(1, () -> {
            int a = Looting.searchTicks(slow), b = Looting.searchTicks(quick);
            Pillager dead = still(h, EntityType.PILLAGER, 1, 1);
            ServerLevel level = h.getLevel();
            Looting.fell(level, dead, level.damageSources().playerAttack(slow), slow);
            BlockPos at = dead.blockPosition().below();
            Looting.search(slow, level, at);
            long before = ExileXp.of(slow).xp(Skill.require("looting"));
            h.runAfterDelay(4, () -> {
                Looting.search(slow, level, at);
                long early = ExileXp.of(slow).xp(Skill.require("looting"));
                done(h, a != Looting.SEARCH_TICKS || b != a / 2 ? "search ticks " + a + " and " + b
                        : early != before ? "a search finished in four ticks" : null, slow, quick);
            });
        });
    }

    @GameTest(template="empty",batch="perk_verbs")
    public static void anOrdinaryNameIsNotACommand(GameTestHelper h) {
        var foe=still(h,EntityType.PILLAGER,1,1);
        foe.setCustomName(Component.literal("Captain"));
        h.assertTrue(!Looting.captain(foe),"a renamed enemy is not a captain");
        foe.setPatrolLeader(true);
        h.assertTrue(Looting.captain(foe),"an actual patrol leader counts");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void turnOutTheirPocketsTakesWhatTheyCarried(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_turn", "looting", Looting.TURN_OUT);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            Pillager dead = still(h, EntityType.PILLAGER, 1, 1);
            pocket(level, dead, new ItemStack(Items.EMERALD, 3));
            Looting.fell(level, dead, level.damageSources().playerAttack(p), p);
            hold(h, p, dead.blockPosition().below(),
                    () -> done(h, has(p, Items.EMERALD) ? null : "its pockets weren't turned out", p));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void stripTheFallenTakesItsWeapon(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_strip", "looting", Looting.STRIP);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            Pillager dead = still(h, EntityType.PILLAGER, 1, 1);
            // Only the drops event can tell what the first kill left to strip. Mark the weapon so a
            // lookalike from the first pocket roll cannot count as taking it on the second search.
            ItemStack weapon = new ItemStack(Items.CROSSBOW);
            if (weapon.is(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)) {
                dead.setItemSlot(EquipmentSlot.MAINHAND, weapon);
                if (!Looting.gear(dead).isEmpty()) {
                    done(h, "stripping bypassed the gear filter", p);
                    return;
                }
                weapon = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:crossbow")));
            }
            if (weapon.isEmpty() || weapon.is(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)) {
                done(h, "no eligible crossbow", p);
                return;
            }
            weapon.set(DataComponents.CUSTOM_NAME, Component.literal("Fallen Guard"));
            dead.setItemSlot(EquipmentSlot.MAINHAND, weapon.copy());
            dead.setDropChance(EquipmentSlot.MAINHAND, 0);
            BlockPos at = dead.blockPosition().below();
            if (!dead.hurt(level.damageSources().playerAttack(p), 10000) || !dead.isDeadOrDying()) {
                done(h, "the pillager survived", p);
                return;
            }
            ItemStack marked = weapon;
            java.util.function.IntSupplier taken = () -> p.getInventory().items.stream()
                    .filter(s -> s.is(marked.getItem()) && marked.get(DataComponents.CUSTOM_NAME).equals(s.get(DataComponents.CUSTOM_NAME)))
                    .mapToInt(ItemStack::getCount).sum();
            hold(h, p, at, () -> {
                if (taken.getAsInt() != 0) {
                    done(h, "the weapon was already taken before stripping", p);
                    return;
                }
                h.runAfterDelay(20, () -> hold(h, p, at, () -> done(h,
                        taken.getAsInt() != 1 ? "the second search recovered " + taken.getAsInt() + " marked weapons"
                                : Looting.search(p, level, at) ? "a stripped foe could be searched again" : null, p)));
            });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void battlefieldReachesARaiderAnyoneFelled(GameTestHelper h) {
        ServerPlayer vet = player(h, "cp_vet", "looting", Looting.BATTLEFIELD), green = player(h, "cp_green", "looting", 0);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            Pillager dead = still(h, EntityType.PILLAGER, 1, 1);
            vet.moveTo(h.absoluteVec(new Vec3(1.5, 2, 1.5)));   // stood near when it fell, whatever moved them since joining
            CrimeActs.provideRaiders(e -> e == dead);
            try {
                Looting.fell(level, dead, level.damageSources().generic(), null);
            } finally {
                CrimeActs.provideRaiders(e -> false);
            }
            BlockPos at = dead.blockPosition().below();
            boolean greenMay = Looting.search(green, level, at), vetMay = Looting.search(vet, level, at);
            done(h, greenMay ? "a raider nobody of theirs felled opened to a green looter"
                    : !vetMay ? "Battlefield didn't reach a fallen raider (Looting " + CrimeActs.level(vet, "looting") + ", "
                    + (int) vet.distanceTo(dead) + " blocks off)" : null, vet, green);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void keysAndNotesFindACaptainsMap(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_keys", "looting", 0, Looting.KEYS_AND_NOTES);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            Pillager dead = still(h, EntityType.PILLAGER, 1, 1);
            dead.setCustomName(Component.literal("Captain Test"));
            Looting.fell(level, dead, level.damageSources().playerAttack(p), p);
            hold(h, p, dead.blockPosition().below(), () -> done(h,
                    has(p, Items.MAP) || has(p, Items.FILLED_MAP) ? null : "a captain carried no map", p));
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void shareTheSpoilsRollsForAGroupmate(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_share", "looting", 0, Looting.SHARE_THE_SPOILS), mate = player(h, "cp_mate", "looting", 0);
        Scoreboard board = h.getLevel().getScoreboard();
        PlayerTeam team = board.addPlayerTeam("cp_band");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(mate.getScoreboardName(), team);
        h.runAfterDelay(1, () -> {
            ServerLevel level = h.getLevel();
            Skeleton dead = still(h, EntityType.SKELETON, 1, 1);
            Looting.fell(level, dead, level.damageSources().playerAttack(p), p);
            hold(h, p, dead.blockPosition().below(), () -> {
                board.removePlayerTeam(team);
                done(h, has(mate, Items.ARROW) ? null : "the groupmate got no roll of its pockets", p, mate);
            });
        });
    }

    // ---- Plundering --------------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void grabAndGoTipsTheStoreIntoThePack(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_grab", "plundering", 0, Stores.GRAB_AND_GO);
        h.runAfterDelay(1, () -> {
            BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
            h.getLevel().setBlockAndUpdate(at, Blocks.CHEST.defaultBlockState());
            ChestBlockEntity chest = (ChestBlockEntity) h.getLevel().getBlockEntity(at);
            chest.setItem(0, new ItemStack(Items.GOLD_INGOT, 5));
            Stores.grab(p, ChestMenu.threeRows(1, p.getInventory(), chest));
            done(h, p.getInventory().countItem(Items.GOLD_INGOT) != 5 || !chest.isEmpty() ? "the store wasn't tipped out" : null, p);
        });
    }

    @GameTest(template = "empty")
    public static void loadUpStowsPlunderInAChestBoat(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_load", "plundering", 0, Stores.LOAD_UP);
        h.runAfterDelay(1, () -> {
            ChestBoat boat = h.spawn(EntityType.CHEST_BOAT, new BlockPos(2, 2, 1));
            BlockPos chest = h.absolutePos(new BlockPos(3, 2, 3));
            h.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 10));
            Stores.carriedOff(p, h.getLevel(), chest, CrimeActs.PLUNDER, List.of(new ItemStack(Items.GOLD_INGOT, 10)));
            int stowed = 0;
            for (int i = 0; i < boat.getContainerSize(); i++) if (boat.getItem(i).is(Items.GOLD_INGOT)) stowed += boat.getItem(i).getCount();
            done(h, stowed != 10 || p.getInventory().countItem(Items.GOLD_INGOT) != 0 ? "stowed " + stowed : null, p);
        });
    }

    @GameTest(template = "empty")
    public static void divideTheSpoilsSplitsWithTheGroup(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_divide", "plundering", 0, Stores.DIVIDE), mate = player(h, "cp_crew", "plundering", 0);
        Scoreboard board = h.getLevel().getScoreboard();
        PlayerTeam team = board.addPlayerTeam("cp_crew");
        board.addPlayerToTeam(p.getScoreboardName(), team);
        board.addPlayerToTeam(mate.getScoreboardName(), team);
        h.runAfterDelay(1, () -> {
            BlockPos chest = h.absolutePos(new BlockPos(3, 2, 3));
            h.getLevel().setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
            p.getInventory().add(new ItemStack(Items.GOLD_INGOT, 10));
            Stores.carriedOff(p, h.getLevel(), chest, CrimeActs.PLUNDER, List.of(new ItemStack(Items.GOLD_INGOT, 10)));
            int mine = p.getInventory().countItem(Items.GOLD_INGOT), theirs = mate.getInventory().countItem(Items.GOLD_INGOT);
            board.removePlayerTeam(team);
            done(h, mine != 5 || theirs != 5 ? "split " + mine + " / " + theirs : null, p, mate);
        });
    }

    @GameTest(template = "empty")
    public static void weighTheHoardsDialRisesWithWorth(GameTestHelper h) {
        double none = Stores.dial(0), some = Stores.dial(100), gold = Stores.dial(Stores.FULL_DIAL), more = Stores.dial(1_000_000);
        if (none != 0 || !(some > 0 && some < gold) || gold != 1.0 || more != 1.0) h.fail("dial " + none + " " + some + " " + gold + " " + more);
        else h.succeed();
    }

    // ---- Grave Robbing -----------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void aRobbedGraveWakesItsDeadUnlessHushed(GameTestHelper h) {
        ServerPlayer robber = player(h, "cp_robber", "grave_robbing", 0), hushed = player(h, "cp_hushed", "grave_robbing", Graves.HUSH_NOW);
        h.runAfterDelay(1, () -> {
            BlockPos grave = h.absolutePos(new BlockPos(2, 2, 2));
            Mob woke = Graves.wake(robber, h.getLevel(), grave);
            boolean stays = Graves.wake(hushed, h.getLevel(), grave) == null;
            String failure = woke == null ? "nothing woke" : woke.getTarget() != robber ? "the dead didn't go after the robber"
                    : !stays ? "Hush Now let the dead rise" : null;
            if (woke != null) woke.discard();
            done(h, failure, robber, hushed);
        });
    }

    @GameTest(template = "empty")
    public static void restlessHelpFightsForTheRobber(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_restless", "grave_robbing", 0, Graves.RESTLESS_HELP);
        h.runAfterDelay(1, () -> {
            Zombie dead = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 2, 2));
            Graves.ally(dead, p.getUUID());
            boolean ok = Graves.ally(dead) && dead.hasEffect(MobEffects.GLOWING) && dead.getTarget() == null;
            dead.discard();
            done(h, ok ? null : "the risen dead isn't an ally", p);
        });
    }

    // ---- Arson --------------------------------------------------------------------------------------------------

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void slowBurnSmouldersThenFlames(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_smoulder", "arson", Arson.SLOW_BURN);
        h.runAfterDelay(1, () -> {
            BlockPos planks = h.absolutePos(new BlockPos(2, 2, 2));
            h.getLevel().setBlockAndUpdate(planks, Blocks.OAK_PLANKS.defaultBlockState());
            var wisp = Arson.smoulder(p, h.getLevel(), planks, Direction.UP);
            boolean early = h.getLevel().getBlockState(planks.above()).getBlock() instanceof BaseFireBlock;
            wisp.discard();
            h.runAfterDelay(3, () -> {
                boolean lit = h.getLevel().getBlockState(planks.above()).getBlock() instanceof BaseFireBlock;
                h.getLevel().setBlockAndUpdate(planks.above(), Blocks.AIR.defaultBlockState());
                done(h, early ? "it flamed at once" : !lit ? "the smoulder never flamed" : null, p);
            });
        });
    }

    /** After the players' spawn protection (60 ticks) runs out. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void anArsonistTakesLessFromFire(GameTestHelper h) {
        ServerPlayer pro = player(h, "cp_pyro", "arson", 99), amateur = player(h, "cp_amateur", "arson", 0);
        h.runAfterDelay(80, () -> {
            pro.hurt(h.getLevel().damageSources().inFire(), 4.0F);
            amateur.hurt(h.getLevel().damageSources().inFire(), 4.0F);
            float a = pro.getMaxHealth() - pro.getHealth(), b = amateur.getMaxHealth() - amateur.getHealth();
            done(h, !(a < b) ? "fire took " + a + " from the arsonist and " + b + " from the amateur" : null, pro, amateur);
        });
    }

    @GameTest(template = "empty")
    public static void burnItDownDropsTheBanners(GameTestHelper h) {
        BlockPos banner = h.absolutePos(new BlockPos(3, 2, 3)), fire = h.absolutePos(new BlockPos(1, 2, 1));
        h.getLevel().setBlockAndUpdate(banner, Blocks.RED_BANNER.defaultBlockState());
        Arson.burnItDown(h.getLevel(), fire);
        if (h.getLevel().getBlockState(banner).is(Blocks.RED_BANNER)) h.fail("the banner still stands");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void backdraftBurnsWhatStandsBeforeTheDoor(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_draft", "arson", 0, Arson.BACKDRAFT);
        h.runAfterDelay(1, () -> {
            BlockPos door = h.absolutePos(new BlockPos(2, 2, 2));
            h.getLevel().setBlockAndUpdate(door.east().below(), Blocks.OAK_PLANKS.defaultBlockState());
            h.getLevel().setBlockAndUpdate(door.east(), Blocks.FIRE.defaultBlockState());
            Zombie z = still(h, EntityType.ZOMBIE, 1, 2);
            boolean reversed = Arson.backdraft(h.getLevel(), door, net.minecraft.core.Direction.EAST);
            boolean thrown = !reversed && Arson.backdraft(h.getLevel(), door, net.minecraft.core.Direction.WEST);
            boolean burning = z.isOnFire();
            h.getLevel().setBlockAndUpdate(door.east(), Blocks.AIR.defaultBlockState());
            h.getLevel().setBlockAndUpdate(door.east().below(), Blocks.AIR.defaultBlockState());
            z.discard();
            done(h, !thrown ? "no flame came through the door" : !burning ? "the zombie before the door didn't catch" : null, p);
        });
    }

    // ---- Bounty Hunting ---------------------------------------------------------------------------------------

    @GameTest(template = "empty")
    public static void noEscapePinsANamedFoe(GameTestHelper h) {
        ServerPlayer p = player(h, "cp_hunter", "bounty_hunting", 0, Bounty.NO_ESCAPE);
        h.runAfterDelay(1, () -> {
            Zombie chief = still(h, EntityType.ZOMBIE, 2, 2);
            chief.setCustomName(Component.literal("Grubb the Twice-Fled"));
            chief.hurt(h.getLevel().damageSources().playerAttack(p), 1.0F);
            boolean pinned = CrimeActs.pinned(chief);
            chief.discard();
            done(h, pinned ? null : "a named foe the hunter hit wasn't pinned", p);
        });
    }

    /** Trail (#1553): a puff every eight blocks along the first 64 of the way to the camp, or as far as a nearer camp. */
    @GameTest(template = "empty")
    public static void aFledFoesTrailRunsTowardItsCamp(GameTestHelper h) {
        BlockPos from = new BlockPos(0, 64, 0);
        java.util.List<BlockPos> far = Bounty.trail(from, new BlockPos(300, 64, 0));
        java.util.List<BlockPos> near = Bounty.trail(from, new BlockPos(0, 64, -20));
        String err = far.size() != Bounty.TRAIL_LENGTH / Bounty.TRAIL_STEP ? "a far camp's trail has " + far.size() + " puffs"
                : !far.get(0).equals(new BlockPos(8, 64, 0)) || !far.get(far.size() - 1).equals(new BlockPos(64, 64, 0)) ? "the trail doesn't run east toward the camp: " + far
                : near.size() != 2 || !near.get(1).equals(new BlockPos(0, 64, -16)) ? "a near camp's trail overshoots it: " + near
                : !Bounty.trail(from, from).isEmpty() ? "a camp underfoot leaves a trail" : null;
        if (err != null) h.fail(err);
        else h.succeed();
    }

    /** Heirloom (#1553): a grave that holds a realm heirloom is known by the mark Exile Legends stamps on it. */
    @GameTest(template = "empty")
    public static void aGraveHoldingAnHeirloomIsKnown(GameTestHelper h) {
        BlockPos plain = new BlockPos(1, 2, 1), rich = new BlockPos(3, 2, 1);
        h.setBlock(plain, Blocks.BARREL);
        h.setBlock(rich, Blocks.BARREL);
        net.minecraft.world.item.ItemStack relic = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLDEN_HELMET);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, relic,
                tag -> tag.putInt(Graves.HEIRLOOM_KEY, 7));
        ((net.minecraft.world.Container) h.getBlockEntity(plain)).setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BONE));
        ((net.minecraft.world.Container) h.getBlockEntity(rich)).setItem(4, relic);
        String err = !Graves.heirloomIn(h.getBlockEntity(plain)).isEmpty() ? "a grave of bones reads as holding an heirloom"
                : Graves.heirloomIn(h.getBlockEntity(rich)).isEmpty() ? "the heirloom in the grave isn't found" : null;
        if (err != null) h.fail(err);
        else h.succeed();
    }
}
