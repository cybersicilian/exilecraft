package net.saksolm.monsterexpansion.particles.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class StunTrailParticle extends TextureSheetParticle {
   protected StunTrailParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteSet, float roll, float oRoll) {
      super(level, x, y, z, 0.0, 0.0, 0.0);
      this.lifetime = 10;
      this.quadSize = 0.12F;
      this.setSpriteFromAge(spriteSet);
      this.rCol = 1.0F;
      this.gCol = 1.0F;
      this.bCol = 0.8F;
      this.hasPhysics = false;
      this.roll = roll;
      this.oRoll = oRoll;
   }

   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ >= this.lifetime) {
         this.remove();
      } else {
         this.quadSize *= 0.85F;
         this.alpha *= 0.9F;
      }
   }

   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }
}
