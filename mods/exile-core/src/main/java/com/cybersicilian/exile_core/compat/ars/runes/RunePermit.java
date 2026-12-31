package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.spellcraft.*;
import com.cybersicilian.exile_core.compat.ars.*;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.hollingsworth.arsnouveau.api.spell.Spell;
import com.hollingsworth.arsnouveau.common.spell.validation.GlyphKnownValidator;
import com.hollingsworth.arsnouveau.setup.registry.CapabilityRegistry;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;

final class RunePermit {
    private RunePermit(){}
    static boolean plot(Spell spell){
        return spell!=null && RuneAccess.PLOT.equals(spell.unsafeList().stream()
                .map(g->g.getRegistryName().toString()).toList());
    }
    static boolean trained(ServerPlayer player,Spell spell){
        if(player==null || player instanceof FakePlayer || !player.mayBuild() || player.isSpectator())return false;
        int tier=1;
        for(var word:spell.recipe()){
            if(!word.isEnabled())return false;
            tier=Math.max(tier,word.getConfigTier().value);
        }
        if(player.isCreative())return true;
        var data=CapabilityRegistry.getPlayerDataCap(player);
        boolean known=data!=null && new GlyphKnownValidator(data).validate(new ArrayList<>(spell.unsafeList())).isEmpty();
        int school=ArsSpellcraft.schools(spell).stream().mapToInt(School::openAct).max().orElse(0);
        return RuneAccess.allows(ArsCards.circle(spell),tier,school,new RuneAccess.Training(Acts.of(player),
                ExileSkills.level(player,Skill.ARCANA),ExileSkills.level(player,Skill.CHANNELING),known,false));
    }
}
