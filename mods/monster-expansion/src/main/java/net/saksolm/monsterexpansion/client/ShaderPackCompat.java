package net.saksolm.monsterexpansion.client;

import java.lang.reflect.Method;
import net.saksolm.monsterexpansion.MonsterExpansion;

public final class ShaderPackCompat {
   private static Method isShaderPackInUseMethod;
   private static Object irisApiInstance;
   private static boolean unavailable = false;

   private ShaderPackCompat() {
   }

   public static boolean isShaderPackActive() {
      if (unavailable) {
         return false;
      } else {
         try {
            if (irisApiInstance == null) {
               Class<?> irisApiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
               irisApiInstance = irisApiClass.getMethod("getInstance").invoke(null);
               isShaderPackInUseMethod = irisApiClass.getMethod("isShaderPackInUse");
            }

            return (Boolean)isShaderPackInUseMethod.invoke(irisApiInstance);
         } catch (ClassNotFoundException var1) {
            unavailable = true;
            return false;
         } catch (Exception var2) {
            MonsterExpansion.LOGGER.warn("Iris/Oculus IrisApi reflection failed; assuming no shader pack is active.", var2);
            unavailable = true;
            return false;
         }
      }
   }
}
