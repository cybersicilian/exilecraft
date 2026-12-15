package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.economy.BeadDrops;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_core.combat.PartyScaling;
import com.cybersicilian.exile_core.event.MobBudgets;
import com.cybersicilian.exile_core.event.MobLevels;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * Every hostile mob drops beads when a player kills it (Ian, 2026-12-14: "every mob should have a bead reward like
 * terraria's coin rewards", #3487): the pack's mobs and every other mod's alike, from this one hook, so no mob's loot
 * table carries its money. What a kill pays is {@link BeadDrops}: a common mob's worth at the mob's level
 * ({@link MobLevels}, level 1 for a creature no band names), times its role's share ({@link MobBudgets}; a mob with
 * no role is sized by its own health), times an elite's, strayed by a spread, from the table in
 * {@code data/<ns>/exile/bead_drops/*.json} ({@link BeadDropTable}). The amount drops as the fewest beads
 * ({@link CoinLoot#emit}), so a late bruiser drops a sapphire bead where an early grub drops a few garnets.
 *
 * <p>Hostile is what the game calls an {@link Enemy}, plus {@code #exile_commons:pays_beads} for a dangerous creature
 * some mod wrote as an animal.
 *
 * <p>Not paid here: a boss ({@code #c:bosses}) or any creature in {@code #exile_commons:pays_own_beads}, whose own
 * loot table names its fixed beads (Ian, 2026-12-13); and a death no player dealt, or one a machine's fake player
 * dealt, so a farm mints no money (design bible; rule 5, no mob farm in a box).
 */
public final class CoinDrops {
    /** Creatures whose own loot table pays their beads: bosses, the hunt's monsters. The hook leaves them alone. */
    public static final TagKey<EntityType<?>> PAYS_OWN_BEADS = TagKey.create(Registries.ENTITY_TYPE, ExileCommons.id("pays_own_beads"));

    /** Creatures that are no {@link Enemy} in code but pay as hostile mobs do (empty until one is found). */
    public static final TagKey<EntityType<?>> PAYS_BEADS = TagKey.create(Registries.ENTITY_TYPE, ExileCommons.id("pays_beads"));

    private CoinDrops() {
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity mob = event.getEntity();
        if (mob.level().isClientSide) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (!BeadDrops.pays(mob instanceof Enemy || mob.getType().is(PAYS_BEADS), paysItsOwn(mob.getType()), killer instanceof Player, killer instanceof FakePlayer)) {
            return;
        }
        long garnets = roll(mob, mob.getRandom().nextDouble());
        CoinLoot.emit(garnets, stack -> event.getDrops().add(new ItemEntity(mob.level(), mob.getX(), mob.getY(), mob.getZ(), stack)));
    }

    /** A boss, or any creature whose own table names its beads. */
    public static boolean paysItsOwn(EntityType<?> type) {
        return type.is(Tags.EntityTypes.BOSSES) || type.is(PAYS_OWN_BEADS);
    }

    /** What this mob's death pays in garnets at a point of the spread ({@code unit} in [0, 1)). */
    public static long roll(LivingEntity mob, double unit) {
        int level = MobLevels.levelOf(mob).orElse(1);
        String role = MobBudgets.INSTANCE.roleOf(mob.getType()).orElse(null);
        AttributeInstance health = mob.getAttribute(Attributes.MAX_HEALTH);
        boolean elite = mob instanceof Mob m && PartyScaling.isElite(m);
        return BeadDrops.roll(BeadDropTable.table(), level, role, health == null ? 0 : health.getBaseValue(), elite, unit);
    }
}
