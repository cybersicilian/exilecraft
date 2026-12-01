package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;

public class BigMobFlyNodeEvaluator extends FlyNodeEvaluator {
   public void setEntitySize(float width, float height) {
      this.entityWidth = Mth.floor(width + 1.0F);
      this.entityHeight = Mth.floor(height + 1.0F);
      this.entityDepth = Mth.floor(width + 1.0F);
   }

   public BlockPathTypes getBlockPathType(BlockGetter level, int x, int y, int z, Mob mob) {
      BlockPathTypes type = super.getBlockPathType(level, x, y, z, mob);
      if (type != BlockPathTypes.OPEN && type == BlockPathTypes.WALKABLE) {
      }

      return type;
   }
}
