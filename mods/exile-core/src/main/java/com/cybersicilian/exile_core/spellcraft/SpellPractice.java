package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.spellcraft.SpellStudy.*;
import com.cybersicilian.exile.rules.spellcraft.SpellStudy;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.common.util.FakePlayer;

/** One survival award door for spell adapters. Persistent firsts use the existing player ledger.
 * Never give machine XP for polling, generating, taking damage, or casting unattended. */
public final class SpellPractice {
    private SpellPractice(){}
    public static boolean player(ServerPlayer player){
        return player!=null && !(player instanceof FakePlayer) && player.isAlive() && !player.isRemoved()
                && !player.isCreative() && !player.isSpectator() && player.getServer()!=null
                && player.getServer().isSameThread() && player.getServer().getPlayerList().getPlayer(player.getUUID())==player;
    }
    public static boolean opponent(ServerPlayer player,LivingEntity entity){
        if(!(entity instanceof Mob mob) || !(entity instanceof Enemy) || mob.isNoAi()
                || mob.isAlliedTo(player) || !mob.isAlive() || mob.isInvulnerable())return false;
        String id=BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath();
        return !id.contains("dummy") && !id.contains("target_dummy") && !id.contains("mannequin");
    }
    public static boolean ally(ServerPlayer player,LivingEntity who){
        return who.isAlive() && !(who instanceof FakePlayer) && !who.isInvulnerable()
                && (who instanceof ServerPlayer || player.isAlliedTo(who)
                || who instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOwnedBy(player));
    }
    public static Attempt attempt(ServerPlayer player){
        var card=DeckRuntime.active(player);
        return card==null?new Attempt():card.attempt();
    }
    private static void pay(ServerPlayer player,Award award){
        var skill=award.track()==Track.ARCANA?Skill.ARCANA:Skill.CHANNELING;
        if(!award.unique()){ExileXp.award(player,skill,award.amount());return;}
        String key="spell/v1/"+award.first();
        var data=ExileXp.of(player);
        if(data.progress().seen(key) || !com.cybersicilian.exile_core.body.Needs.off(player)
                && data.calories().empty())return;
        // awardFirst normally multiplies the first payment by five. These are final base totals.
        ExileXp.awardFirst(player,skill,award.amount()/SkillRules.FIRST_MULTIPLIER,key);
    }
    public static void finish(ServerPlayer player,Attempt attempt,Evidence event){
        if(player(player))for(var reward:attempt.resolve(event))pay(player,reward);
    }
    /** A deliberate owner read of a tested installation, never its passive output tick. */
    public static void inspect(ServerPlayer player,UUID owner,Collection<Work> completed){
        if(!player(player) || !player.getUUID().equals(owner))return;
        for(var work:completed)pay(player,SpellStudy.commission(work));
    }
}
