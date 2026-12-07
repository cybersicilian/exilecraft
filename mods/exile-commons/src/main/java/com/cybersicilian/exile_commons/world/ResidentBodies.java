package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A specialist whose body in the world is another mod's mob instead of a {@link TownspersonEntity}: a faction's envoy
 * is a real Deep One (Exile Legends, #1281). A content mod registers a {@link Maker}; when a pending specialist spawns,
 * the first maker that answers supplies the body, which takes the person's UUID, so the ledger, the town's shop
 * ({@link TownShop}, keyed by that UUID) and its death ({@code DailyTick.onDeath}) all find it as they find a
 * townsperson. The body is marked with {@link #BODY} (its town's id), kept from despawning, held to the town's ground,
 * and opens its shop when a player uses it ({@link BodyMerchant}). Everything else a {@link TownspersonEntity} does
 * (talk, beds, verbs, migration) is skipped for it: it lives as its own mod made it.
 */
public final class ResidentBodies {
    /** Persistent-data key on a body: the id of the town it lives in. */
    public static final String BODY = "exile_commons.body";

    /** Makes the body for a specialist, or null when the specialist isn't one this maker knows. */
    @FunctionalInterface
    public interface Maker {
        @Nullable Mob make(ServerLevel level, SettlementData.Town town, Townsperson person);
    }

    private static final List<Maker> MAKERS = new java.util.concurrent.CopyOnWriteArrayList<>();

    private ResidentBodies() {
    }

    public static void register(Maker maker) {
        MAKERS.add(Objects.requireNonNull(maker));
    }

    public static void init(IEventBus game) {
        game.addListener(EventPriority.LOW, ResidentBodies::onInteract); // a faction's gift (NORMAL) goes first
        game.addListener(ResidentBodies::onJoin);
    }

    /**
     * Spawns the body a maker supplies for a pending specialist at the town's centre: empty when no maker answers
     * (a {@link TownspersonEntity} is made instead), else whether the level took it (refused: tried again next time).
     */
    public static Optional<Boolean> spawn(ServerLevel level, SettlementData.Town town, Townsperson person) {
        if (person.specialist == null) return Optional.empty();
        Mob body = null;
        for (Maker m : MAKERS) if ((body = m.make(level, town, person)) != null) break;
        if (body == null) return Optional.empty();
        ResourceLocation id = ResourceLocation.tryParse(person.specialist);
        ResidentDefinition def = id == null ? null : ResidentDefinitions.get(id);
        if (def != null) body.setCustomName(Component.literal(def.name()));
        body.getPersistentData().putUUID(BODY, town.settlement.id);
        body.setPersistenceRequired();
        body.setUUID(person.id);
        body.moveTo(town.center.getX() + 0.5, town.center.getY(), town.center.getZ() + 0.5, 0, 0);
        home(body, town);
        return Optional.of(level.addFreshEntity(body));
    }

    /** Whether {@code mob} is a specialist's body (not a {@link TownspersonEntity}). */
    public static boolean isBody(Mob mob) {
        return mob.getPersistentData().hasUUID(BODY);
    }

    /** Using a body opens its shop straight away (it has no talk box); a closed shop or a refusal says so instead. */
    static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob body) || !isBody(body) || event.getHand() != InteractionHand.MAIN_HAND
                || !(event.getEntity() instanceof ServerPlayer player) || !(body.level() instanceof ServerLevel level)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (TownShop.shunned(player)) {
            Cue.no(player, body, Why.TURNED);   // grimy and sick (#909)
            return;
        }
        if (!BodyMerchant.open(level, body, player)) {
            Cue.no(player, body, Why.TIME);
            Cue.say(body, Component.translatable("exile_commons.body.shop_closed"));
        }
    }

    /** A body loaded again keeps to its town's ground (a mob's home restriction isn't saved). */
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof Mob body) || !isBody(body) || !(event.getLevel() instanceof ServerLevel level)) return;
        CompoundTag data = body.getPersistentData();
        UUID town = data.getUUID(BODY);
        SettlementData.get(level.getServer()).town(town).ifPresent(t -> home(body, t));
    }

    private static void home(Mob body, SettlementData.Town town) {
        if (body instanceof PathfinderMob p) p.restrictTo(town.center, TownGround.RADIUS / 2);
    }
}
