package net.saksolm.monsterexpansion.util;

import net.minecraft.client.Minecraft;
import net.saksolm.monsterexpansion.screen.GuidebookScreen;

public class ClientAccess {
   public static void openGuidebook() {
      Minecraft.getInstance().setScreen(new GuidebookScreen());
   }
}
