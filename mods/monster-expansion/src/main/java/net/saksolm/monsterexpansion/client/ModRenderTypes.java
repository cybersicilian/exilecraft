package net.saksolm.monsterexpansion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.function.Supplier;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.RenderStateShard.ShaderStateShard;
import net.minecraft.client.renderer.RenderStateShard.TextureStateShard;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

public class ModRenderTypes extends RenderType {
   private static final ShaderStateShard DISTORTION_ENTITY_SHADER = new ShaderStateShard(() -> DistortionShader.ENTITY_INSTANCE);
   private static final ShaderStateShard REFRACTION_ENTITY_SHADER = new ShaderStateShard(() -> DistortionShader.ENTITY_REFRACTION_INSTANCE) {
      public void setupRenderState() {
         super.setupRenderState();
         int sceneId = DistortionFboManager.getSceneTextureId();
         if (sceneId != -1) {
            RenderSystem.setShaderTexture(3, sceneId);
         }
      }
   };
   public static final ParticleRenderType DISTORTION_PARTICLE = new ParticleRenderType() {
      public void begin(BufferBuilder bufferBuilder, TextureManager textureManager) {
         RenderSystem.depthMask(false);
         RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
         RenderSystem.enableBlend();
         RenderSystem.blendFunc(770, 771);
         RenderSystem.setShader(() -> DistortionShader.PARTICLE_INSTANCE);
         bufferBuilder.begin(Mode.QUADS, DefaultVertexFormat.PARTICLE);
      }

      public void end(Tesselator tesselator) {
         tesselator.end();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableBlend();
         RenderSystem.depthMask(true);
      }

      @Override
      public String toString() {
         return "DISTORTION_PARTICLE";
      }
   };
   public static final ParticleRenderType REFRACTION_PARTICLE = new ParticleRenderType() {
      public void begin(BufferBuilder bufferBuilder, TextureManager textureManager) {
         RenderSystem.depthMask(false);
         RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
         RenderSystem.enableBlend();
         RenderSystem.blendFunc(770, 771);
         RenderSystem.setShader(() -> DistortionShader.PARTICLE_REFRACTION_INSTANCE);
         int sceneId = DistortionFboManager.getSceneWithEntitiesTextureId();
         if (sceneId != -1) {
            RenderSystem.setShaderTexture(1, sceneId);
         }

         bufferBuilder.begin(Mode.QUADS, DefaultVertexFormat.PARTICLE);
      }

      public void end(Tesselator tesselator) {
         tesselator.end();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableBlend();
         RenderSystem.depthMask(true);
      }

      @Override
      public String toString() {
         return "REFRACTION_PARTICLE";
      }
   };
   public static final ParticleRenderType ADDITIVE_TRANSLUCENT = new ParticleRenderType() {
      public void begin(BufferBuilder bufferBuilder, TextureManager textureManager) {
         RenderSystem.depthMask(false);
         RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
         RenderSystem.enableBlend();
         RenderSystem.blendFunc(770, 1);
         bufferBuilder.begin(Mode.QUADS, DefaultVertexFormat.PARTICLE);
      }

      public void end(Tesselator tesselator) {
         tesselator.end();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableBlend();
         RenderSystem.depthMask(true);
      }

      @Override
      public String toString() {
         return "ADDITIVE_TRANSLUCENT";
      }
   };
   public static final ParticleRenderType TRANSLUCENT_NO_DEPTH_MASK = new ParticleRenderType() {
      public void begin(BufferBuilder bufferBuilder, TextureManager textureManager) {
         RenderSystem.depthMask(false);
         RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
         RenderSystem.enableBlend();
         RenderSystem.blendFunc(770, 771);
         bufferBuilder.begin(Mode.QUADS, DefaultVertexFormat.PARTICLE);
      }

      public void end(Tesselator tesselator) {
         tesselator.end();
         RenderSystem.depthMask(true);
      }

      @Override
      public String toString() {
         return "TRANSLUCENT_NO_DEPTH_MASK";
      }
   };

