package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RescuePolicyGameTest {
    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "rescue_trial")
    public static void relicAndLifeDoNotSpendTogether(GameTestHelper h) {
        var p = MockPlayers.join(h, "relic_tester");
        MockPlayers.check(h, List.of(p), () -> {
            var rules = p.serverLevel().getGameRules();
            var one = rules.getRule(RescuePolicy.SINGLE);
            var relic = rules.getRule(RescuePolicy.RELIC);
            boolean oldOne = one.get(), oldRelic = relic.get();
            try {
                var damage = p.damageSources().generic();
                var totem = new ItemStack(Items.TOTEM_OF_UNDYING);
                one.set(false, p.getServer());
                relic.set(false, p.getServer());
                if (NeoForge.EVENT_BUS.post(new LivingUseTotemEvent(p, damage, totem, InteractionHand.OFF_HAND))
                        .isCanceled()) return "baseline totem unexpectedly disabled";
                relic.set(true, p.getServer());
                if (!NeoForge.EVENT_BUS.post(new LivingUseTotemEvent(p, damage, totem, InteractionHand.OFF_HAND))
                        .isCanceled()) return "relic mode did not veto the rescue";
                one.set(true, p.getServer());
                relic.set(false, p.getServer());
                if (!NeoForge.EVENT_BUS.post(new LivingUseTotemEvent(p, damage, totem, InteractionHand.MAIN_HAND))
                        .isCanceled() || totem.getCount() != 1) return "single rescue must leave a held relic intact";
                var data = p.getData(Characters.DATA);
                data.verbs = Set.of(CharacterVerbs.NINE_LIVES);
                var verbs = new BodyVerbs();
                var first = new LivingDeathEvent(p, damage);
                verbs.onDeath(first);
                var second = new LivingDeathEvent(p, damage);
                verbs.onDeath(second);
                if (!first.isCanceled() || second.isCanceled() || data.livesSpent != 1
                        || RescuePolicy.available(second, p)) return "expected one life spent and no further charges";
                var copy = new CharacterData();
                copy.deserializeNBT(p.registryAccess(), data.serializeNBT(p.registryAccess()));
                if (copy.rescue.until() != data.rescue.until() || copy.livesSpent != 1) return "save lost rescue state";
                data.rescue.restore(p.level().getGameTime());
                if (!RescuePolicy.available(second, p)) return "rescue did not rearm after quiet time";
                return null;
            } finally {
                one.set(oldOne, p.getServer());
                relic.set(oldRelic, p.getServer());
            }
        });
    }
}
