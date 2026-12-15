package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.foundry.BoundCaptives;
import com.cybersicilian.exile_frontier.foundry.FoundryBarrierBlock;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.foundry.KeepersHallCools;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Foundry Keeper's end (docs/bosses/06 § Its end; Ian, 2026-12-03: "a small crumble" was not an end): it dies by
 * its own verb, a quench. On the killing blow its iron flares white one last time and the steam bursts off it; it
 * shudders rigid, sags to its knees, and its crucible tips forward and pours the last of its iron on the floor; the
 * heat goes out of it, the cast cracks with a ping, and at the end its shell splits and falls in sparks, soot and steam.
 * The server's half of the death clip ({@code death}, 3 s), on the same clock: {@link #TICKS} is its
 * {@code deathTicks}, and its model cools over all of it (FoundryKeeperGeoModel).
 */
final class KeeperDeath {
    /** Ticks it takes to die: the death clip's 3 s. */
    static final int TICKS = 60;
    /** The crucible tips over and pours (the clip's 1.7 s), for this long. */
    private static final int POURS = 34;
    private static final int POURING = 16;
    /** The cast cracks with a ping. */
    private static final int CRACK = 48;
    /** Ticks its last white heat takes to die out. */
    private static final int COOLS = 40;

    private KeeperDeath() {
    }

    /** Server, each tick of its death ({@code t} from 1). */
    static void beat(FoundryKeeperEntity keeper, ServerLevel level, int t) {
        keeper.showHeat(Math.round(ThermalShock.WHITE_HOT * Mth.clamp(1.0F - (t - 1) / (float) COOLS, 0.0F, 1.0F)));
        Vec3 at = keeper.position();
        if (t == 1) { // quenched: its last white heat, and the steam bursts off it
            level.sendParticles(FoundryKeeperEntity.FX.get("steam"), at.x, at.y + 2.0, at.z, 60, 1.0, 1.4, 1.0, 0.06);
            BossSound.play(level, at, "entity.foundry_keeper.quench", 4.0F, 0.5F);
            BossImpact.shake(level, at, 20.0, 0.35F, 10);
        }
        if (t < COOLS && t % 3 == 0) {
            level.sendParticles(FoundryKeeperEntity.FX.get("steam"), at.x, at.y + 3.0, at.z, 3, 0.6, 0.4, 0.6, 0.03);
        }
        Vec3 lip = at.add(Vec3.directionFromRotation(0.0F, keeper.yBodyRot).scale(1.4));
        if (t == POURS) {
            level.playSound(null, lip.x, lip.y, lip.z, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3.0F, 0.5F);
        }
        if (t >= POURS && t < POURS + POURING && t % 2 == 0) { // the last of its iron runs onto the floor
            level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), lip.x, at.y + 1.4, lip.z, 3, 0.15, 0.1, 0.15, 0.02);
            level.sendParticles(FoundryKeeperEntity.FX.get("flare"), lip.x, at.y + 0.2, lip.z, 2, 0.5, 0.05, 0.5, 0.01);
        }
        if (t == CRACK) { // the cast cracks
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2.5F, 1.8F);
            level.sendParticles(FoundryKeeperEntity.FX.get("spark"), at.x, at.y + 2.0, at.z, 20, 0.6, 0.9, 0.6, 0.2);
            BossImpact.shake(level, at, 16.0, 0.25F, 6);
        }
    }

    /**
     * Server, at {@link #TICKS}: the shell splits and falls in sparks, soot and steam, over a pool of its iron, and its
     * vault stands where it fell ({@link BossVault}).
     */
    static void end(FoundryKeeperEntity keeper, ServerLevel level) {
        AABB box = keeper.getBoundingBox();
        Vec3 c = box.getCenter();
        double sx = box.getXsize() / 3.0;
        double sy = box.getYsize() / 3.0;
        level.sendParticles(FoundryKeeperEntity.FX.get("spark"), c.x, c.y, c.z, 40, sx, sy, sx, 0.25);
        level.sendParticles(FoundryKeeperEntity.FX.get("soot"), c.x, c.y, c.z, 30, sx, sy, sx, 0.04);
        level.sendParticles(FoundryKeeperEntity.FX.get("steam"), c.x, c.y + 0.5, c.z, 40, sx, sy, sx, 0.05);
        Vec3 lip = keeper.position().add(Vec3.directionFromRotation(0.0F, keeper.yBodyRot).scale(1.4));
        int points = 16;
        for (int i = 0; i < points; i++) { // the pool it poured, setting
            double a = i * Mth.TWO_PI / points;
            level.sendParticles(FoundryKeeperEntity.FX.get("spatter"), lip.x + Math.cos(a) * 1.2, keeper.getY() + 0.15,
                    lip.z + Math.sin(a) * 1.2, 1, 0.1, 0.0, 0.1, 0.0);
        }
        BossImpact.shake(level, c, 40.0, 0.8F, 30);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_DESTROY, SoundSource.HOSTILE, 3.0F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 3.0F, 0.7F);
        // Out of the split shell, its vault (#1482): a Cast Key from its drops, one per fighter, opens one roll of its
        // scorchsteel and topaz beads for each player (loot_table/vaults/foundry_keeper).
        BossVault.place(level, keeper.blockPosition(), Direction.fromYRot(keeper.yBodyRot),
                BossVault.table("foundry_keeper"), new ItemStack(FrontierRegistries.CAST_KEY.get()));
    }

    /**
     * What its fall does to the Foundry (moved here from {@link FoundryKeeperEntity#die}, #2164): it sets
     * {@link FoundryKeeperEntity#FLAG}, its hall goes cold (#1893), every Keeper's Seal breaks (the Deep level and the
     * lower stair open), and the Archivist's chains break with it.
     */
    static void fell(FoundryKeeperEntity keeper, ServerLevel server) {
        FoundryData town = FoundryData.get(server.getServer());
        town.setFlag(FoundryKeeperEntity.FLAG);
        KeepersHallCools.begin(server.getServer()); // its hall goes cold (#1893)
        Resonance.bossFell(server.getServer(), FoundryKeeperEntity.FLAG); // and its Dissonant kill, for Brittle Cast (#1019)
        // Every Keeper's Seal in the Foundry breaks with it: the Deep level and the lower stair open.
        for (BlockPos seal : town.takeSeals()) {
            if (server.getBlockState(seal).is(FrontierRegistries.KEEPER_SEAL.get())) {
                FoundryBarrierBlock.open(server, seal, FrontierRegistries.KEEPER_SEAL.get());
            }
        }
        // The Archivist's chains break with the Keeper; he'll move into town once there's a room.
        server.getEntitiesOfClass(TownspersonEntity.class, keeper.getBoundingBox().inflate(64.0),
                r -> r.isBound() && r.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false))
                .forEach(r -> {
                    // The captive's own going, not the Keeper's matter: vanilla's poof.
                    server.sendParticles(ParticleTypes.CLOUD, r.getX(), r.getY() + 1, r.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
                    r.discard();
                });
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.foundry_keeper.defeated"), false);
    }
}
