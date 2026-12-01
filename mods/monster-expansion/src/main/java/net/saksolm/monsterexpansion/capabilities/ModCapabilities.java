package net.saksolm.monsterexpansion.capabilities;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

public class ModCapabilities {
   public static final Capability<IMonsterWeapon> WEAPON_DATA = CapabilityManager.get(new CapabilityToken<IMonsterWeapon>() {
   });
   public static final Capability<IMonsterArmor> ARMOR_DATA = CapabilityManager.get(new CapabilityToken<IMonsterArmor>() {
   });
   public static final Capability<IRoll> ROLL_DATA = CapabilityManager.get(new CapabilityToken<IRoll>() {
   });
   public static final Capability<IPlayerStun> PLAYER_STUN = CapabilityManager.get(new CapabilityToken<IPlayerStun>() {
   });
   public static final Capability<IActionAnimator> ACTION_ANIMATOR = CapabilityManager.get(new CapabilityToken<IActionAnimator>() {
   });
   public static final Capability<IWeaponActionState> WEAPON_ACTION_STATE = CapabilityManager.get(new CapabilityToken<IWeaponActionState>() {
   });
   public static final Capability<IPlayerQuestData> PLAYER_QUEST_DATA = CapabilityManager.get(new CapabilityToken<IPlayerQuestData>() {
   });
}
