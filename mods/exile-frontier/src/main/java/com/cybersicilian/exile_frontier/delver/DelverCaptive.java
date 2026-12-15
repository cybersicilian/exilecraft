package com.cybersicilian.exile_frontier.delver;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.cue.Cue;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Delver, Act 6's rescued resident (#1074; Ian, 2026-12-05: "a rescued resident per act", kept): a caver held in
 * the deep city: the Hushed City, Exile Wilderness's rebuild of the Ancient City (#157), or vanilla's city where it
 * still generates ({@code #exile_frontier:delver_maps}, the tag his charts lead to). The first time a player walks
 * into one he is found there, bound by the city's heart. While the Warden lives he won't move ("it hears the
 * door"); once it has fallen ({@code boss/warden}, the boss ladder's flag) talking to him sets {@code rescued/delver}
 * and he goes to the Wake Hall's lodge until the player gives him a town ({@code Lodgings}). In his town he charts
 * the next deep city ({@link ChartDeep}) and sells sculk parts. Talk reaches him through {@code BoundCaptives}, as
 * it does the Foundry's captives.
 *
 * <p>He is seated once per world ({@code delver/seated}), never again: like the Mechanist, there is one of him.
 */
public final class DelverCaptive {
    public static final String ID = "exile_frontier:delver";
    public static final String RESCUED = "rescued/delver";
    /** The Act 6 rung's flag ({@code boss_ladder}): the Warden has fallen. */
    public static final String WARDEN = "boss/warden";
    private static final String SEATED = "delver/seated";
    /** Ticks between checks of where each player stands. */
    private static final int EVERY = 40;
    /** How far from the city's centre column a standing spot is sought. */
    private static final int SEARCH = 12;

    private DelverCaptive() {
    }

    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        FoundryData data = FoundryData.get(level.getServer());
        if (data.hasFlag(SEATED) || data.hasFlag(RESCUED)) return;
        StructureStart city = level.structureManager().getStructureWithPieceAt(player.blockPosition(), h -> h.is(ChartDeep.CITIES));
        if (!city.isValid()) return;
        seat(level, city.getBoundingBox()).ifPresent(at -> data.setFlag(SEATED));
    }

    /** Seats the Delver at a standing spot near the city's centre; where, or empty when none was found or he isn't defined. */
    public static Optional<BlockPos> seat(ServerLevel level, BoundingBox box) {
        ResourceLocation id = ResourceLocation.parse(ID);
        ResidentDefinition def = ResidentDefinitions.get(id);
        if (def == null) {
            ExileFrontier.LOG.warn("No resident definition for {}, so the Ancient City has no Delver", id);
            return Optional.empty();
        }
        Optional<BlockPos> at = standingSpot(level, box);
        at.ifPresent(spot -> {
            TownspersonEntity captive = CommonsRegistries.TOWNSPERSON.get().spawn(level, spot, MobSpawnType.STRUCTURE);
            if (captive != null) {
                captive.bind(id, def);
                captive.setPersistenceRequired();
            }
        });
        return at;
    }

    /** A loaded floor block inside the box, nearest the centre column, with two blocks of air over it. */
    static Optional<BlockPos> standingSpot(ServerLevel level, BoundingBox box) {
        BlockPos c = box.getCenter();
        for (int r = 0; r <= SEARCH; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;   // the ring at r only
                    int x = c.getX() + dx, z = c.getZ() + dz;
                    if (!level.hasChunkAt(new BlockPos(x, c.getY(), z))) continue;
                    for (int y = box.minY() + 1; y <= box.maxY() - 2; y++) {
                        BlockPos feet = new BlockPos(x, y, z);
                        if (level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
                                && level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()) {
                            return Optional.of(feet);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** Talk with the bound Delver: locked while the Warden lives, freed after. */
    public static void interact(ServerLevel level, FoundryData data, TownspersonEntity captive, Player player) {
        if (!data.hasFlag(WARDEN)) {
            Cue.say(captive, Component.translatable("exile_frontier.captive.delver.locked"));
            return;
        }
        data.setFlag(RESCUED);
        Cue.say(captive, Component.translatable("exile_frontier.captive.delver.freed"));
        level.sendParticles(ParticleTypes.SCULK_SOUL, captive.getX(), captive.getY() + 1.0, captive.getZ(), 16, 0.3, 0.5, 0.3, 0.02);
        captive.discard();
        com.cybersicilian.exile_commons.resident.Lodgings.sweep(level.getServer()); // to the Wake Hall's lodge
    }
}
