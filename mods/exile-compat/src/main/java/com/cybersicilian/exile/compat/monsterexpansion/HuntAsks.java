package com.cybersicilian.exile.compat.monsterexpansion;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_core.ask.Asks;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.saksolm.monsterexpansion.quest.Quest;
import net.saksolm.monsterexpansion.quest.QuestManager;
import net.saksolm.monsterexpansion.quest.SlayQuest;

/**
 * Monster Expansion's hunts on Exile Core's quest tracker (#2711): the hunt a player is on is one row, the quarry's
 * egg as its icon with how many are left to slay, the hunt's name as who asked, no days (a hunt runs on its own
 * clock). Monster Expansion's own HUD stays on the left as the live card (ticks, faints, the party's health).
 */
public final class HuntAsks {
    /** What one head of a hunt counts as worth, in copper, for its stars (#2726). */
    static final long HEAD_WORTH = 10;

    private HuntAsks() {}

    public static void install() {
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity giver) {
                return List.of();
            }

            @Override
            public Collection<Asks.Held> held(ServerPlayer player) {
                Quest q = QuestManager.getQuestForPlayer(player.getUUID());
                return q == null || !q.isActive() ? List.of() : List.of(row(player, q));
            }
        });
    }

    static Asks.Held row(ServerPlayer player, Quest q) {
        EntityType<?> type = quarry(player, q);
        int left = q instanceof SlayQuest s && !s.getAllTargetUuids().isEmpty() ? s.getAllTargetUuids().size() : 1;
        String want = type == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        UUID target = q.getTargetUuid();
        String id = "monsterexpansion:" + (target != null ? target : Integer.toHexString(System.identityHashCode(q)));
        // rated in stars like every ask (#2726): heads at a notional bounty each, never a rush
        int stars = com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(
                Ask.Kind.HUNT, 0, (long) left * HEAD_WORTH, Integer.MAX_VALUE), com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT);
        Ask ask = new Ask(Ask.Kind.HUNT, id, null, null, want, left, 0, Long.MAX_VALUE, stars);
        SpawnEggItem egg = type == null ? null : SpawnEggItem.byId(type);
        ItemStack icon = new ItemStack(egg != null ? egg : Items.IRON_SWORD, Math.max(1, left));
        return new Asks.Held(ask, Component.literal(q.getDisplayName()),
                Component.translatableWithFallback("exile_compat.tracker.hunt", "Hunt"), icon, false);
    }

    /** The kind being hunted: the quest's first named kind, else its living target's, else unknown. */
    private static EntityType<?> quarry(ServerPlayer player, Quest q) {
        if (q instanceof SlayQuest s && !s.getTargetTypes().isEmpty()) return s.getTargetTypes().get(0);
        UUID target = q.getTargetUuid();
        if (target == null) return null;
        Entity e = player.serverLevel().getEntity(target);
        return e == null ? null : e.getType();
    }
}
