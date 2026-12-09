package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.demo.DemoStates.Result;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Foundry's demo states for the gate kits (#2573, Exile Core's {@code DemoStates}): the run's state a kit can't
 * place. {@code keeper_fallen} records the Foundry Keeper's death, so a Keeper's Seal opens by hand and a Descent gate
 * opens its drop to the landing below; {@code foundry_landing} sets the tester in the landing beside its Ascent gate.
 * Both act on the world, not a copy: they are for a test world.
 */
public final class FoundryDemo {
    private FoundryDemo() {}

    /** The Keeper's flag, as its death sets it. The seals stay standing: a kit's seal (or the Foundry's) opens by hand. */
    public static Result keeperFallen(ServerPlayer p) {
        FoundryData town = FoundryData.get(p.getServer());
        if (town.hasFlag(FoundryKeeperEntity.FLAG)) return Result.ok("The Foundry Keeper had already fallen in this world.");
        town.setFlag(FoundryKeeperEntity.FLAG);
        KeepersHallCools.begin(p.getServer()); // its hall goes cold over the next minute, as on its death (#1893)
        return Result.ok("The Foundry Keeper has fallen in this world, for good.");
    }

    /** The landing in the layer below (built if there is none yet), the tester at its centre facing the Ascent gate. */
    public static Result landing(ServerPlayer p) {
        FoundryData town = FoundryData.get(p.getServer());
        if (!town.foundryBuilt()) return Result.no("This world has no Foundry yet: the Ascent gate would lead nowhere.");
        ServerLevel below = Below.level(p.getServer());
        if (below == null) return Result.no("This server has no layer below the Foundry.");
        BlockPos at = DescentGateBlock.landing(below, town);
        p.teleportTo(below, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 90.0F, 0.0F); // west, toward the gate
        return Result.ok("You stand in the Descent's landing; the Ascent gate is two blocks west.");
    }
}
