package com.cybersicilian.exile_frontier.gametest;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.Level;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Survival test players for Frontier's GameTests. A plain FakePlayer can't be hurt, so it can't show a toll
 * landing; this one can. Vanilla's mock player isn't usable yet: its login trips Exile Core's ledger_hud payload
 * (#243). Players are added to the level (so entity searches find them) and removed when the test ends, passed or
 * failed ({@link TestEnd}, #2006). Their teleports are recorded (and carried out within a level) and their system
 * messages kept by translation key.
 */
public final class TestPlayers {
    private TestPlayers() {
    }

    /** The teleport requested for an actor, including cross-level destinations. */
    public record Teleport(ResourceKey<Level> dimension, Vec3 to) {
    }

    public static final class TestPlayer extends FakePlayer {
        public final List<String> messages = new ArrayList<>();
        /** Every hit aimed at this player, whatever armor, effects or a health mod then make of it. */
        public final List<DamageSource> hits = new ArrayList<>();
        public Teleport lastTeleport;

        TestPlayer(ServerLevel level, GameProfile profile) {
            super(level, profile);
            // Optional payload checks run even on actors outside the player list. Never change
            // FakePlayer's shared dummy connection, which has no channel for those checks.
            connection = new ServerGamePacketListenerImpl(level.getServer(), MockPlayers.testConnection(),
                    this, CommonListenerCookie.createInitial(profile, false));
            MockPlayers.vulnerable(this);
        }

        @Override
        public void teleportTo(ServerLevel level, double x, double y, double z, float yRot, float xRot) {
            lastTeleport = new Teleport(level.dimension(), new Vec3(x, y, z));
            if (level == level()) {
                moveTo(x, y, z, yRot, xRot);
            }
        }

        /**
         * The short teleport ({@code ServerPlayer}'s goes through the connection, and a FakePlayer's handler drops it,
         * so the player stayed where they stood): recorded and carried out like the long one.
         */
        @Override
        public void teleportTo(double x, double y, double z) {
            lastTeleport = new Teleport(level().dimension(), new Vec3(x, y, z));
            moveTo(x, y, z, getYRot(), getXRot());
        }

        @Override
        public boolean hurt(DamageSource source, float amount) {
            hits.add(source);
            return super.hurt(source, amount);
        }

        @Override
        public void sendSystemMessage(Component message) {
            messages.add(message.getContents() instanceof TranslatableContents t ? t.getKey() : message.getString());
        }

        @Override
        public boolean isInvulnerableTo(DamageSource source) {
            return false;
        }
    }

    /** A survival player at an absolute position, in the level until the test ends. */
    public static TestPlayer spawn(GameTestHelper helper, Vec3 at, String name) {
        ServerLevel level = helper.getLevel();
        TestPlayer player = new TestPlayer(level, new GameProfile(UUID.randomUUID(), name));
        player.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(player);
        TestEnd.then(helper, player::discard);
        return player;
    }

    /** Takes the player out of the level again (FakePlayers are never ticked, so nothing else removes them). */
    public static void remove(TestPlayer player) {
        player.discard();
    }
}
