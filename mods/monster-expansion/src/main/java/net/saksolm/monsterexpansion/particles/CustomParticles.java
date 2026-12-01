package net.saksolm.monsterexpansion.particles;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;

public class CustomParticles {
   public static void addParticle(Level level, ParticleOptions options, boolean force, double x, double y, double z, double xd, double yd, double zd) {
      if (Minecraft.getInstance().particleEngine.createParticle(options, x, y, z, xd, yd, zd) instanceof IForcedParticle forcedParticle && force) {
         forcedParticle.setForceRender(true);
      }
   }
}
