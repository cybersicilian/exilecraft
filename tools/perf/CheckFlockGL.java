package com.cybersicilian.exile_wilderness.client.migrants;

import java.nio.ByteBuffer;
import java.util.HashSet;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Optional isolated driver test. Never run inside a game. Needs a working window system. */
public final class CheckFlockGL {
    public static void main(String[] args) {
        glfwInitHint(GLFW_COCOA_MENUBAR, GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("GLFW unavailable");
        long window = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 1);
            glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            window = glfwCreateWindow(256,256,"Flock check",0,0);
            if (window == 0) throw new IllegalStateException("No 4.1 core context");
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
            com.cybersicilian.exile_wilderness.client.gpu.CheckWorldTimings.run();
            System.out.println(glGetString(GL_RENDERER) + " " + glGetString(GL_VERSION));
            System.out.println("GPU counter bits timestamp=" + glGetQueryi(GL_TIMESTAMP, GL_QUERY_COUNTER_BITS)
                    + " elapsed=" + glGetQueryi(GL_TIME_ELAPSED, GL_QUERY_COUNTER_BITS));
            glViewport(0,0,256,256);
            int vao = glGenVertexArrays(), buffer = glGenBuffers();
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER,buffer);
            var batch = new BirdBatch();
            var view = new Matrix4f().rotateX(.65f);
            var projection = new Matrix4f().scaling(.55f,.55f,.3f);
            var pixels = ByteBuffer.allocateDirect(256*256*4);
            float[] tint = {1,1,1,1};
            for (int visit = 0; visit < 2; visit++) {
                var hashes = new HashSet<Integer>();
                try (var renderer = new FlockRenderer()) {
                    for (int i = 0; i < 80; i++) {
                        glClear(GL_COLOR_BUFFER_BIT);
                        batch.clear();
                        float beat = i % 2 == 0 ? .55f : -.55f;
                        batch.add(-.4f,0,0,.8f,.6f,beat,255);
                        batch.add(.45f,.14f,0,.6f,.8f,-beat,200);
                        if (!renderer.draw(batch,view,projection,tint)) throw new AssertionError("unexpected busy ring");
                        assert glGetInteger(GL_VERTEX_ARRAY_BINDING)==vao;
                        assert glGetInteger(GL_ARRAY_BUFFER_BINDING)==buffer;
                        assert glGetInteger(GL_CURRENT_PROGRAM)==0;
                        // Validation readback only. Production never reads the image back.
                        glReadPixels(0,0,256,256,GL_RGBA,GL_UNSIGNED_BYTE,pixels);
                        int ink = 0;
                        for (int k=0; k<pixels.capacity(); k+=4) if (pixels.get(k)!=0) ink++;
                        assert ink>300 : ink;
                        hashes.add(pixels.hashCode());
                        int error = glGetError();
                        if (error!=GL_NO_ERROR) throw new AssertionError("GL error "+error);
                    }
                }
                assert hashes.size()==2 : hashes.size();
                assert glGetError()==GL_NO_ERROR;
            }
            glDeleteVertexArrays(vao);
            glDeleteBuffers(buffer);
            System.out.println("160 instanced draws, two distinct poses per visit, bindings and teardown OK");
        } finally {
            if (window!=0) glfwDestroyWindow(window);
            glfwTerminate();
        }
    }
}
