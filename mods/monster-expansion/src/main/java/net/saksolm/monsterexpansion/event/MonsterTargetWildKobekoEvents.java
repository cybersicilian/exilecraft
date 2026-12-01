package net.saksolm.monsterexpansion.event;

import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.saksolm.monsterexpansion.entity.custom.KobekoEntity;

@EventBusSubscriber(
   modid = "monsterexpansion"
)
public class MonsterTargetWildKobekoEvents {
   @SubscribeEvent
   public static void onEntityJoinWorld(EntityJoinLevelEvent event) {
      if (!event.getLevel().isClientSide()) {
         if (event.getEntity() instanceof Monster monster) {
            if (monster instanceof Creeper) {
               return;
            }

            monster.targetSelector
               .addGoal(
                  3,
                  new NearestAttackableTargetGoal(
                     monster, KobekoEntity.class, 10, true, false, target -> target instanceof KobekoEntity kobeko ? !kobeko.isTame() : false
                  )
               );
         }
      }
   }
}
