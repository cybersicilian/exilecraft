package com.cybersicilian.exile_portals.client;

import com.cybersicilian.exile_portals.ExilePortals;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.BufferUploader;
import java.nio.FloatBuffer;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

/**
 * One flat-coloured quad drawn with a raw GL program, so no shader pack can swap its program (Iris replaces vanilla's
 * core shaders while it renders the level). Writes the window's stencil, clears inside it and seals its depth.
 */
final class Quad {
    private static int program = -1, vao, vbo, mvpLoc, colorLoc;

    private Quad() {
    }

    private static int compile(int type, String src) {
        int s = GL20.glCreateShader(type);
        GL20.glShaderSource(s, src);
        GL20.glCompileShader(s);
        if (GL20.glGetShaderi(s, GL20.GL_COMPILE_STATUS) == 0) {
            ExilePortals.LOG.error("exile_portals: shader: {}", GL20.glGetShaderInfoLog(s));
        }
        return s;
    }

    private static void init() {
        int vs = compile(GL20.GL_VERTEX_SHADER, "#version 150\nuniform mat4 mvp; in vec3 pos; void main() { gl_Position = mvp * vec4(pos, 1.0); }");
        int fs = compile(GL20.GL_FRAGMENT_SHADER, "#version 150\nuniform vec4 color; out vec4 outColor; void main() { outColor = color; }");
        program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        GL20.glBindAttribLocation(program, 0, "pos");
        GL20.glLinkProgram(program);
        mvpLoc = GL20.glGetUniformLocation(program, "mvp");
        colorLoc = GL20.glGetUniformLocation(program, "color");
        vao = GL30.glGenVertexArrays();
        vbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, 18 * 4, GL15.GL_DYNAMIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 12, 0);
        GL30.glBindVertexArray(0);
    }

    /**
     * Draws a quad whose four corners (12 camera-relative floats, in order round the edge) are in {@code c}. Culling
     * is the caller's to disable.
     */
    static void draw(Matrix4f mvp, float[] c, float r, float g, float b, float a) {
        if (program < 0) init();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer v = stack.floats(c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], c[8],
                    c[0], c[1], c[2], c[6], c[7], c[8], c[9], c[10], c[11]);
            GlStateManager._glUseProgram(program);
            GL20.glUniformMatrix4fv(mvpLoc, false, mvp.get(stack.mallocFloat(16)));
            GL20.glUniform4f(colorLoc, r, g, b, a);
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            GL15.glBufferSubData(GL15.GL_ARRAY_BUFFER, 0, v);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
            GL30.glBindVertexArray(0);
            GlStateManager._glUseProgram(0);
        }
        BufferUploader.invalidate();
    }
}
