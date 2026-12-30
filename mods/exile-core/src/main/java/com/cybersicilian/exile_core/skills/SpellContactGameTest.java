package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpellContactGameTest {
    private SpellContactGameTest() {}

    @GameTest(template="room7",batch="perk_verbs")
    public static void onlyTheTargetHearsAnUnseenCast(GameTestHelper h) {
        var p=MockPlayers.join(h,"unseen_target");
        var other=MockPlayers.join(h,"other_target");
        try {
            var at=new BlockPos(2,1,2);
            for (var who:java.util.List.of(p,other))
                MockPlayers.trained(who,h.absolutePos(at),Skill.named("spellshock"),99,"spellshock.hackles");
            var evoker=h.spawn(EntityType.EVOKER,at.south(3));
            evoker.setInvisible(true);
            evoker.setTarget(p);
            SpellContact.casting(evoker);
            h.assertTrue(PerkAction.active(p,"hackles") && !PerkAction.active(other,"hackles"),
                    "An unseen targeted cast warns only the intended character");
        } finally { MockPlayers.leave(p); MockPlayers.leave(other); }
        h.succeed();
    }

    @GameTest(template="room7",batch="perk_verbs")
    public static void onlyMagicDrainsIntoTheGround(GameTestHelper h) {
        var p=MockPlayers.join(h,"ground_spell");
        try {
            var at=new BlockPos(2,1,2);
            h.setBlock(at.below(),Blocks.STONE);
            MockPlayers.trained(p,h.absolutePos(at),Skill.named("spellshock"),99,
                    "spellshock.ground_out",AffinityPerks.HOLD_THE_THOUGHT,"spellshock.dead_air");
            p.setOnGround(true);
            var curse=h.spawn(EntityType.SHULKER_BULLET,at.south(2));
            p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,80));
            h.assertTrue(SpellContact.lingering(p)==null,"Ordinary weakness cannot be drained");
            p.addEffect(new MobEffectInstance(MobEffects.LEVITATION,80),curse);
            p.setOnGround(false);
            h.assertTrue(SpellContact.lingering(p)==null,"Cannot ground in midair");
            p.setOnGround(true);
            h.assertTrue(SpellContact.ground(new PerkAction(p)) && !p.hasEffect(MobEffects.LEVITATION)
                    && p.hasEffect(MobEffects.WEAKNESS),"Remove only the curse");
            h.assertTrue(!SpellContact.holds(p,p.damageSources().generic()),"A mundane hit still tests concentration");
            h.assertTrue(SpellContact.holds(p,p.damageSources().magic()),"A spell cannot interrupt");
            h.assertTrue(!SpellContact.sheltered(p),"Dead Air does not prevent the first hit");
            p.hurt(p.damageSources().magic(),3);
            h.assertTrue(SpellContact.sheltered(p),"A landed spell opens Dead Air");
        } finally { MockPlayers.leave(p); }
        h.succeed();
    }
}
