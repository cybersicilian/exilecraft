package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.Lodgings;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Reaches' residents (#1074; docs/progression/acts/act-10-reaches.md § The residents): one Iteration stranded in
 * each Reach, the Horologist, the Glassblower, the Lineman and the Lens-grinder. The first time anyone lands in a Reach
 * its resident is seated near the landing (the keeper's hall takes the seat once halls exist), bound while the Reach's
 * keeper lives. Once it has fallen ({@link Reach#keeperFlag}) talking to them sets {@code rescued/<resident>} and they
 * go to the Wake Hall's lodge, as the Delver does. Each is seated once per world.
 */
public final class ReachResidents {
    /** The hint the Act 10 tab's residents node listens for. */
    static final String HINT = "exile_frontier:reach_rescued";

    private ReachResidents() {}

    static String id(Reach r) { return ExileFrontier.MOD_ID + ":" + r.resident; }

    static String rescued(Reach r) { return "rescued/" + r.resident; }

    /** Seats the Reach's resident beside the landing, once per world. */
    static void arrived(ServerLevel level, Reach reach, BlockPos landing) {
        FoundryData data = FoundryData.get(level.getServer());
        String seated = "reach/" + reach.resident + "/seated";
        if (data.hasFlag(seated) || data.hasFlag(rescued(reach))) return;
        ResourceLocation rl = ResourceLocation.parse(id(reach));
        ResidentDefinition def = ResidentDefinitions.get(rl);
        if (def == null) {
            ExileFrontier.LOG.warn("No resident definition for {}, so the {} has no resident", rl, reach.id);
            return;
        }
        int x = landing.getX() + 6, z = landing.getZ();
        BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        TownspersonEntity captive = CommonsRegistries.TOWNSPERSON.get().spawn(level, at, MobSpawnType.STRUCTURE);
        if (captive == null) return;
        captive.bind(rl, def);
        captive.setPersistenceRequired();
        data.setFlag(seated);
    }

    /** Talk with a bound Reach resident; false when the captive is not one of them. */
    public static boolean interact(ServerLevel level, FoundryData data, TownspersonEntity captive, Player player) {
        String id = captive.residentId().map(Object::toString).orElse("");
        Optional<Reach> reach = java.util.Arrays.stream(Reach.values()).filter(r -> id(r).equals(id)).findFirst();
        if (reach.isEmpty()) return false;
        Reach r = reach.get();
        if (!data.hasFlag(r.keeperFlag)) {
            Cue.say(captive, Component.translatable("exile_frontier.captive." + r.resident + ".locked"));
            return true;
        }
        data.setFlag(rescued(r));
        Cue.say(captive, Component.translatable("exile_frontier.captive." + r.resident + ".freed"));
        level.sendParticles(ParticleTypes.END_ROD, captive.getX(), captive.getY() + 1.0, captive.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
        captive.discard();
        if (player instanceof ServerPlayer sp) ExileHints.fire(sp, HINT, r.resident);
        Lodgings.sweep(level.getServer());   // to the Wake Hall's lodge
        return true;
    }
}
