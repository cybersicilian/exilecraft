package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Channeling's {@code spell_damage} on a spell hit (#744): an Ars Nouveau spell from a Channeling 99 caster lands half
 * again as hard as a novice's, and counts as no weapon class. Needs Ars Nouveau, so it checks only with
 * {@code -PwithMagic}; without it there is no spell damage type to hit with and it passes empty.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpellBonusGameTest {
    private static final ResourceKey<DamageType> ARS_SPELL = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("ars_nouveau", "spell"));

    private SpellBonusGameTest() {}

    @GameTest(template = "empty")
    public static void channelingStrengthensSpellHits(GameTestHelper helper) {
        Holder<DamageType> spell = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolder(ARS_SPELL).orElse(null);
        if (spell == null) { helper.succeed(); return; }
        ServerPlayer caster = MockPlayers.join(helper, "spell_bonus");
        try {
            Zombie target = helper.spawn(EntityType.ZOMBIE, 1, 2, 1);
            float novice = incoming(target, new DamageSource(spell, caster), 10);
            ExileXp.of(caster).progress().addXp(Skill.CHANNELING, XpCurve.xpForLevel(99));
            float master = incoming(target, new DamageSource(spell, caster), 10);
            double want = 1 + ExileSkills.bonus(caster, "channeling.spell_damage");
            if (want <= 1 || Math.abs(master / novice - want) > 0.01) {
                helper.fail("spell hit at 99 is x" + master / novice + ", want x" + want);
                return;
            }
            helper.succeed();
        } finally {
            MockPlayers.leave(caster);
        }
    }

    private static float incoming(LivingEntity target, DamageSource source, float amount) {
        return NeoForge.EVENT_BUS.post(new LivingIncomingDamageEvent(target,
                new DamageContainer(source, amount))).getAmount();
    }
}
