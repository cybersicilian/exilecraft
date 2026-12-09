package com.cybersicilian.exile_core.pickpocket;

import com.cybersicilian.exile.rules.hints.HintBook;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules;
import com.cybersicilian.exile.rules.pickpocket.PickpocketRules.Mark;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.hints.HintTable;
import com.cybersicilian.exile_core.lockpick.LockItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The thief's first-steps hints (docs/crime/thief.md), written into the Ledger's Diary once each
 * ({@code exile/hints/thief.json}). Three triggers of Exile Core's own:
 * <ul>
 *   <li>{@value #BEHIND} (subject: the mark's entity type): sneaking with an empty hand behind a townsperson, close
 *       enough to lift; polled twice a second while a player sneaks empty-handed and still has the hint to see.</li>
 *   <li>{@value #LOCKED} (subject {@code town} or {@code player}): a lock refused them ({@code lockpick/LockEvents}).</li>
 *   <li>{@value #LOCKPICK} (no subject): a lockpick in their inventory, however it came (made, picked up, a kit);
 *       polled every two seconds until seen.</li>
 * </ul>
 */
public final class ThiefHints {
    public static final String BEHIND = "exile_core:behind_mark", LOCKED = "exile_core:locked",
            LOCKPICK = "exile_core:lockpick";

    private ThiefHints() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(ThiefHints::tick);
    }

    /** A lock kept {@code p} out: a player's ({@code playerLock}) or one a pick may open; its card stands by the lock. */
    public static void locked(ServerPlayer p, boolean playerLock, net.minecraft.core.BlockPos at) {
        if (wants(p, LOCKED)) ExileHints.fire(p, LOCKED, playerLock ? "player" : "town",
                com.cybersicilian.exile_core.hints.HintTip.Where.of(p.serverLevel().getBlockState(at), at));
    }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0 || p.isSpectator()) return;
        if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty() && wants(p, BEHIND)) behindMark(p);
        if (p.tickCount % 40 == 0 && wants(p, LOCKPICK) && p.getInventory().contains(LockItems::isPick)) {
            ItemStack pick = p.getInventory().items.stream().filter(LockItems::isPick).findFirst().orElse(ItemStack.EMPTY);
            ExileHints.fire(p, LOCKPICK, null, com.cybersicilian.exile_core.hints.HintTip.Where.of(pick));
        }
    }

    /** Fires {@link #BEHIND} when a townsperson within reach would open their pockets to {@code p}. */
    private static void behindMark(ServerPlayer p) {
        for (LivingEntity v : p.serverLevel().getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(PickpocketRules.REACH), v -> v.isAlive() && v.getType().is(Pickpocket.TOWNSFOLK))) {
            if (Pickpocket.inReach(p, v, Mark.TOWNSFOLK)) {
                ExileHints.fire(p, BEHIND, BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).toString(),
                        com.cybersicilian.exile_core.hints.HintTip.Where.of(v));
                return;
            }
        }
    }

    /** Whether a hint on {@code trigger} is still waiting for {@code p}: the poll's cheap gate. */
    private static boolean wants(ServerPlayer p, String trigger) {
        if (!ExileHints.enabled()) return false;
        HintBook book = HintTable.INSTANCE.book();
        return book.listens(trigger) && !book.fired(trigger, p.getData(ExileHints.SEEN).ids(), m -> true).isEmpty();
    }
}
