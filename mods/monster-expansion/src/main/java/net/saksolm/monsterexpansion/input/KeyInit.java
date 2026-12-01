package net.saksolm.monsterexpansion.input;

import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

public class KeyInit {
   public static final String CATEGORY = "key.categories.monsterexpansion";
   public static final KeyMapping ROLL_KEY = new KeyMapping(
      "key.monsterexpansion.roll", KeyConflictContext.IN_GAME, Type.KEYSYM, 88, "key.categories.monsterexpansion"
   );
   public static final KeyMapping ARBORIX_JUMP_KEY = new KeyMapping(
      "key.monsterexpansion.arborix_jump", KeyConflictContext.IN_GAME, Type.KEYSYM, 88, "key.categories.monsterexpansion"
   );
   public static final KeyMapping ARBORIX_CALL_KEY = new KeyMapping(
      "key.monsterexpansion.arborix_call_key", KeyConflictContext.IN_GAME, Type.KEYSYM, 67, "key.categories.monsterexpansion"
   );
   public static final KeyMapping WEAPON_ACTION_KEY = new KeyMapping(
      "key.monsterexpansion.weapon_action", KeyConflictContext.IN_GAME, Type.MOUSE, 0, "key.categories.monsterexpansion"
   );
}
