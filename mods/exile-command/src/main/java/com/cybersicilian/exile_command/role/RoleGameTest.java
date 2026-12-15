package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Roles in a real server, with Commons and Core loaded: each role's work done with real stores. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class RoleGameTest {
    private RoleGameTest() {
    }

    @SuppressWarnings("unchecked")
    public static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    static void floor(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
    }

    /** The towns {@link #workingHours} keeps at mid-morning, by id. */
    private static final java.util.Set<java.util.UUID> MORNING_TOWNS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** Mid-morning on a town's clock: inside every day plan's work phase (1000 to 9000, offsets up to 600) and by day. */
    private static final long WORK_HOUR = 4000L;
    private static final com.cybersicilian.exile_commons.world.TownClock.Source MORNING = (level, town) ->
            MORNING_TOWNS.contains(town.settlement.id) ? level.dimensionType().timeOfDay(WORK_HOUR) : Double.NaN;
    private static boolean morningInstalled;

    /**
     * Keeps {@code town} at mid-morning for the rest of the run. A town with no clock of its own keeps the sun over its
     * centre ({@code TownClock}, #2781), and the GameTest grid stands at a random place on the globe at whatever hour
     * the run has reached, so a test whose folk work by the hour (a district hand's goals run by day, a station hand
     * works its day plan's work phase) found it night as often as not and nobody worked. A test town is never removed,
     * so its id is kept; the one source answers for them all.
     */
    public static synchronized void workingHours(SettlementData.Town town) {
        if (!morningInstalled) {
            com.cybersicilian.exile_commons.world.TownClock.install(MORNING);
            morningInstalled = true;
        }
        MORNING_TOWNS.add(town.settlement.id);
    }

    /**
     * {@code pos} as an offset from the test's corner, for a message. Not {@code h.relativePos}: for a test that is not
     * turned it gives the offset with x and z negated (it turns the position half round about the corner), which is
     * how rerun pass 5 read a miner's pit cell 2, 5, 6 as "-2, 5, -6" and every worker as standing outside its field.
     */
    public static BlockPos rel(GameTestHelper h, BlockPos pos) {
        return pos.subtract(h.absolutePos(BlockPos.ZERO));
    }

    /**
     * What a unit is doing, for a failed assertion's message: its role and task, where it stands (relative), what it
     * holds, the hour its goals read, and any hostile near enough to send it to shelter.
     */
    public static String doing(GameTestHelper h, net.minecraft.world.entity.PathfinderMob mob) {
        net.minecraft.server.level.ServerLevel level = h.getLevel();
        java.util.List<net.minecraft.world.entity.Mob> hostiles = com.cybersicilian.exile_command.role.work.Work.hostiles(mob,
                com.cybersicilian.exile_command.role.work.Shelter.CLEAR);
        String work = RoleGoal.describe(mob);
        StringBuilder out = new StringBuilder(" [").append(mob.isAlive() ? "" : "dead, ").append(Roles.role(mob)).append('/').append(Roles.task(mob))
                .append(work.isEmpty() ? "" : " (" + work + ", test origin " + h.absolutePos(BlockPos.ZERO).toShortString() + ")")
                .append(" at ").append(rel(h, mob.blockPosition()).toShortString())
                .append(mob.tickCount == 0 ? " (never ticked)" : "").append(mob.isSleeping() ? " asleep" : "")
                .append(", holding ").append(mob.getMainHandItem())
                .append(", hour ").append(com.cybersicilian.exile_command.compat.CommonsRoles.tickOfDay(level, mob))
                .append(", ticking chunk ").append(level.isPositionEntityTicking(mob.blockPosition()));
        if (!hostiles.isEmpty()) {
            out.append(", hostiles within ").append((int) com.cybersicilian.exile_command.role.work.Shelter.CLEAR).append(':');
            for (net.minecraft.world.entity.Mob e : hostiles) {
                out.append(' ').append(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType())).append(" at ")
                        .append(rel(h, e.blockPosition()).toShortString());
            }
        }
        return out.append(']').toString();
    }

    static void town(GameTestHelper h, String name) {
        SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(new BlockPos(6, 1, 6)), name);
    }

    static TownspersonEntity person(GameTestHelper h, BlockPos at, String job) {
        TownspersonEntity t = h.spawn(townsperson(), at);
        t.setOutfit(job);
        return t;
    }

    static BarrelBlockEntity barrel(GameTestHelper h, BlockPos at, ItemStack stock) {
        h.setBlock(at, Blocks.BARREL);
        BarrelBlockEntity b = (BarrelBlockEntity) h.getBlockEntity(at);
        if (!stock.isEmpty()) b.setItem(0, stock);
        return b;
    }

    static int count(BarrelBlockEntity b, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < b.getContainerSize(); i++) if (b.getItem(i).is(item)) n += b.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field")
    public static void rolesStartFromJobsAndCanBeChanged(GameTestHelper h) {
        floor(h);
        TownspersonEntity builder = person(h, new BlockPos(2, 1, 2), "builder");
        TownspersonEntity smith = person(h, new BlockPos(4, 1, 2), "smith");
        TownspersonEntity nobody = person(h, new BlockPos(6, 1, 2), null);
        if (Roles.role(builder) != RoleKind.MENDER) h.fail("a builder should start as a mender, not " + Roles.role(builder));
        if (Roles.role(smith) != RoleKind.WORKER) h.fail("a smith should start as a worker at their trade's station (#2467)");
        if (Roles.role(nobody) != RoleKind.CIVILIAN) h.fail("no job should be a civilian");
        if (Roles.role(h.spawn(EntityType.IRON_GOLEM, new BlockPos(8, 1, 2))) != RoleKind.GUARD) h.fail("golems guard");
        Roles.set(builder, RoleKind.HAULER);
        if (Roles.role(builder) != RoleKind.HAULER) h.fail("a set role should stick");
        h.succeed();
    }

    /** A zombie destroys a wall block (through Level.destroyBlock, so the mixin records it); the mender puts it back. */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void aMenderPutsBackWhatAMobBroke(GameTestHelper h) {
        floor(h);
        town(h, "Mendwick");
        BlockPos wall = new BlockPos(9, 1, 9);
        h.setBlock(wall, Blocks.COBBLESTONE);
        BarrelBlockEntity stores = barrel(h, new BlockPos(1, 1, 1), new ItemStack(Items.COBBLESTONE, 1));
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(10, 1, 10));
        h.getLevel().destroyBlock(h.absolutePos(wall), false, z);
        z.discard();
        if (DamageLedger.get(h.getLevel()).at(h.absolutePos(wall)).isEmpty()) h.fail("the broken wall should be in the ledger");
        person(h, new BlockPos(3, 1, 3), "builder");
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.COBBLESTONE, wall);
            if (count(stores, Items.COBBLESTONE) != 0) h.fail("the cobblestone should have come from the stores");
            if (DamageLedger.get(h.getLevel()).at(h.absolutePos(wall)).isPresent()) h.fail("the repair should be struck off");
        });
    }

    /**
     * Grass a mob tore up is filled with dirt from the stores (grass needs silk touch), and the mender gets back what
     * it was holding before (#466).
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void aMenderFillsGrassWithDirtAndKeepsWhatItHeld(GameTestHelper h) {
        floor(h);
        town(h, "Sodbury");
        BlockPos sod = new BlockPos(9, 0, 9);
        h.setBlock(sod, Blocks.GRASS_BLOCK);
        BarrelBlockEntity stores = barrel(h, new BlockPos(1, 1, 1), new ItemStack(Items.DIRT, 1));
        Zombie z = h.spawn(EntityType.ZOMBIE, new BlockPos(10, 1, 10));
        h.getLevel().destroyBlock(h.absolutePos(sod), false, z);
        z.discard();
        TownspersonEntity mender = person(h, new BlockPos(3, 1, 3), "builder");
        mender.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.TORCH));
        h.succeedWhen(() -> {
            h.assertBlockPresent(Blocks.DIRT, sod);
            if (count(stores, Items.DIRT) != 0) h.fail("the dirt should have come from the stores");
            if (!mender.getMainHandItem().is(Items.TORCH)) h.fail("the mender should hold its torch again, not " + mender.getMainHandItem());
        });
    }

    @GameTest(template = "field")
    public static void explosionsInTownAreRecorded(GameTestHelper h) {
        floor(h);
        town(h, "Blastford");
        for (int x = 4; x <= 8; x++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, 6, Blocks.OAK_PLANKS);
        int before = DamageLedger.get(h.getLevel()).size();
        BlockPos c = h.absolutePos(new BlockPos(6, 2, 6));
        h.getLevel().explode(null, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 3F, Level.ExplosionInteraction.TNT);
        if (DamageLedger.get(h.getLevel()).size() <= before) h.fail("the blast's planks should be in the ledger");
        forgetDamage(h);
        h.succeed();
    }

    /** Lit TNT nobody owns (a creeper's work, a trap) goes in the ledger like any other blast. */
    @GameTest(template = "field", timeoutTicks = 100)
    public static void litTntInTownIsRecorded(GameTestHelper h) {
        floor(h);
        town(h, "Tntby");
        for (int x = 4; x <= 8; x++) for (int y = 1; y <= 3; y++) h.setBlock(x, y, 6, Blocks.OAK_PLANKS);
        int before = DamageLedger.get(h.getLevel()).size();
        BlockPos at = h.absolutePos(new BlockPos(6, 1, 5));
        PrimedTnt tnt = new PrimedTnt(h.getLevel(), at.getX() + 0.5, at.getY(), at.getZ() + 0.5, null);
        tnt.setFuse(1);
        h.getLevel().addFreshEntity(tnt);
        h.succeedWhen(() -> {
            if (DamageLedger.get(h.getLevel()).size() <= before) h.fail("the TNT's planks should be in the ledger");
            forgetDamage(h);
        });
    }

    /**
     * Strikes off the damage recorded in this test's field. The test world's ledger is one book for every test, and
     * menders mend before they raise a plan: planks a finished test left on it sent the builders of the tests round it
     * (48 blocks) off to fetch planks for a wall on the far side of their cages.
     */
    static void forgetDamage(GameTestHelper h) {
        DamageLedger ledger = DamageLedger.get(h.getLevel());
        for (GapBook.Gap g : ledger.within(h.absolutePos(new BlockPos(6, 1, 6)), 9)) ledger.clear(g.pos());
    }

    @GameTest(template = "field", timeoutTicks = 400)
    public static void aHaulerCarriesLooseItemsHome(GameTestHelper h) {
        floor(h);
        town(h, "Haulby");
        BarrelBlockEntity stores = barrel(h, new BlockPos(1, 1, 2), ItemStack.EMPTY);
        TownspersonEntity farmer = person(h, new BlockPos(2, 1, 2), "farmer");
        farmer.setHome(h.absolutePos(new BlockPos(2, 1, 1)));
        BlockPos at = h.absolutePos(new BlockPos(9, 1, 9));
        ItemEntity wheat = new ItemEntity(h.getLevel(), at.getX() + 0.5, at.getY() + 0.2, at.getZ() + 0.5, new ItemStack(Items.WHEAT, 5));
        wheat.setNoPickUpDelay();
        h.getLevel().addFreshEntity(wheat);
        h.succeedWhen(() -> {
            if (count(stores, Items.WHEAT) != 5) h.fail("the wheat should be in the stores at home (#784): farmer "
                    + Roles.role(farmer) + "/" + Roles.task(farmer) + " at " + rel(h, farmer.blockPosition())
                    + (farmer.isSleeping() ? " asleep" : "") + ", restricted to " + rel(h, farmer.getRestrictCenter())
                    + " r" + (int) farmer.getRestrictRadius() + ", holding " + farmer.getMainHandItem() + ", stores "
                    + count(stores, Items.WHEAT) + ", wheat " + (wheat.isAlive() ? "on the ground at "
                    + rel(h, wheat.blockPosition()) + (wheat.onGround() ? "" : " (falling)") : "picked up")
                    + ", day time " + h.getLevel().getDayTime());
        });
    }

    @GameTest(template = "field", timeoutTicks = 400)
    public static void aMedicTendsTheHurtWithStoredFood(GameTestHelper h) {
        floor(h);
        BarrelBlockEntity stores = barrel(h, new BlockPos(10, 1, 10), new ItemStack(Items.BREAD, 1));
        TownspersonEntity patient = person(h, new BlockPos(8, 1, 8), null);
        patient.setHealth(10F);
        person(h, new BlockPos(2, 1, 2), "scribe");
        h.succeedWhen(() -> {
            if (patient.getHealth() < 10F + com.cybersicilian.exile_command.role.work.Medic.HEAL - 0.01F) h.fail("not tended yet");
            if (count(stores, Items.BREAD) != 0) h.fail("the bread should come from the stores");
        });
    }

    /**
     * A mob outside the commandable tag that another mod gave the {@link Roles#HINT} {@code medic} (Exile Legends'
     * Umvuthana crane envoy, #1281) works as a medic: a cow here, so no faction mod is needed.
     */
    @GameTest(template = "field", timeoutTicks = 400)
    public static void aHintedMobWorksAsAMedic(GameTestHelper h) {
        floor(h);
        BarrelBlockEntity stores = barrel(h, new BlockPos(10, 1, 10), new ItemStack(Items.BREAD, 1));
        TownspersonEntity patient = person(h, new BlockPos(8, 1, 8), null);
        patient.setHealth(10F);
        net.minecraft.world.entity.animal.Cow cow = EntityType.COW.create(h.getLevel());
        if (cow == null) { h.fail("no cow"); return; }
        cow.getPersistentData().putString(Roles.HINT, "medic");
        cow.moveTo(h.absoluteVec(new BlockPos(2, 1, 2).getCenter()));
        h.getLevel().addFreshEntity(cow);
        if (Roles.role(cow) != RoleKind.MEDIC) { h.fail("the hint should make it a medic, not " + Roles.role(cow)); return; }
        h.succeedWhen(() -> {
            if (patient.getHealth() < 10F + com.cybersicilian.exile_command.role.work.Medic.HEAL - 0.01F) h.fail("not tended yet");
            if (count(stores, Items.BREAD) != 0) h.fail("the bread should come from the stores");
        });
    }

    @GameTest(template = "field", timeoutTicks = 300)
    public static void aGuardFightsWhatItSees(GameTestHelper h) {
        floor(h);
        Roles.set(person(h, new BlockPos(2, 1, 2), "smith"), RoleKind.GUARD);
        Husk husk = h.spawn(EntityType.HUSK, new BlockPos(8, 1, 8));
        husk.setNoAi(true);
        float full = husk.getHealth();
        h.succeedWhen(() -> {
            if (husk.getHealth() >= full) h.fail("the guard should have struck the husk");
        });
    }

    @GameTest(template = "field", timeoutTicks = 300)
    public static void aCivilianGoesHomeWhenHostilesComeNear(GameTestHelper h) {
        floor(h);
        BlockPos home = new BlockPos(1, 1, 1);
        TownspersonEntity cook = person(h, new BlockPos(9, 1, 9), "cook");
        cook.setHome(h.absolutePos(home));
        Husk husk = h.spawn(EntityType.HUSK, new BlockPos(10, 1, 10));
        husk.setNoAi(true);
        h.succeedWhen(() -> {
            if (cook.distanceToSqr(h.absoluteVec(home.getCenter())) > 2.5 * 2.5) h.fail("not home yet");
            if (Roles.task(cook) != Task.SHELTERING) h.fail("should be sheltering, is " + Roles.task(cook));
        });
    }
}
