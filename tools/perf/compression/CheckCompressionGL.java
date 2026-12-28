package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;

/** Optional, isolated context. Uses the pinned vanilla ticker without Sodium visibility mixins. */
public final class CheckCompressionGL {
    public static void main(String[] args) throws Exception {
        glfwInitHint(GLFW_COCOA_MENUBAR,GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("No GLFW");
        long window=0;
        try {
            glfwWindowHint(GLFW_VISIBLE,GLFW_FALSE);
            glfwWindowHint(GLFW_FOCUSED,GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR,4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR,1);
            glfwWindowHint(GLFW_OPENGL_PROFILE,GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT,GLFW_TRUE);
            window=glfwCreateWindow(64,64,"Compression check",0,0);
            if(window==0) throw new IllegalStateException("No context");
            glfwMakeContextCurrent(window);
            var caps=GL.createCapabilities();
            RenderSystem.initRenderThread();
            System.out.println("GL "+glGetString(GL_VERSION)+" BPTC="+(caps.OpenGL42 || caps.GL_ARB_texture_compression_bptc));
            CheckStrips.gl=true;
            CheckStrips.main(args);
        } finally {
            if(window!=0) glfwDestroyWindow(window);
            glfwTerminate();
        }
    }

    static void compare(CompactSprites.AuditedStrip sprite,SpriteContents control,int depth) throws Exception {
        int a=TextureUtil.generateTextureId(), b=TextureUtil.generateTextureId();
        try {
            TextureUtil.prepareImage(a,depth,64,64);
            control.uploadFirstFrame(0,0);
            TextureUtil.prepareImage(b,depth,64,64);
            sprite.uploadFirstFrame(0,0);
            try (var ref=control.createTicker(); var ticker=StripTicker.prepare(sprite)) {
                assert ticker!=null;
                var f=StripTicker.class.getDeclaredField("delegate");
                f.setAccessible(true);
                SpriteTicker actual=(SpriteTicker)f.get(ticker);
                int reads=0;
                for (int step=1;step<=512;step++) {
                    com.mojang.blaze3d.platform.GlStateManager._bindTexture(a);
                    ref.tickAndUpload(0,0);
                    com.mojang.blaze3d.platform.GlStateManager._bindTexture(b);
                    actual.tickAndUpload(0,0);
                    ticker.advance();
                    if (step<=17 || step>=503 || step%37==0) {
                        for (int i=0;i<=depth;i++) {
                            int side=64>>i;
                            try (var left=new NativeImage(side,side,false); var right=new NativeImage(side,side,false)) {
                                com.mojang.blaze3d.platform.GlStateManager._bindTexture(a);
                                left.downloadTexture(i,false);
                                com.mojang.blaze3d.platform.GlStateManager._bindTexture(b);
                                right.downloadTexture(i,false);
                                for(int y=0;y<side;y++) for(int x=0;x<side;x++)
                                    assert left.getPixelRGBA(x,y)==right.getPixelRGBA(x,y) : step+"/"+i;
                                reads++;
                            }
                        }
                    }
                }
                assert glGetError()==GL_NO_ERROR;
                System.out.println("PASS "+sprite.name()+" 512 ticks, matching GL readback pairs="+reads);
            }
        } finally {
            TextureUtil.releaseTextureId(a);
            TextureUtil.releaseTextureId(b);
        }
    }

    static void checkCard(ResourceLocation id,NativeImage pixels) {
        int texture=TextureUtil.generateTextureId();
        try {
            var available=GL.getCapabilities();
            if (!available.OpenGL42 && !available.GL_ARB_texture_compression_bptc) {
                // No resource read or GL allocation allowed here.
                assert !StandaloneBc7.upload(null,id,texture,pixels,false,false);
                assert glGetError()==GL_NO_ERROR;
                return;
            }
            var pack=InstalledAssets.pack("mod/exile_frontier");
            var rm=(net.minecraft.server.packs.resources.ResourceManager)java.lang.reflect.Proxy.newProxyInstance(
                    CheckCompressionGL.class.getClassLoader(),new Class[]{net.minecraft.server.packs.resources.ResourceManager.class},
                    (proxy,m,a)->id.equals(a[0])?java.util.Optional.of(new net.minecraft.server.packs.resources.Resource(pack,
                            ()->{throw new AssertionError();})):java.util.Optional.empty());
            boolean kept=StandaloneBc7.upload(rm,id,texture,pixels,false,false);
            assert glGetError()==GL_NO_ERROR;
            System.out.println(id+" BC7 accepted="+kept);
        } finally { TextureUtil.releaseTextureId(texture); }
    }
}