   public ModRenderTypes(
      String pName,
      VertexFormat pFormat,
      Mode pMode,
      int pBufferSize,
      boolean pAffectsCrumbling,
      boolean pSortOnUpload,
      Runnable pSetupState,
      Runnable pClearState
   ) {
      super(pName, pFormat, pMode, pBufferSize, pAffectsCrumbling, pSortOnUpload, pSetupState, pClearState);
   }

   public static RenderType additiveGlow() {
      return create(
         "additive_glow",
         DefaultVertexFormat.POSITION_COLOR,
         Mode.QUADS,
         256,
         false,
         false,
         CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(ADDITIVE_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setLightmapState(NO_LIGHTMAP)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
      );
   }

   public static RenderType additiveGlowTriangles() {
      return create(
         "additive_glow_triangles",
         DefaultVertexFormat.POSITION_COLOR,
         Mode.TRIANGLES,
         2048,
         false,
         false,
         CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(ADDITIVE_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setLightmapState(NO_LIGHTMAP)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
      );
   }

   public static RenderType solidBolt() {
      return create(
         "solid_bolt",
         DefaultVertexFormat.POSITION_COLOR,
         Mode.QUADS,
         256,
         false,
         false,
         CompositeState.builder()
            .setShaderState(POSITION_COLOR_SHADER)
            .setTransparencyState(NO_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setLightmapState(NO_LIGHTMAP)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
      );
   }

   public static RenderType smashedGround() {
      return create(
         "smashed_ground_decal",
         DefaultVertexFormat.BLOCK,
         Mode.QUADS,
         256,
         false,
         true,
         CompositeState.builder()
            .setShaderState(RENDERTYPE_TRANSLUCENT_SHADER)
            .setTextureState(new TextureStateShard(InventoryMenu.BLOCK_ATLAS, false, true))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setDepthTestState(LEQUAL_DEPTH_TEST)
            .setCullState(NO_CULL)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setWriteMaskState(COLOR_WRITE)
            .setLayeringState(POLYGON_OFFSET_LAYERING)
            .createCompositeState(true)
      );
   }

   public static RenderType getGlowingTranslucent(ResourceLocation location) {
      return create(
         "glowing_translucent",
         DefaultVertexFormat.NEW_ENTITY,
         Mode.QUADS,
         256,
         true,
         true,
         CompositeState.builder()
            .setShaderState(RENDERTYPE_EYES_SHADER)
            .setTextureState(new TextureStateShard(location, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setLightmapState(NO_LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(true)
      );
   }

   public static RenderType getRefraction(ResourceLocation texture) {
      return create(
         "entity_refraction",
         DefaultVertexFormat.NEW_ENTITY,
         Mode.QUADS,
         256,
         false,
         true,
         CompositeState.builder()
            .setShaderState(REFRACTION_ENTITY_SHADER)
            .setTextureState(new TextureStateShard(texture, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
      );
   }

   public static RenderType getDistortion(ResourceLocation texture) {
      return create(
         "distortion_entity",
         DefaultVertexFormat.NEW_ENTITY,
         Mode.QUADS,
         256,
         false,
         true,
         CompositeState.builder()
            .setShaderState(DISTORTION_ENTITY_SHADER)
            .setTextureState(new TextureStateShard(texture, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setLightmapState(LIGHTMAP)
            .setOverlayState(OVERLAY)
            .setWriteMaskState(COLOR_WRITE)
            .createCompositeState(false)
      );
   }

   public static RenderType getColoredEntityGlow(ResourceLocation texture) {
      return create(
         "colored_entity_glow",
         DefaultVertexFormat.NEW_ENTITY,
         Mode.QUADS,
         256,
         false,
         true,
         CompositeState.builder()
            .setShaderState(RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
            .setTextureState(new TextureStateShard(texture, false, false))
            .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
            .setCullState(NO_CULL)
            .setWriteMaskState(COLOR_WRITE)
            .setOverlayState(OVERLAY)
            .createCompositeState(true)
      );
   }
}
