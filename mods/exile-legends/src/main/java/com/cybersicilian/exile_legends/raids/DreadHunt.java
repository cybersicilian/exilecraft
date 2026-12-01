package com.cybersicilian.exile_legends.raids;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The biter dimension as a horror expedition: the hive hears you. A player who has been in MineTorio's biter dimension
 * past the grace ({@link Dread#huntRange}) is heard by its hunters ({@code #exile_legends:hunters}: the Queen and the
 * Overmind) from further the longer they stay, half as far while crouching; a hunter with nothing to fight that hears
 * them screeches (heard from far off, so the player knows one is coming and from where) and comes for them. Their own
 * fights do the rest. Checked every two seconds, only round players in that dimension; nothing without MineTorio.
 */
public final class DreadHunt {
    /** MineTorio's biter dimension. */
    public static final ResourceKey<Level> BITER_DIMENSION = ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath("minetorio", "biter_dimension"));
    public static final TagKey<EntityType<?>> HUNTERS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath("exile_legends", "hunters"));
    private static final int CHECK_TICKS = 40;
    /** Seconds each player has been in the biter dimension this trip. */
    private static final Map<UUID, Long> INSIDE = new HashMap<>();

    private DreadHunt() {
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CHECK_TICKS != 7) return;
        ServerLevel level = event.getServer().getLevel(BITER_DIMENSION);
        if (level == null || level.players().isEmpty()) {
            INSIDE.clear();
            return;
        }
        Map<UUID, Long> still = new HashMap<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            long seconds = INSIDE.getOrDefault(p.getUUID(), 0L) + CHECK_TICKS / 20;
            still.put(p.getUUID(), seconds);
            hunt(level, p, Dread.huntRange(seconds, p.isCrouching()));
        }
        INSIDE.clear();
        INSIDE.putAll(still); // a trip ends when the player leaves: the next one starts with the grace again
    }

    private static void hunt(ServerLevel level, ServerPlayer p, double range) {
        if (range <= 0) return;
        for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(range, 48, range),
                m -> m.isAlive() && m.getTarget() == null && m.getType().is(HUNTERS))) {
            double dx = m.getX() - p.getX(), dz = m.getZ() - p.getZ();
            if (dx * dx + dz * dz > range * range) continue;
            m.setTarget(p);
            // Heard far off and low: the hunt has begun, from that way.
            level.playSound(null, m.blockPosition(), Eruptions.chitter(), SoundSource.HOSTILE, 8F, 0.35F);
        }
    }

    public static void onStopping(ServerStoppingEvent event) {
        INSIDE.clear();
    }
}
