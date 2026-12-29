import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.joml.Matrix4f;

import static org.lwjgl.opengl.GL32C.*;

/** Draw with the installed particle fragment shader and deterministic vertex inputs. */
final class CheckParticle {
    private static String source(String path) {
        try (var in = CheckParticle.class.getResourceAsStream("/assets/" + path)) {
            if (in == null) throw new AssertionError(path);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void attach(int program, int type, String src) {
        int shader = glCreateShader(type);
        glShaderSource(shader, src);
        glCompileShader(shader);
        assert glGetShaderi(shader, GL_COMPILE_STATUS) != 0 : glGetShaderInfoLog(shader);
        glAttachShader(program, shader);
        glDeleteShader(shader);
    }

    static void draw(RenderTarget main, int depthTexture, float depth) {
        String fog = source("minecraft/shaders/include/fog.glsl").replace("#version 150", "");
        String math = source("lodestone/shaders/include/common_math.glsl").replace("#moj_import <fog.glsl>", fog);
        String fragment = source("lodestone/shaders/core/particle/lodestone_particle.fsh")
                .replace("#moj_import <lodestone:common_math.glsl>", math);
        int program = glCreateProgram();
        attach(program, GL_VERTEX_SHADER, """
                #version 150
                out float vertexDistance;
                out vec4 vertexColor;
                out vec2 texCoord0;
                out vec4 viewSpacePos;
                void main() {
                    vec2 uv = vec2(gl_VertexID == 1 ? 2.0 : 0.0, gl_VertexID == 2 ? 2.0 : 0.0);
                    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
                    vertexDistance = 0.0;
                    vertexColor = vec4(1.0);
                    texCoord0 = uv;
                    viewSpacePos = vec4(0.0, 0.0, 0.75, 1.0);
                }
                """);
        attach(program, GL_FRAGMENT_SHADER, fragment);
        glLinkProgram(program);
        assert glGetProgrami(program, GL_LINK_STATUS) != 0 : glGetProgramInfoLog(program);
        var output = new TextureTarget(main.width, main.height, false, true);
        output.bindWrite(true);
        int vao = glGenVertexArrays();
        glBindVertexArray(vao);
        glUseProgram(program);
        glUniform1i(glGetUniformLocation(program,"Sampler0"),0);
        glUniform1i(glGetUniformLocation(program,"SceneDepthBuffer"),1);
        glUniform1f(glGetUniformLocation(program,"DepthFade"),1.25f);
        glUniform4f(glGetUniformLocation(program,"ColorModulator"),1,1,1,1);
        glUniform1f(glGetUniformLocation(program,"FogStart"),1);
        glUniform1f(glGetUniformLocation(program,"FogEnd"),2);
        glUniform2f(glGetUniformLocation(program,"ScreenSize"),main.width,main.height);
        glUniformMatrix4fv(glGetUniformLocation(program,"InvProjMat"),false,new Matrix4f().get(new float[16]));
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D,main.getColorTextureId());
        glActiveTexture(GL_TEXTURE1);
        glBindTexture(GL_TEXTURE_2D,depthTexture);
        glDrawArrays(GL_TRIANGLES,0,3);
        float[] pixel = new float[4];
        glReadPixels(main.width-1,main.height-1,1,1,GL_RGBA,GL_FLOAT,pixel);
        float alpha = (.75f - (depth * 2 - 1)) / 1.25f;
        assert Math.abs(pixel[0]-.25f)<.005 && Math.abs(pixel[1]-.5f)<.005 && Math.abs(pixel[2]-.75f)<.005;
        assert Math.abs(pixel[3]-alpha)<.005 : pixel[3];
        glBindTexture(GL_TEXTURE_2D,0);
        glActiveTexture(GL_TEXTURE0);
        glBindTexture(GL_TEXTURE_2D,0);
        glUseProgram(0);
        glDeleteProgram(program);
        glDeleteVertexArrays(vao);
        output.destroyBuffers();
        assert glGetError() == GL_NO_ERROR;
        System.out.println("PASS particle depth=" + depth + " alpha=" + pixel[3]);
    }
}
