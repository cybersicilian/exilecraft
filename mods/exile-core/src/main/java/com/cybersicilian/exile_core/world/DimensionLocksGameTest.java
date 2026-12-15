package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Headless checks for a closed dimension lock: Iron's pocket dimension carries nobody in survival (#2375). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DimensionLocksGameTest {
    private static final GameProfile CASTER = new GameProfile(UUID.fromString("5b1f7e7c-2375-4c0d-9a51-0d1e5c1a2375"), "Caster");
    private static final ResourceKey<Level> POCKET = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "pocket_dimension"));
    private static final ResourceKey<Level> CYBERSPACE = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("cyberspace", "cyberspace_dimension"));

    private DimensionLocksGameTest() {}

    /** The pocket dimension's lock is closed: no advancement opens it, and a creative player still passes. */
    @GameTest(template = "empty")
    public static void pocketDimensionIsClosedInSurvival(GameTestHelper h) {
        DimensionLocks.Lock lock = DimensionLocks.INSTANCE.lockFor(POCKET);
        h.assertTrue(lock != null && lock.closed(), "Iron's pocket dimension has a closed lock");
        h.assertTrue(lock.advancement() == null, "a closed lock names no advancement");
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), CASTER);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        h.assertFalse(DimensionLocks.unlocked(p, lock), "a survival player is refused");
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        h.assertTrue(DimensionLocks.unlocked(p, lock), "a creative player passes, as through every lock");
        h.succeed();
    }

    /** Cyberspace, the one pocket world, keeps its Act 7 lock: an advancement, not a closed door. */
    @GameTest(template = "empty")
    public static void cyberspaceStaysAnActLock(GameTestHelper h) {
        DimensionLocks.Lock lock = DimensionLocks.INSTANCE.lockFor(CYBERSPACE);
        h.assertTrue(lock != null && !lock.closed() && lock.advancement() != null, "Cyberspace is locked by its advancement");
        h.succeed();
    }
}
