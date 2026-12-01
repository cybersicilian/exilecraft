package net.saksolm.monsterexpansion.entity.custom;

public interface IMonsterAbilities<T extends Enum<T> & IMonsterAbilities<T>> {
   int getOrdinal();

   String name();

   T getNone();
}
