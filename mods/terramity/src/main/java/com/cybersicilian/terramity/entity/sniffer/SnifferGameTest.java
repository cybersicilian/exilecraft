package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.PortEntities;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Both sniffer fights on a server (#3545): the summons, every move of both move tables forced on a sturdy husk, the
 * beams and the bomb, both phase changes, the ascent, the deaths back into a sniffer and the despawn when a player
 * dies near one. Each scenario is a batch of its own on a 29 × 29 stone pad, because a beam or a ring would reach the
 * next test's arena; each clears its arena when it ends. The boss's own melee is set to 0, so whatever hurts the husk
 * is the move under test. What a client sees (clips, beam models, particles) is not checked here.
 */
@GameTestHolder(Terramity.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SnifferGameTest {
    private SnifferGameTest() {}

    private static final int PAD = 14;
    private static final BlockPos BOSS = new BlockPos(0, 1, 0);

    /** A boss, its husk target {@code z} blocks south, and what the husk went through, for the failure messages. */
    private static final class Arena<B extends SnifferBoss> {
        final GameTestHelper h;
        final B boss;
        final Husk husk;
        int firstHurt = -1;
        String source = "nothing";
        double top;

        Arena(GameTestHelper h, B boss, Husk husk) {
            this.h = h;
            this.boss = boss;
            this.husk = husk;
            this.top = husk.getY();
            h.onEachTick(() -> {
                top = Math.max(top, husk.getY());
                if (firstHurt < 0 && hurt()) {
                    firstHurt = (int) h.getTick();
                    source = husk.getLastDamageSource() == null ? "?" : husk.getLastDamageSource().getMsgId();
                }
            });
        }

        GameTestHelper h() {
            return h;
        }

        B boss() {
            return boss;
        }

        Husk husk() {
            return husk;
        }

        boolean hurt() {
            return !husk.isAlive() || husk.getHealth() < husk.getMaxHealth();
        }

        double dist() {
            return boss.distanceTo(husk);
        }

        void check(boolean ok, String what) {
            if (!ok) h.fail(what + " [tick " + h.getTick() + "; husk " + fmt(husk.position()) + " hp " + husk.getHealth()
                    + " top y " + String.format("%.1f", top) + ", first hurt " + firstHurt + " by " + source + "; boss "
                    + fmt(boss.position()) + (boss.isRemoved() ? " removed" : "") + " busy " + boss.busy() + "; floor y "
                    + h.absolutePos(BlockPos.ZERO).getY() + "]");
        }

        static String fmt(Vec3 v) {
            return String.format("(%.1f %.1f %.1f)", v.x, v.y, v.z);
        }
    }

    // ---- the summons

    @GameTest(template = "empty", batch = "sniffer_summon", timeoutTicks = 60)
    public static void lightningUnchainsSniffer(GameTestHelper h) {
        pad(h);
        Sniffer sniffer = h.spawn(EntityType.SNIFFER, BOSS);
        h.runAtTickTime(2, () -> strike(h, sniffer.position()));
        end(h, 30, () -> {
            check(h, sniffer.isRemoved(), "the struck sniffer should be gone");
            check(h, !near(h, SuperSnifferEntity.class, e -> true).isEmpty(), "a Super Sniffer should stand in its place");
        });
    }

    @GameTest(template = "empty", batch = "sniffer_ascent", timeoutTicks = 280)
    public static void lightningOnDyingSuperCallsUltra(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 12, true);
        h.runAtTickTime(2, () -> {
            a.boss().setHealth(a.boss().getMaxHealth() * 0.05F);
            strike(h, a.boss().position());
        });
        h.runAtTickTime(20, () -> {
            a.check(a.boss().isRemoved(), "a struck phase-2 Super at 5% health should ascend");
            List<UltraSnifferEntity> ultra = near(h, UltraSnifferEntity.class, e -> true);
            a.check(ultra.size() == 1, "one Ultra Sniffer should arrive, found " + ultra.size());
            a.check(!ultra.get(0).hurt(ultra.get(0).damageSources().generic(), 50F), "the arriving Ultra takes no harm");
        });
        end(h, 250, () -> {
            UltraSnifferEntity ultra = near(h, UltraSnifferEntity.class, e -> true).get(0);
            a.check(!ultra.busy() && !ultra.isNoGravity(), "the Ultra should have landed and be free to fight");
            a.check(ultra.getY() < h.absolutePos(BOSS).getY() + 2, "the Ultra should stand on the floor, at y " + ultra.getY());
        });
    }

    @GameTest(template = "empty", batch = "sniffer_no_ascent", timeoutTicks = 60)
    public static void lightningOnHealthySuperDoesNothing(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 12, true);
        h.runAtTickTime(2, () -> strike(h, a.boss().position()));
        end(h, 30, () -> {
            a.check(a.boss().isAlive() && !a.boss().isRemoved(), "a healthy Super shrugs lightning off");
            a.check(a.boss().getHealth() == a.boss().getMaxHealth(), "lightning should not hurt it");
            a.check(near(h, UltraSnifferEntity.class, e -> true).isEmpty(), "no Ultra at full health");
        });
    }

    // ---- the Super Sniffer's table (specs/sniffers.md §2.6)

    @GameTest(template = "empty", batch = "super_stomp", timeoutTicks = 80)
    public static void superStomp(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 4, false);
        force(a, 1);
        end(h, 50, () -> a.check(a.hurt(), "the stomp's ring should reach a husk 4 blocks off"));
    }

    @GameTest(template = "empty", batch = "super_slam", timeoutTicks = 90)
    public static void superSlam(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 5, false);
        force(a, 2);
        end(h, 62, () -> a.check(a.hurt(), "the slam should hurt a husk 5 blocks off"));
    }

    @GameTest(template = "empty", batch = "super_dash", timeoutTicks = 90)
    public static void superDash(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 10, false);
        Vec3 start = a.boss().position();
        force(a, 3);
        end(h, 60, () -> {
            a.check(a.boss().position().distanceTo(start) > 4, "the dash should carry the boss toward its target");
            a.check(a.hurt(), "the dash should run the husk down");
        });
    }

    @GameTest(template = "empty", batch = "super_uppercut", timeoutTicks = 60)
    public static void superUppercut(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 3, false);
        force(a, 4);
        end(h, 25, () -> {
            a.check(a.hurt(), "the uppercut should hurt the husk");
            a.check(a.top > h.absolutePos(BOSS).getY() + 2, "the uppercut should launch the husk");
        });
    }

    @GameTest(template = "empty", batch = "super_teleport", timeoutTicks = 60)
    public static void superTeleport(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 12, false);
        force(a, 5);
        end(h, 30, () -> a.check(a.dist() < 4, "the teleport should land beside the target, it is " + a.dist() + " off"));
    }

    @GameTest(template = "empty", batch = "super_kamehameha", timeoutTicks = 240)
    public static void superKamehameha(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 12, false);
        force(a, 6);
        h.runAtTickTime(80, () -> beamAims(a, SnifferBeamEntity.Kind.kamehameha));
        h.runAtTickTime(130, () -> a.check(a.hurt(), "the Kamehameha should burn the husk"));
        end(h, 215, () -> a.check(beams(h).isEmpty(), "the beam should be gone when the move ends"));
    }

    @GameTest(template = "empty", batch = "super_teleport_slam", timeoutTicks = 130)
    public static void superTeleportSlam(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 6, true);
        force(a, 7);
        h.runAtTickTime(32, () -> a.check(a.boss().getY() > a.husk().getY() + 10, "it should hang high over its target"));
        end(h, 100, () -> a.check(a.hurt(), "the falling slam should hurt the husk"));
    }

    @GameTest(template = "empty", batch = "super_spirit_bomb", timeoutTicks = 300)
    public static void superSpiritBomb(GameTestHelper h) {
        Arena<SuperSnifferEntity> a = arena(h, PortEntities.SUPER_SNIFFER.get(), 8, true);
        h.runAtTickTime(1, () -> a.boss().finisher(a.husk()));
        h.runAtTickTime(50, () -> a.check(bombs(h).size() == 1, "one Spirit Bomb should hang over the boss"));
        end(h, 250, () -> {
            a.check(bombs(h).isEmpty(), "the Spirit Bomb should have burst and gone: " + bombs(h).stream()
                    .map(b -> "age " + b.tickCount + " at " + Arena.fmt(b.position())).toList());
            a.check(a.hurt(), "the Spirit Bomb should hurt the husk");
            a.check(!a.boss().isNoGravity(), "the boss should come back down");
        });
    }

    @GameTest(template = "empty", batch = "super_transform", timeoutTicks = 260)
    public static void superTransforms(GameTestHelper h) {
        transforms(h, arena(h, PortEntities.SUPER_SNIFFER.get(), 12, false), 165, 215);
    }

    @GameTest(template = "empty", batch = "super_death", timeoutTicks = 160)
    public static void superDiesBackIntoSniffer(GameTestHelper h) {
        diesBack(h, arena(h, PortEntities.SUPER_SNIFFER.get(), 12, true));
    }

    @GameTest(template = "empty", batch = "super_despawn", timeoutTicks = 80)
    public static void superLeavesWhenPlayerDies(GameTestHelper h) {
        pad(h);
        SuperSnifferEntity boss = h.spawn(PortEntities.SUPER_SNIFFER.get(), BOSS);
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(0, 1, 8)));
        player.teleportTo(at.x, at.y, at.z);
        h.runAtTickTime(3, player::kill);
        end(h, 40, () -> check(h, boss.isRemoved(), "a player dying 8 blocks off should send the boss away"));
    }

    // ---- the Ultra Sniffer's table (§3.3)

    @GameTest(template = "empty", batch = "ultra_stomp", timeoutTicks = 80)
    public static void ultraStomp(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 5, false);
        force(a, 1);
        end(h, 45, () -> a.check(a.hurt(), "the stomp's ring should reach a husk 5 blocks off"));
    }

    @GameTest(template = "empty", batch = "ultra_slam", timeoutTicks = 80)
    public static void ultraSlam(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 5, false);
        force(a, 2);
        end(h, 45, () -> a.check(a.hurt(), "the slam should hurt a husk 5 blocks off"));
    }

    @GameTest(template = "empty", batch = "ultra_teleport", timeoutTicks = 60)
    public static void ultraTeleport(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 12, false);
        force(a, 3);
        end(h, 15, () -> a.check(a.dist() < 4, "the teleport should land beside the target, it is " + a.dist() + " off"));
    }

    @GameTest(template = "empty", batch = "ultra_uppercut", timeoutTicks = 60)
    public static void ultraUppercut(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 3, false);
        force(a, 4);
        end(h, 25, () -> a.check(a.hurt(), "the uppercut should hurt the husk"));
    }

    @GameTest(template = "empty", batch = "ultra_teleport_slam", timeoutTicks = 120)
    public static void ultraTeleportSlam(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 8, false);
        force(a, 5);
        h.runAtTickTime(15, () -> a.check(a.boss().getY() > a.husk().getY() + 8, "it should hang high over its target"));
        end(h, 80, () -> a.check(a.hurt(), "the falling slam should hurt the husk"));
    }

    @GameTest(template = "empty", batch = "ultra_galick_gun", timeoutTicks = 230)
    public static void ultraGalickGun(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 12, false);
        force(a, 6);
        h.runAtTickTime(90, () -> beamAims(a, SnifferBeamEntity.Kind.galick_gun));
        h.runAtTickTime(140, () -> a.check(a.hurt(), "the Galick Gun should burn the husk"));
        end(h, 200, () -> a.check(beams(h).isEmpty(), "the beam should be gone when the move ends"));
    }

    @GameTest(template = "empty", batch = "ultra_dash", timeoutTicks = 110)
    public static void ultraDash(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 8, false);
        force(a, 7);
        end(h, 75, () -> a.check(a.hurt(), "the dash should run the husk down"));
    }

    @GameTest(template = "empty", batch = "ultra_flip", timeoutTicks = 180)
    public static void ultraFlip(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 6, true);
        force(a, 8);
        // Read before its lock ends (140): phase 2's clock rolls the next move at once after it.
        end(h, 130, () -> {
            a.check(a.hurt(), "the flip's strikes should land on the husk");
            a.check(!a.boss().isInvisible() && !a.boss().isNoGravity(), "the boss should be back, visible and grounded");
        });
    }

    @GameTest(template = "empty", batch = "ultra_counter", timeoutTicks = 120)
    public static void ultraCounter(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 6, true);
        force(a, 9);
        end(h, 76, () -> {
            a.check(a.hurt(), "the counter's strikes should land on the husk");
            a.check(!a.boss().isInvisible(), "the boss should be visible again");
        });
    }

    @GameTest(template = "empty", batch = "ultra_final_kamehameha", timeoutTicks = 540)
    public static void ultraFinalKamehameha(GameTestHelper h) {
        Arena<UltraSnifferEntity> a = arena(h, PortEntities.ULTRA_SNIFFER.get(), 14, true);
        h.runAtTickTime(1, () -> a.boss().finisher(a.husk()));
        h.runAtTickTime(230, () -> beamAims(a, SnifferBeamEntity.Kind.final_kamehameha));
        h.runAtTickTime(300, () -> a.check(a.hurt(), "the Final Kamehameha should burn the husk"));
        end(h, 500, () -> {
            a.check(beams(h).isEmpty(), "the beam should be gone when the move ends");
            a.check(!a.boss().busy() && !a.boss().isNoGravity(), "the boss should be free and grounded again");
        });
    }

    @GameTest(template = "empty", batch = "ultra_transform", timeoutTicks = 230)
    public static void ultraTransforms(GameTestHelper h) {
        transforms(h, arena(h, PortEntities.ULTRA_SNIFFER.get(), 12, false), 100, 185);
    }

    @GameTest(template = "empty", batch = "ultra_death", timeoutTicks = 160)
    public static void ultraDiesBackIntoSniffer(GameTestHelper h) {
        diesBack(h, arena(h, PortEntities.ULTRA_SNIFFER.get(), 12, true));
    }

    // ---- shared scenarios

    /** A death in phase 1 is cancelled: the cinematic runs, phase 2 arrives at full health, and the boss is free again. */
    private static void transforms(GameTestHelper h, Arena<? extends SnifferBoss> a, int healed, int free) {
        h.runAtTickTime(2, () -> {
            a.boss().hurt(a.boss().damageSources().generic(), 100_000F);
            a.check(a.boss().isAlive() && a.boss().getHealth() == 1, "a phase-1 death should leave it at 1 health");
            a.check(a.boss().transforming, "it should be transforming");
            a.check(!a.boss().hurt(a.boss().damageSources().generic(), 50F), "nothing hurts it mid-transformation");
        });
        h.runAtTickTime(healed, () -> {
            a.check(a.boss().phase2(), "phase 2 should have begun by tick " + healed);
            a.check(a.boss().getHealth() == a.boss().getMaxHealth(), "phase 2 starts at full health");
        });
        end(h, free, () -> a.check(!a.boss().transforming && !a.boss().busy(), "the cinematic should be over"));
    }

    /** A phase-2 death plays the long death clip, then a vanilla sniffer stands where the boss fell. */
    private static void diesBack(GameTestHelper h, Arena<? extends SnifferBoss> a) {
        h.runAtTickTime(2, () -> a.boss().kill());
        end(h, 115, () -> {
            a.check(a.boss().isRemoved(), "the boss's body should be gone after its death clip");
            check(h, !near(h, Sniffer.class, e -> true).isEmpty(), "a plain sniffer should stand there");
        });
    }

    /** The beam stands at the muzzle and its line runs through the husk (the server's aim; the model's is the client's). */
    private static void beamAims(Arena<? extends SnifferBoss> a, SnifferBeamEntity.Kind kind) {
        List<SnifferBeamEntity> beams = beams(a.h());
        a.check(beams.size() == 1, "one " + kind + " beam should be out, found " + beams.size());
        SnifferBeamEntity beam = beams.get(0);
        a.check(beam.kind() == kind, "the beam should be a " + kind + ", is a " + beam.kind());
        Vec3 dir = Vec3.directionFromRotation(beam.pitch(), beam.yaw());
        Vec3 toHusk = new Vec3(a.husk().getX(), a.husk().getY(0.5), a.husk().getZ()).subtract(beam.position()).normalize();
        double degrees = Math.toDegrees(Math.acos(Math.min(1, dir.dot(toHusk))));
        a.check(degrees < 5, "the beam should point at the husk; it is " + degrees + "° off");
        a.check(beam.length() > beam.position().distanceTo(a.husk().position()) - 1, "the beam should reach the husk: length "
                + beam.length() + " from " + Arena.fmt(beam.position()) + " yaw " + beam.yaw() + " pitch " + beam.pitch());
    }

    // ---- set-up and tear-down

    private static <B extends SnifferBoss> Arena<B> arena(GameTestHelper h, EntityType<B> type, int z, boolean phase2) {
        pad(h);
        B boss = h.spawn(type, BOSS);
        boss.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
        boss.getAttribute(Attributes.ATTACK_KNOCKBACK).setBaseValue(0);
        boss.setPhase2(phase2);
        Husk husk = h.spawn(EntityType.HUSK, new BlockPos(0, 1, z));
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        husk.setHealth(1024);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        husk.setSilent(true);
        boss.setTarget(husk);
        return new Arena<>(h, boss, husk);
    }

    /** Forces move {@code n} of the boss's table on the first tick, at the real distance to the husk. */
    private static void force(Arena<? extends SnifferBoss> a, int n) {
        a.h().runAtTickTime(1, () -> {
            switch (a.boss()) {
                case SuperSnifferEntity s -> s.pick(n, a.husk(), a.dist());
                case UltraSnifferEntity u -> u.pick(n, a.husk(), a.dist());
                default -> a.h().fail("no move table for " + a.boss());
            }
            a.check(a.boss().busy(), "move " + n + " should have started at distance " + a.dist());
        });
    }

    /**
     * A stone floor and clear air above it, wide enough for the rings, beams and teleports, with every chunk the fight
     * can reach kept ticking: a GameTest only ticks its own template's chunk, and a boss that dashes, or a beam or bomb
     * that sits, across a chunk border would freeze there.
     */
    private static void pad(GameTestHelper h) {
        forceChunks(h, true);
        for (int x = -PAD; x <= PAD; x++) {
            for (int z = -PAD; z <= PAD; z++) {
                h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
                for (int y = 1; y <= 12; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
            }
        }
    }

    /** Real lightning (it raises the strike event and calls {@code thunderHit}), not the bosses' visual bolts. */
    private static void strike(GameTestHelper h, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(h.getLevel());
        if (bolt == null) {
            h.fail("no lightning");
            return;
        }
        bolt.moveTo(at);
        h.getLevel().addFreshEntity(bolt);
    }

    /** Runs the last checks at {@code tick}, clears the arena whatever they found, and passes. */
    private static void end(GameTestHelper h, int tick, Runnable checks) {
        h.runAtTickTime(tick, () -> {
            try {
                checks.run();
            } finally {
                clear(h);
            }
            h.succeed();
        });
    }

    private static AABB box(GameTestHelper h) {
        return new AABB(h.absolutePos(BOSS)).inflate(64);
    }

    private static <E extends Entity> List<E> near(GameTestHelper h, Class<E> type, Predicate<E> filter) {
        return h.getLevel().getEntitiesOfClass(type, box(h), e -> e.isAlive() && filter.test(e));
    }

    private static List<SnifferBeamEntity> beams(GameTestHelper h) {
        return near(h, SnifferBeamEntity.class, e -> true);
    }

    private static List<SpiritBombEntity> bombs(GameTestHelper h) {
        return near(h, SpiritBombEntity.class, e -> true);
    }

    private static void clear(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        level.getEntitiesOfClass(Entity.class, box(h), e -> !(e instanceof Player)).forEach(Entity::discard);
        forceChunks(h, false);
    }

    private static void forceChunks(GameTestHelper h, boolean on) {
        BlockPos o = h.absolutePos(BOSS);
        int r = (PAD >> 4) + 2;
        for (int cx = (o.getX() >> 4) - r; cx <= (o.getX() >> 4) + r; cx++) {
            for (int cz = (o.getZ() >> 4) - r; cz <= (o.getZ() >> 4) + r; cz++) h.getLevel().setChunkForced(cx, cz, on);
        }
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }
}
