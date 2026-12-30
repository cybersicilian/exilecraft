package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise real grants and a body boundary on disposable players without writing a sleeper file. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TraitIsolationGameTest {
    private TraitIsolationGameTest() {}

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void townStandingCancelsBeforeKinLimits(GameTestHelper h) {
        var plain = MockPlayers.join(h,"stand_plain");
        var silver = MockPlayers.join(h,"stand_silver");
        MockPlayers.check(h,List.of(plain,silver),() -> {
            for (var p : List.of(plain,silver)) p.getData(Characters.DATA).species = "kobold";
            ExileXp.of(silver).progress().restoreFeat("silver_tongue");
            Characters.reapply(plain);
            Characters.reapply(silver);
            if (standing(plain)!=-20 || standing(silver)!=-10) return "Kin or half-kin limit changed";
            for (var p : List.of(plain,silver)) {
                p.getData(Characters.DATA).flaws.add("notorious");
                Characters.reapply(p);
            }
            if (standing(plain)!=-40 || standing(silver)!=-20) return "Opposed standing did not return to baseline";
            if (!Characters.has(silver,"silver_tongue") || !Characters.has(silver,"notorious"))
                return "Cancelling standing removed another verb";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void aFatalFallLocksTheSleeperUntilLastStandEnds(GameTestHelper h) {
        var p = CreatureFeatVerbsGameTest.player(h,"stand_fall",new BlockPos(2,1,2),"last_stand");
        var foe = h.spawn(EntityType.ZOMBIE,new BlockPos(3,1,2));
        MockPlayers.check(h,List.of(p),() -> {
            var verbs = new BoonVerbs();
            var forced = new LivingDeathEvent(p,p.damageSources().source(DamageTypes.GENERIC_KILL));
            if (RescuePolicy.available(forced,p)) return "An expired stand could spend a second rescue";
            var fatal = new LivingDeathEvent(p,p.damageSources().fall());
            verbs.onDying(fatal);
            if (!fatal.isCanceled() || !SleeperSwap.refusal(p).orElse("").equals("last_stand"))
                return "A fall without a recent attacker allowed a sleeper swap";
            var saved = BoonVerbs.kept(p).copy();
            p.getPersistentData().remove(Player.PERSISTED_NBT_TAG);
            boolean leaked = BoonVerbs.pendingStand(p);
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG,saved);
            if (leaked || !BoonVerbs.pendingStand(p)) return "Stand did not follow its own saved body";
            var kill = new LivingDeathEvent(foe,p.damageSources().playerAttack(p));
            kill.setCanceled(true);
            verbs.onKill(kill);
            if (!BoonVerbs.pendingStand(p)) return "Cancelled kill paid a stand";
            kill.setCanceled(false);
            verbs.onKill(kill);
            if (BoonVerbs.pendingStand(p) || p.getHealth()!=BoonVerbs.STAND_LEFT)
                return "A completed kill did not resolve the stand";
            var again = new LivingDeathEvent(p,p.damageSources().fall());
            verbs.onDying(again);
            return again.isCanceled() ? "Stand was granted twice in a day" : null;
        });
    }

    private static int standing(ServerPlayer p) {
        return Characters.regard(p.server,Characters.id(p),Species.TOWNSFOLK);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core", batch = "perk_verbs")
    public static void aSecondSleeperInheritsNoStrainOrReachPenalty(GameTestHelper h) {
        var p = MockPlayers.join(h,"swap_traits");
        BlockPos table = new BlockPos(2,1,1);
        h.setBlock(table,Blocks.CRAFTING_TABLE);
        MockPlayers.check(h,List.of(p),() -> {
            var data = p.getData(Characters.DATA);
            data.flaws.add("switch_jitters");
            Characters.reapply(p);
            var where = h.absolutePos(table);
            double base = p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
            var hit = new BlockHitResult(where.getCenter(),Direction.UP,where,false);
            new FlawEvents().touch(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,where,hit));
            double shorter = p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
            if (shorter>=base) return "Switch Jitters failed to reduce reach";
            StrikeVerbs.spend(p,"flaw_strain",240);
            StrikeVerbs.extend(p,"flaw_strain",60);
            long end = StrikeVerbs.until(p,"flaw_strain");
            if (end != p.level().getGameTime()+240) return "Short event overwrote a longer strain";
            var old = Characters.id(p);
            var saved = BoonVerbs.kept(p).copy();
            CharacterVerbs.clearTransient(p);
            p.getPersistentData().remove(Player.PERSISTED_NBT_TAG);
            data.id = UUID.randomUUID();
            data.flaws.clear();
            Characters.reapply(p);
            FlawEvents.restore(p);
            String error = null;
            if (FlawEvents.strained(p) || p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE)!=base
                    || !StrikeVerbs.ready(p,"switch_jitters")) error = "The next sleeper inherited the penalty";
            data.id = old;
            data.flaws.add("switch_jitters");
            p.getPersistentData().put(Player.PERSISTED_NBT_TAG,saved);
            Characters.reapply(p);
            FlawEvents.restore(p);
            if (StrikeVerbs.until(p,"flaw_strain")!=end || p.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE)!=shorter)
                return "The returning sleeper lost the real remaining penalty";
            return error;
        });
    }
}
