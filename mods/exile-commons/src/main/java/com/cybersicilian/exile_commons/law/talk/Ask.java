package com.cybersicilian.exile_commons.law.talk;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownTopics;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * One moment of talk about the law: the player (by character id, as the law names them), the townsperson, their town.
 *
 * @param me the player's character id ({@link Characters#id})
 */
record Ask(ServerPlayer player, ServerLevel level, TownspersonEntity entity, SettlementData.Town town, Townsperson person,
           UUID me) {
    /** The talk with {@code e}, when they live in a town. */
    static Optional<Ask> of(ServerPlayer player, TownspersonEntity e) {
        ServerLevel level = player.serverLevel();
        return TownTopics.speaker(level, e).map(s -> new Ask(player, level, e, s.town(), s.person(), Characters.id(player)));
    }

    UUID townId() { return town.settlement.id; }

    /** How they feel about the player, -100 to 100. */
    int regard() { return person.relationship(me); }

    /** Moves their feeling for the player by {@code delta}, kept within -100 to 100. */
    void regard(int delta) {
        person.relationships.put(me, Relationship.clamp(regard() + delta));
    }

    /** What the player holds in the main hand (empty for nothing). */
    ItemStack held() { return player.getMainHandItem(); }

    /** The player's level in {@code skill} (0 when the skill isn't loaded). */
    int level(String skill) {
        return Skill.byId(skill).map(s -> ExileSkills.level(player, s)).orElse(0);
    }

    double bonus(String stat) { return ExileSkills.bonus(player, stat); }

    boolean perk(String node) { return ExileSkills.has(player, node); }

    /** The town ledger has changed. */
    void dirty() { SettlementData.get(level.getServer()).setDirty(); }

    static Component line(String key, Object... args) { return Component.translatable(key, args); }

    /** An amount as bead icons for a button, largest first, at most the four a button draws. */
    static List<ItemStack> coins(long copper) {
        List<ItemStack> all = Purse.asCoins(copper);
        return List.copyOf(all.subList(0, Math.min(all.size(), ICONS)));
    }

    /** Icons a talk button draws ({@code Talk.MAX_ICONS}). */
    static final int ICONS = 4;
}
