package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.wake.BossLadder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * What the two Foundry captives do when you talk to them.
 *
 * <p>The Archivist is locked in a cell, chained to the Keeper's ledgers; you speak to him through the hatch in its
 * door, and the first sight of him plays his scene ({@link ArchivistSighting}). Once the speaker reaches the
 * Keeper's act, he can wake it in the hall below after dark. When the Keeper falls he is gone
 * from his cell and moves into town like any resident (his arrival needs the {@code boss/foundry_keeper} flag).
 *
 * <p>The Mechanist is locked in a cell beside the Descent. The Keeper holds the keys; once it falls, talking to
 * her sets {@code rescued/mechanist} and she leaves for town.
 *
 * <p>Other bound captives answer here too: the Delver in the Ancient City ({@link com.cybersicilian.exile_frontier.delver.DelverCaptive}).
 */
public final class BoundCaptives {
    public static final String ARCHIVIST = "exile_frontier:archivist";
    public static final String MECHANIST = "exile_frontier:mechanist";
    public static final String MECHANIST_FLAG = "rescued/mechanist";

    private BoundCaptives() {
    }

    public static void interact(TownspersonEntity captive, Player player) {
        if (!(captive.level() instanceof ServerLevel level)) {
            return;
        }
        FoundryData town = FoundryData.get(level.getServer());
        String id = captive.residentId().map(Object::toString).orElse("");
        switch (id) {
            case ARCHIVIST -> archivist(level, town, captive, player);
            case MECHANIST -> mechanist(level, town, captive, player);
            case com.cybersicilian.exile_frontier.delver.DelverCaptive.ID ->
                    com.cybersicilian.exile_frontier.delver.DelverCaptive.interact(level, town, captive, player);
            default -> { if (player instanceof ServerPlayer sp) Cue.no(sp, captive, Why.TURNED); }
        }
    }

    /** Follow the Reckoning Board, retaining the pack's gate if a reload omits the Keeper. */
    static int keeperAct() {
        return BossLadder.rungs().stream()
                .filter(rung -> rung.entity().equals(FrontierRegistries.FOUNDRY_KEEPER.getId()))
                .mapToInt(BossLadder.Rung::act).findFirst().orElse(4);
    }

    private static void archivist(ServerLevel level, FoundryData town, TownspersonEntity captive, Player player) {
        if (town.hasFlag(FoundryKeeperEntity.FLAG)) {
            // Shouldn't happen (he's removed when the Keeper dies), but free him if a save kept him.
            captive.discard();
            return;
        }
        if (!(player instanceof ServerPlayer sp)) return;
        int required = keeperAct();
        if (Acts.of(sp) < required) {
            Cue.overheard(sp, captive, Component.translatable("exile_frontier.captive.archivist.early", required));
            return;
        }
        if (LocalSky.dayAt(level, captive.blockPosition())) {   // the sun over him (#1689)
            Cue.say(captive, Component.translatable("exile_frontier.captive.archivist.day"));
            return;
        }
        BlockPos keeperPos = town.keeperPos();
        if (!level.getEntitiesOfClass(FoundryKeeperEntity.class, new AABB(keeperPos).inflate(48.0)).isEmpty()) {
            Cue.say(captive, Component.translatable("exile_frontier.captive.archivist.awake"));
            return;
        }
        FoundryKeeperEntity keeper = FrontierRegistries.FOUNDRY_KEEPER.get()
                .spawn(level, keeperPos, MobSpawnType.EVENT);
        if (keeper != null) {
            keeper.setArena(keeperPos);
            keeper.setTarget(player);
            level.playSound(null, keeperPos, SoundEvents.ANVIL_LAND, captive.getSoundSource(), 3.0F, 0.5F);
            level.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.foundry_keeper.awakens"), false);
            Cue.say(captive,
                    Component.translatable("exile_frontier.captive.archivist.wake"));
            // the foundry_keeper/keeper_call node (#3228)
            com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:keeper_called", "archivist");
        }
    }

    private static void mechanist(ServerLevel level, FoundryData town, TownspersonEntity captive, Player player) {
        if (!town.hasFlag(FoundryKeeperEntity.FLAG)) {
            Cue.say(captive, Component.translatable("exile_frontier.captive.mechanist.locked"));
            return;
        }
        town.setFlag(MECHANIST_FLAG);
        Cue.say(captive, Component.translatable("exile_frontier.captive.mechanist.freed"));
        level.sendParticles(ParticleTypes.CLOUD, captive.getX(), captive.getY() + 1.0, captive.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
        captive.discard();
        com.cybersicilian.exile_commons.resident.Lodgings.sweep(level.getServer()); // to the Wake Hall's lodge
    }
}
