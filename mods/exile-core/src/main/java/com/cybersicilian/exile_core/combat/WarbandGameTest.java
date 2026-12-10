package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.SkillActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The warband and its Summoning pay on a real server (#1050): a hostile a player's clay soldier kills pays the owner
 * ({@code exile_core:minion_kill}), an unowned soldier's kill pays nobody, the cap refuses one soldier more, and
 * Modular Golems' golems are minions an owner can claim. Clay Soldiers is reached by id, with its owner set the way
 * its save does ({@code Owner}), so Core needs no build dependency on it; each test passes as skipped without the mod.
 * Run them alone with {@code EXILE_GAMETEST_BATCHES=warband} (their batches all start with it) and {@code -PwithWarband},
 * which puts the mods in the dev run.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WarbandGameTest {
    private static final String SOLDIER = "clay:soldier/red";
    private static final String GOLEM = "modulargolems:metal_golem";
    private static final TagKey<EntityType<?>> MINIONS =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "minions"));

    private WarbandGameTest() {}

    /** A soldier at {@code rel} owned by {@code owner} (none when null), added to the level; null when it was refused. */
    @Nullable
    private static Entity soldier(GameTestHelper h, @Nullable UUID owner, BlockPos rel) {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", SOLDIER);
        if (owner != null) tag.putUUID("Owner", owner);
        Entity e = EntityType.loadEntityRecursive(tag, h.getLevel(), x -> {
            x.moveTo(h.absoluteVec(rel.getCenter()));
            return x;
        });
        if (e == null) throw new IllegalStateException("no entity " + SOLDIER);
        return h.getLevel().addFreshEntity(e) ? e : null;
    }

    private static double summoning(ServerPlayer p) {
        return ExileXp.of(p).xp(Skill.SUMMONING) + ExileXp.of(p).xpCarry().carried(Skill.SUMMONING);
    }

    /** A zombie struck dead by {@code killer}. */
    private static void killedBy(GameTestHelper h, Entity killer) {
        Zombie zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(3, 2, 1));
        zombie.hurt(h.getLevel().damageSources().mobAttack((LivingEntity) killer), 1000F);
    }

    @GameTest(template = "empty", batch = "warband_kill")
    public static void ownedSoldiersKillPaysSummoning(GameTestHelper h) {
        if (!ModList.get().isLoaded("clay")) { h.succeed(); return; }
        ServerPlayer p = MockPlayers.join(h, "warlord");
        try {
            Entity mine = soldier(h, p.getUUID(), new BlockPos(1, 2, 1));
            h.assertTrue(mine != null, "the first soldier joins");
            h.assertTrue(SkillActs.minionOwner(mine) == p, "an owned soldier is its owner's minion");
            double before = summoning(p);
            killedBy(h, mine);
            h.assertTrue(summoning(p) > before, "a hostile the soldier kills pays its owner Summoning");

            Entity stray = soldier(h, null, new BlockPos(2, 2, 1));
            h.assertTrue(stray != null && SkillActs.minionOwner(stray) == null, "an unowned soldier is nobody's");
            double after = summoning(p);
            killedBy(h, stray);
            h.assertTrue(summoning(p) == after, "an unowned soldier's kill pays nobody");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "empty", batch = "warband_cap")
    public static void capRefusesOneSoldierMore(GameTestHelper h) {
        if (!ModList.get().isLoaded("clay")) { h.succeed(); return; }
        ServerPlayer p = MockPlayers.join(h, "warband-cap");
        try {
            p.moveTo(h.absoluteVec(new BlockPos(1, 2, 1).getCenter()));
            int cap = Warband.cap(ExileSkills.level(p, Skill.SUMMONING));
            for (int i = 0; i < cap; i++) {
                h.assertTrue(soldier(h, p.getUUID(), new BlockPos(1 + i % 3, 2, 1 + i / 3)) != null,
                        "soldier " + (i + 1) + " of " + cap + " joins");
            }
            h.assertTrue(Warband.fielded(p) == cap, "the warband counts " + cap + ", got " + Warband.fielded(p));
            h.assertTrue(soldier(h, p.getUUID(), new BlockPos(2, 2, 2)) == null, "one past the cap is refused");
            h.assertTrue(soldier(h, null, new BlockPos(3, 2, 3)) != null, "an unowned soldier is nobody's to cap");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    /** The golems' half of minion_kill (#629) holds only if a golem is in the tag and can name an owner. */
    @GameTest(template = "empty", batch = "warband_golems")
    public static void golemsAreOwnableMinions(GameTestHelper h) {
        if (!ModList.get().isLoaded("modulargolems")) { h.succeed(); return; }
        EntityType<?> type = EntityType.byString(GOLEM).orElse(null);
        h.assertTrue(type != null, GOLEM + " is registered");
        h.assertTrue(type.is(MINIONS), GOLEM + " is in #exile_core:minions");
        Entity golem = type.create(h.getLevel());
        h.assertTrue(golem instanceof OwnableEntity, GOLEM + " is an OwnableEntity, so its kills can pay an owner");
        h.succeed();
    }
}
