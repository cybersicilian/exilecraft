package com.cybersicilian.exile_core.stealth;

import com.cybersicilian.exile.rules.stealth.Notice;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.api.Sight;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The real Sight (#1429). A villager stands in for a townsperson (Exile Commons' are watchers the same way, as
 * talkers). A crouched player in a sealed dark room behind it is unseen; the same player crouched at noon in front
 * of it is seen; {@link Sight#witnesses} returns the villager that faces the player and not the one looking away or
 * the one behind a wall. Noon is set only for the moment of looking and put back, since other tests share the clock.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class StealthGameTest {
    /** Yaw looking toward +x (at the player) and toward -x (away). */
    private static final float TOWARD = -90, AWAY = 90;

    private StealthGameTest() {}

    private static Villager townsperson(GameTestHelper h, int x, int z, float yaw) {
        Villager v = h.spawn(EntityType.VILLAGER, new BlockPos(x, 2, z));
        v.setNoAi(true);   // a real one would turn to look; the test fixes where it looks
        Vec3 at = h.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5));
        v.moveTo(at.x, at.y, at.z, yaw, 0);
        v.setYHeadRot(yaw);
        v.yHeadRotO = yaw;
        v.yBodyRot = yaw;
        return v;
    }

    private static ServerPlayer sneaker(GameTestHelper h, int x, int z) {
        ServerPlayer p = MockPlayers.join(h, "sneak" + x + z);
        Vec3 at = h.absoluteVec(new Vec3(x + 0.5, 2, z + 0.5));
        p.moveTo(at.x, at.y, at.z, 90, 0);
        p.setShiftKeyDown(true);
        p.setPose(Pose.CROUCHING);
        return p;
    }

    /** Runs {@code look} at noon with clear skies' light, then puts the clock back. */
    private static <T> T atNoon(ServerLevel level, Supplier<T> look) {
        long was = level.getDayTime();
        level.setDayTime(was - was % 24_000 + 6_000);
        try {
            return look.get();
        } finally {
            level.setDayTime(was);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "stealth")
    public static void sneakingInTheDarkBehindIsUnseen(GameTestHelper h) {
        Arena.forceLoad(h, BlockPos.ZERO, new BlockPos(9, 6, 9));
        for (int x = 0; x <= 8; x++) for (int y = 1; y <= 5; y++) for (int z = 0; z <= 8; z++) {
            boolean shell = x == 0 || x == 8 || y == 1 || y == 5 || z == 0 || z == 8;
            h.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
        }
        Villager v = townsperson(h, 2, 4, AWAY);
        ServerPlayer p = sneaker(h, 5, 4);
        h.runAfterDelay(30, () -> { try {
            BlockPos eyes = BlockPos.containing(p.getEyePosition());
            int block = h.getLevel().getBrightness(LightLayer.BLOCK, eyes), sky = h.getLevel().getBrightness(LightLayer.SKY, eyes);
            if (block + sky > 0) h.fail("the sealed room is lit: block " + block + ", sky " + sky);
            double behind = atNoon(h.getLevel(), () -> ExileServices.sight().noticed(v, p));
            if (behind > 0) h.fail("noticed " + behind + " sneaking in the dark behind");
            v.setYHeadRot(TOWARD);
            v.yHeadRotO = TOWARD;
            double ahead = atNoon(h.getLevel(), () -> ExileServices.sight().noticed(v, p));
            if (ahead >= Notice.SEEN) h.fail("seen (" + ahead + ") in the dark three blocks ahead");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        } });
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "stealth")
    public static void sneakingInDaylightInFrontIsSeen(GameTestHelper h) {
        Arena.forceLoad(h, BlockPos.ZERO, new BlockPos(9, 6, 9));
        Villager v = townsperson(h, 2, 4, TOWARD);
        ServerPlayer p = sneaker(h, 5, 4);
        h.runAfterDelay(5, () -> { try {
            int sky = h.getLevel().getBrightness(LightLayer.SKY, BlockPos.containing(p.getEyePosition()));
            if (sky < 12) h.fail("the test floor is under cover: sky light " + sky);
            double seen = atNoon(h.getLevel(), () -> ExileServices.sight().noticed(v, p));
            if (seen < Notice.SEEN) h.fail("only " + seen + " in daylight three blocks ahead");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        } });
    }

    @GameTest(template = "empty", timeoutTicks = 100, batch = "stealth")
    public static void witnessesAreOnlyThoseWhoSee(GameTestHelper h) {
        Arena.forceLoad(h, BlockPos.ZERO, new BlockPos(12, 6, 9));
        for (int y = 2; y <= 4; y++) for (int z = 2; z <= 6; z++) h.setBlock(new BlockPos(8, y, z), Blocks.STONE);
        Villager facing = townsperson(h, 2, 4, TOWARD);
        Villager away = townsperson(h, 2, 6, AWAY);
        Villager walled = townsperson(h, 10, 4, AWAY);   // AWAY is -x: toward the player, through the wall
        ServerPlayer p = sneaker(h, 5, 4);
        h.runAfterDelay(5, () -> { try {
            List<LivingEntity> saw = atNoon(h.getLevel(), () -> ExileServices.sight().witnesses(h.getLevel(), p, 16));
            if (!saw.contains(facing)) h.fail("the villager facing the player is not a witness: " + saw);
            if (saw.contains(away)) h.fail("the villager looking away is a witness");
            if (saw.contains(walled)) h.fail("the villager behind the wall is a witness");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        } });
    }
}
