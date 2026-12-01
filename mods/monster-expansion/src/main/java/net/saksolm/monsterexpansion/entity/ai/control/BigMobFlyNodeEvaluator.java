package net.saksolm.monsterexpansion.entity.ai.control;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.FlyNodeEvaluator;

public class BigMobFlyNodeEvaluator extends FlyNodeEvaluator {
   public void setEntitySize(float width, float height) {
      this.entityWidth = Mth.floor(width + 1.0F);
      this.entityHeight = Mth.floor(height + 1.0F);
      this.entityDepth = Mth.floor(width + 1.0F);
   }

   public PathType getPathTypeOfMob(PathfindingContext context, int x, int y, int z, Mob mob) {
      PathType type = super.getPathTypeOfMob(context, x, y, z, mob);
      if (type != PathType.OPEN && type == PathType.WALKABLE) {
      }

      return type;
   }
}
