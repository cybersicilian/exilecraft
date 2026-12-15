package net.saksolm.monsterexpansion.event;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.Event;
import net.saksolm.monsterexpansion.entity.custom.AbstractLargeMonster;
import net.saksolm.monsterexpansion.entity.custom.LargeMonsterPartEntity;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;

public class MonsterPreDamageEvent extends Event {
   private final AbstractLargeMonster monster;
   private final LargeMonsterPartEntity<?> part;
   private final LivingEntity attacker;
   private final DamageSource source;
   private final DamageTypes.WeaponType weaponType;
   private final DamageTypes.ElementType elementType;
   private float rawAmount;
   private float elementalDamage;
   /** What the struck parts take toward breaking, over what the body takes (added for the pack, #3459). */
   private float partScale = 1.0F;

   public MonsterPreDamageEvent(
      AbstractLargeMonster monster,
      LargeMonsterPartEntity<?> part,
      LivingEntity attacker,
      DamageSource source,
      float rawAmount,
      float elementalDamage,
      DamageTypes.WeaponType weaponType,
      DamageTypes.ElementType elementType
   ) {
      this.monster = monster;
      this.part = part;
      this.attacker = attacker;
      this.source = source;
      this.rawAmount = rawAmount;
      this.elementalDamage = elementalDamage;
      this.weaponType = weaponType;
      this.elementType = elementType;
   }

   public AbstractLargeMonster getMonster() {
      return this.monster;
   }

   public LargeMonsterPartEntity<?> getPart() {
      return this.part;
   }

   public LivingEntity getAttacker() {
      return this.attacker;
   }

   public DamageSource getSource() {
      return this.source;
   }

   public DamageTypes.WeaponType getWeaponType() {
      return this.weaponType;
   }

   public DamageTypes.ElementType getElementType() {
      return this.elementType;
   }

   public float getRawAmount() {
      return this.rawAmount;
   }

   public void setRawAmount(float rawAmount) {
      this.rawAmount = rawAmount;
   }

   public float getElementalDamage() {
      return this.elementalDamage;
   }

   public void setElementalDamage(float elementalDamage) {
      this.elementalDamage = elementalDamage;
   }

   /** How much harder the blow strikes the parts it lands on than the body: 1 unless a listener raises it. */
   public float getPartScale() {
      return this.partScale;
   }

   public void setPartScale(float partScale) {
      this.partScale = Math.max(0.0F, partScale);
   }
}
