package com.cybersicilian.exile_legends.family;

import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The world side of {@link ChildOrders} (#3357): sneak-use a grown child of yours with an empty hand and they follow
 * you; again and they stay; again and they go back to their own life. The orders are Exile Command's
 * ({@link ChildCommand}), so without Command a child takes none. What a child was told is saved on them; who is
 * following is re-read when they load.
 */
public final class ChildFollow {
    /** The child's {@link ChildOrders.Mode}, saved on the townsperson. */
    static final String MODE = "exile_legends.child_order";
    /** The player (account, to find them in the world) the child follows or stays for. */
    static final String PARENT = "exile_legends.child_parent";
    /** Ticks between a follower's looks for their parent. */
    private static final int BEAT = 20;
    /** Following children (entity id) and the player each follows. */
    private static final Map<UUID, UUID> FOLLOWING = new ConcurrentHashMap<>();

    private ChildFollow() {}

    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide() || e.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(e.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return;
        if (!(e.getTarget() instanceof PathfinderMob child) || !ChildCommand.loaded()) return;
        MinecraftServer server = player.getServer();
        Optional<Towns.Found> found = server == null ? Optional.empty() : Towns.find(server, child.getUUID());
        if (found.isEmpty()) return;
        Settlement s = found.get().town().settlement;
        Optional<String> no = ChildOrders.refuses(Characters.id(player), child.getUUID(), FamilyData.get(server).tree,
                found.get().person().isChild(s.day));
        if (no.filter("not_yours"::equals).isPresent()) return;   // not theirs: the use is someone else's to take
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        ChildOrders.Mode next = no.isPresent() ? null : ChildOrders.Mode.of(child.getPersistentData().getString(MODE)).next();
        if (next != null) order(child, player.getUUID(), next);
        Cue.say(child, Component.translatable("exile_legends.family.child." + (next == null ? no.get() : next.key())));
    }

    /** Gives the child {@code mode} from {@code parent} (a player's account id). */
    static void order(PathfinderMob child, UUID parent, ChildOrders.Mode mode) {
        CompoundTag d = child.getPersistentData();
        FOLLOWING.remove(child.getUUID());
        if (mode == ChildOrders.Mode.FREE) {
            d.remove(MODE);
            d.remove(PARENT);
            ChildCommand.free(child);
            return;
        }
        d.putString(MODE, mode.key());
        d.putUUID(PARENT, parent);
        if (mode == ChildOrders.Mode.STAY) {
            ChildCommand.hold(child, parent);
            return;
        }
        FOLLOWING.put(child.getUUID(), parent);
        Optional.ofNullable(child.getServer()).map(sv -> sv.getPlayerList().getPlayer(parent))
                .ifPresent(p -> ChildCommand.walkTo(child, p.blockPosition(), parent));
    }

    /** A following child loaded back into the world follows again. */
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof PathfinderMob m)) return;
        CompoundTag d = m.getPersistentData();
        if (ChildOrders.Mode.of(d.getString(MODE)) == ChildOrders.Mode.FOLLOW && d.hasUUID(PARENT)) {
            FOLLOWING.put(m.getUUID(), d.getUUID(PARENT));
        }
    }

    public static void onServerTick(ServerTickEvent.Post e) {
        MinecraftServer server = e.getServer();
        if (FOLLOWING.isEmpty() || server.getTickCount() % BEAT != 0 || !ChildCommand.loaded()) return;
        for (Map.Entry<UUID, UUID> f : FOLLOWING.entrySet()) {
            PathfinderMob child = find(server, f.getKey());
            if (child == null) continue;   // not loaded: picked up again when they are
            UUID parent = f.getValue();
            if (!child.isAlive() || !ChildCommand.stillTheirs(child, parent)) {
                // Dead, or a commander at a post took them over: the following ends.
                FOLLOWING.remove(f.getKey());
                child.getPersistentData().remove(MODE);
                child.getPersistentData().remove(PARENT);
                continue;
            }
            ServerPlayer p = server.getPlayerList().getPlayer(parent);
            if (p == null) continue;   // logged off: the last order stands (they hold where it ended)
            boolean same = p.level() == child.level();
            ChildOrders.Step step = ChildOrders.step(same ? Math.sqrt(p.distanceToSqr(child)) : Double.MAX_VALUE, same);
            if (step == ChildOrders.Step.CATCH_UP) ChildCommand.walkTo(child, p.blockPosition(), parent);
        }
    }

    public static void onStopping(ServerStoppingEvent e) {
        FOLLOWING.clear();
    }

    private static PathfinderMob find(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity found = level.getEntity(id);
            if (found instanceof PathfinderMob m) return m;
        }
        return null;
    }
}
