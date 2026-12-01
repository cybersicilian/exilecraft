package net.saksolm.monsterexpansion.entity.custom;

public interface IFlyingMonster {
   boolean isAerial();

   boolean isFlying();

   boolean isHovering();

   void enableFly();

   void disableFly();
}
