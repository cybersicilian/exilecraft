package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.job.WorkRota;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.growth.RaiseGameTest;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Controlled public freight only. The natural, empty-kit construction check is PioneerGameTest. */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class SupplyWalkGameTest {
    private static final BlockPos HALL = new BlockPos(5, 2, 10), FAR = HALL.east(78), SEALED = new BlockPos(26, 2, 4);
    private static final int LIMIT = 3000;
    private final GameTestHelper h;
    private final ServerLevel level;
    private final SettlementData.Town town;
    private final TownClock.Source shift;
    private ItemEntity sealed, cargo, personal;
    private Vec3 last;
    private int blockedTicks, farChecks, outward, inward, standDown;
    private double previousDistance;
    private boolean loaded, refused, delivered;

    private SupplyWalkGameTest(GameTestHelper h) {
        this.h = h;
        level = h.getLevel();
        town = SettlementData.get(level.getServer()).found(level, h.absolutePos(HALL), "Westway");
        shift = (l, t) -> t == town ? l.dimensionType().timeOfDay(4000L) : Double.NaN;
    }

    @GameTest(template = "field", batch = "pioneer_walk", skyAccess = true, timeoutTicks = LIMIT)
    public static void aPioneerPassesABlockedStopAndWalksTheLoadHome(GameTestHelper h) {
        BlockPos low = new BlockPos(0, 0, 0), high = new BlockPos(89, 7, 16);
        Arena.whenLoaded(h, low, high, () -> {
            RaiseGameTest.ownGround(h, low, high);
            RaiseGameTest.fence(h, low, high);
            for (var at : BlockPos.betweenClosed(low, high)) h.setBlock(at, at.getY() < 2 ? Blocks.STONE : Blocks.AIR);
            for (var at : BlockPos.betweenClosed(SEALED.offset(-3, 0, -3), SEALED.offset(3, 4, 3))) {
                if (at.getY() == 6 || Math.max(Math.abs(at.getX() - 26), Math.abs(at.getZ() - 4)) == 3)
                    h.setBlock(at, Blocks.STONE);
            }
            h.setBlock(HALL, CommonsRegistries.CHARTER.get());
            h.setBlock(HALL.west(), Blocks.BARREL);
            new SupplyWalkGameTest(h).begin();
        });
    }

    private ItemEntity parcel(BlockPos at, int n) {
        var cow = h.spawn(EntityType.COW, at);
        try {
            WorkLoad.putDown(cow, new ItemStack(Items.FLINT, n), town.settlement.id);
            var items = level.getEntitiesOfClass(ItemEntity.class, cow.getBoundingBox().inflate(2),
                    e -> WorkLoad.belongsTo(e, town.settlement.id));
            h.assertTrue(items.size() == 1, "expected one tagged parcel at " + at);
            var drop = items.getFirst();
            drop.setDeltaMovement(Vec3.ZERO);
            drop.setOnGround(true);
            drop.setNoPickUpDelay();
            return drop;
        } finally { cow.discard(); }
    }

    private void begin() {
        boolean started = false;
        try {
            TownClock.install(shift);
            var founder = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "Westway"));
            founder.moveTo(town.center.getX() + .5, town.center.getY(), town.center.getZ() + 1.5, 0, 0);
            town.charteredBy = Characters.id(founder);
            sealed = parcel(SEALED, 2);
            cargo = parcel(FAR, 5);
            Vec3 p = Vec3.atBottomCenterOf(h.absolutePos(FAR.west(4)));
            personal = new ItemEntity(level, p.x, p.y, p.z, new ItemStack(Items.FLINT, 3));
            personal.setDeltaMovement(Vec3.ZERO);
            h.assertTrue(level.addFreshEntity(personal) && stock() == 0, "starting inventory");
            h.assertTrue(CampInvitations.pioneer(founder, town, town.settlement.crew.revision()), "founding order");
            h.runAfterDelay(1, this::observe);
            started = true;
        } finally { if (!started) close(); }
    }

    private int stock() {
        return CoreStores.takePublic(level, town.center, 5, stack -> stack.is(Items.FLINT), 10, true).getCount();
    }

    private void observe() {
        boolean again = false;
        try {
            h.assertTrue(h.getTick() < LIMIT - 3, "route timed out, outbound=" + outward + " loaded=" + inward
                    + " blocked=" + blockedTicks + " recall checks=" + farChecks + " stored=" + stock());
            h.assertTrue(personal.isAlive() && personal.getItem().getCount() == 3 && personal.getTarget() == null,
                    "private cargo changed");
            h.assertTrue(sealed.isAlive() && sealed.getItem().getCount() == 2 && WorkLoad.belongsTo(sealed, town.settlement.id),
                    "unreachable cargo changed");
            if (level.getServer().getTickCount() % TownRooms.EVERY_TICKS == 0)
                RaiseGameTest.loadTown(level, town.center);
            var id = town.settlement.crew.arrivals().iterator().next();
            if (level.getEntity(id) instanceof TownspersonEntity body && sample(body)) {
                h.succeed();
                return;
            }
            h.runAfterDelay(1, this::observe);
            again = true;
        } finally { if (!again) close(); }
    }

    private boolean sample(TownspersonEntity body) {
        double distance = body.position().distanceTo(Vec3.atBottomCenterOf(town.center));
        if (delivered) {
            h.assertTrue(!WorkLoad.recorded(body) && stock() == 5, "delivery replayed on idle recovery");
            h.assertTrue(body.tickCount - standDown <= 101, "off-duty worker stayed outside the recovery radius");
            if (distance < 3) {
                h.assertTrue(previousDistance > 48 && body.tickCount % 100 == 0 && RoleGoal.shift(body).isEmpty(),
                        "expected the ordinary idle recall, not a walk or an active shift");
                return true;
            }
            previousDistance = distance;
            return false;
        }
        if (last != null) h.assertTrue(last.distanceToSqr(body.position()) <= 9, "jumped from " + last + " to " + body.position());
        last = body.position();
        boolean hauling = RoleGoal.shift(body).orElse(null) == WorkRota.Duty.HAUL;
        if (hauling && body.distanceToSqr(sealed) < 81) blockedTicks++;
        if (!hauling && blockedTicks >= 100 && !cargo.isRemoved()) refused = true;
        var pack = WorkLoad.cargo(body);
        if (!pack.isEmpty()) {
            h.assertTrue(hauling && cargo.isRemoved() && pack.size() == 1 && pack.getFirst().is(Items.FLINT)
                    && pack.getFirst().getCount() == 5, "wrong pickup " + pack);
            if (!loaded) h.assertTrue(distance > 72 && refused, "no real far pickup after the failed stop");
            loaded = true;
        }
        if (distance > 48) {
            h.assertTrue(level.getNearestPlayer(body, 32) == null, "an observer masked recovery");
            if (hauling && body.tickCount % 100 == 0) farChecks++;
            if (loaded) inward++; else outward++;
        }
        if (!loaded || !pack.isEmpty() || WorkLoad.recorded(body)) return false;
        h.assertTrue(distance < 4 && stock() == 5 && outward > 10 && inward > 10 && farChecks > 0,
                "unverified return at " + distance + " checks=" + farChecks + " stock=" + stock());
        LogUtils.getLogger().info("SupplyWalk arrived worker={} outward={} loaded={} checks={} blocked={} stock=5",
                body.getUUID(), outward, inward, farChecks, blockedTicks);
        // Independent negative control, only after the unassisted trip has been measured.
        var crew = town.settlement.crew;
        h.assertTrue(crew.setActive(false, crew.revision()), "could not stand down");
        delivered = true;
        standDown = body.tickCount;
        previousDistance = FAR.getX() - HALL.getX();
        body.teleportTo(h.absolutePos(FAR).getX() + 0.5, town.center.getY(), h.absolutePos(FAR).getZ() + 0.5);
        return false;
    }

    private void close() {
        TownClock.remove(shift);
        for (var id : town.settlement.crew.arrivals()) if (level.getEntity(id) instanceof TownspersonEntity body) body.discard();
        if (cargo != null) cargo.discard();
        if (sealed != null) sealed.discard();
        if (personal != null) personal.discard();
        SettlementData.get(level.getServer()).forget(town.settlement.id);
    }
}
