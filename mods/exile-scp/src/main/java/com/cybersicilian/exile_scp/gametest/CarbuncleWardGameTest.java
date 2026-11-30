package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The living ward (#823): a fed carbuncle, carried in a cage (its saved data, as Supplementaries' cage keeps it) and let
 * go in a doorway, climbs to the lintel and grips it; then it takes a raider coming through and lets the household
 * (players, villagers) pass.
 */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CarbuncleWardGameTest {
    private static final GameProfile KEEPER =
            new GameProfile(UUID.fromString("ca7b0c1e-0000-4000-8000-000000000823"), "ward_keeper");

    private CarbuncleWardGameTest() {}

    /** A doorway three blocks high: a stone floor at y 0 and a lintel at y 4. */
    private static void doorway(GameTestHelper h) {
        CarbuncleGameTest.clear(h, 4);
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                h.setBlock(new BlockPos(x, 4, z), Blocks.STONE);
            }
        }
    }

    /** A fed carbuncle, caged (saved) and let go on the doorway's floor (loaded from that save). */
    private static CarbuncleEntity releaseFromCage(GameTestHelper h) {
        CarbuncleEntity fed = h.spawn(ScpRegistry.CARBUNCLE.get(), new Vec3(1.5, 1, 1.5));
        fed.settle();
        CompoundTag cage = new CompoundTag();
        fed.saveWithoutId(cage);
        fed.discard();
        CarbuncleEntity released = ScpRegistry.CARBUNCLE.get().create(h.getLevel());
        if (released == null) throw new IllegalStateException("no carbuncle");
        released.load(cage);
        released.setUUID(UUID.randomUUID());
        Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
        released.moveTo(at.x, at.y, at.z);
        h.getLevel().addFreshEntity(released);
        return released;
    }

    @GameTest(template = "specimen_cell", timeoutTicks = 200)
    public static void aCagedFedCarbuncleGripsTheLintelAndTakesARaider(GameTestHelper h) {
        doorway(h);
        CarbuncleEntity ward = releaseFromCage(h);
        h.startSequence()
                .thenWaitUntil(() -> {
                    if (!ward.isSettled()) h.fail("the cage should keep it fed");
                    if (!ward.attached()) h.fail("let go in the doorway, it should climb to the lintel: at " + h.relativeVec(ward.position()));
                })
                .thenExecute(() -> {
                    ServerPlayer keeper = FakePlayerFactory.get(h.getLevel(), KEEPER);
                    Vec3 at = h.absoluteVec(new Vec3(1.5, 1, 1.5));
                    keeper.moveTo(at.x, at.y, at.z);
                    if (ward.canGrab(keeper)) h.fail("the ward should let a player through");
                    Villager villager = h.spawn(EntityType.VILLAGER, new Vec3(1.5, 1, 1.5));
                    if (ward.canGrab(villager)) h.fail("the ward should let a villager through");
                    villager.discard();
                })
                .thenExecute(() -> h.spawn(EntityType.PILLAGER, new Vec3(1.5, 1, 1.5)))
                .thenWaitUntil(() -> {
                    if (!(ward.held() instanceof Pillager)) h.fail("the ward should catch the raider in the doorway: held " + ward.held());
                })
                .thenSucceed();
    }
}
