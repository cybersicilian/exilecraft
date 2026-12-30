package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.net.PrivateGlow;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AmbushGameTest {
    private AmbushGameTest() {}

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void wakeOnFootfallRatherThanPresence(GameTestHelper h) {
        var p = MockPlayers.join(h,"light_sleep");
        var at = h.absolutePos(new BlockPos(1,1,2));
        var l = h.getLevel();
        try {
            MockPlayers.trained(p,at,Skill.named("getting_ambushed"),99,WeatherAndSensePerks.ONE_EYE_OPEN);
            var walker = h.spawn(EntityType.ZOMBIE,new BlockPos(4,1,2));
            walker.setNoAi(true);
            p.startSleeping(at);
            var step = new VanillaGameEvent(l,GameEvent.STEP,walker.position(),GameEvent.Context.of(walker));
            AmbushSense.step(new VanillaGameEvent(l,GameEvent.EAT,walker.position(),GameEvent.Context.of(walker)));
            AmbushSense.step(new VanillaGameEvent(l,GameEvent.STEP,walker.position().add(10,0,0),GameEvent.Context.of(walker)));
            walker.setSilent(true);
            AmbushSense.step(step);
            h.assertTrue(p.isSleeping(),"motionless, distant and silent mobs must not wake a sleeper");
            walker.setSilent(false);
            AmbushSense.step(step);
            h.assertTrue(!p.isSleeping(),"a nearby hostile step must wake the sleeper");
        } finally {
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(template = "room7", batch = "perk_verbs")
    public static void onlyAnOpenCornerRevealsAnEnemy(GameTestHelper h) {
        var p = MockPlayers.join(h,"corner_scout");
        var outsider = MockPlayers.join(h,"bystander");
        try {
            var feet = h.absolutePos(new BlockPos(2,1,2));
            var enemy = h.spawn(EntityType.ZOMBIE,new BlockPos(4,1,3));
            enemy.setNoAi(true);
            var l = p.serverLevel();
            p.moveTo(Vec3.atBottomCenterOf(feet));
            p.setYRot(0);
            p.setShiftKeyDown(true);
            var wall = BlockPos.containing(p.getEyePosition()).east();
            l.setBlockAndUpdate(wall,Blocks.STONE.defaultBlockState());
            l.setBlockAndUpdate(wall.south(),Blocks.STONE.defaultBlockState());
            AmbushSense.peek(p);
            h.assertTrue(!PrivateGlow.lit(p).contains(enemy.getId()),"no sight through solid walls");
            l.removeBlock(wall.south(),false);
            AmbushSense.peek(p);
            h.assertTrue(PrivateGlow.lit(p).contains(enemy.getId()) && !enemy.hasEffect(MobEffects.GLOWING),
                    "a private glimpse around the end of the wall");
            AmbushSense.warn(p,enemy,600);
            h.assertTrue(!PrivateGlow.lit(outsider).contains(enemy.getId()) && !enemy.hasEffect(MobEffects.GLOWING),
                    "a bystander is not in the party");
            PrivateGlow.leaveBody(p);
            h.assertTrue(!PrivateGlow.lit(p).contains(enemy.getId()),"the next body must not inherit the glimpse");
        } finally {
            MockPlayers.leave(outsider);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
