package com.cybersicilian.exile_wilderness.client.migrants;

import com.cybersicilian.exile_wilderness.client.gpu.DrawStats;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import static org.lwjgl.opengl.GL33C.*;

/** A resident mesh and three independent instance buffers. Never wait for a previous frame. */
final class FlockRenderer implements AutoCloseable {
    private static final String VERTEX = """
            #version 330 core
            layout(location=0) in vec4 shape;
            layout(location=1) in vec4 tint;
            layout(location=2) in vec3 center;
            layout(location=3) in vec4 pose;
            uniform mat4 view;
            uniform mat4 projection;
            out vec4 color;
            void main() {
                vec3 forward = vec3(pose.x, 0, pose.y);
                vec3 side = vec3(-pose.y, 0, pose.x);
                vec3 p = center + forward * shape.x + side * shape.y;
                p.y += shape.z + shape.w * pose.z;
                gl_Position = projection * view * vec4(p, 1);
                color = vec4(tint.rgb, pose.w);
            }
            """;
    private static final String FRAGMENT = """
            #version 330 core
            in vec4 color;
            uniform vec4 modulator;
            out vec4 fragment;
            void main() {
                if (color.a == 0.0) discard;
                fragment = color * modulator;
            }
            """;

    private final int[] arrays = new int[3], streams = new int[3];
    private final long[] fences = new long[3];
    private final DrawStats stats = new DrawStats("flock-instanced");
    private int mesh, program, view, projection, modulator, next;

    private static int compile(int type, String code) {
        int shader = glCreateShader(type);
        glShaderSource(shader, code);
        glCompileShader(shader);
        if (glGetShaderi(shader, GL_COMPILE_STATUS) != GL_TRUE) {
            String why = glGetShaderInfoLog(shader);
            glDeleteShader(shader);
            throw new IllegalStateException(why);
        }
        return shader;
    }

    private void init(MemoryStack stack) {
        int vs = compile(GL_VERTEX_SHADER, VERTEX), fs = 0;
        try {
            fs = compile(GL_FRAGMENT_SHADER, FRAGMENT);
            program = glCreateProgram();
            glAttachShader(program, vs);
            glAttachShader(program, fs);
            glLinkProgram(program);
            if (glGetProgrami(program, GL_LINK_STATUS) != GL_TRUE)
                throw new IllegalStateException(glGetProgramInfoLog(program));
        } finally {
            glDeleteShader(vs);
            if (fs != 0) glDeleteShader(fs);
        }
        view = glGetUniformLocation(program, "view");
        projection = glGetUniformLocation(program, "projection");
        modulator = glGetUniformLocation(program, "modulator");
        mesh = glGenBuffers();
        glBindBuffer(GL_ARRAY_BUFFER, mesh);
        ByteBuffer shape = stack.malloc(BirdShape.TRIANGLE_VERTICES * BirdShape.STRIDE);
        BirdShape.triangles(shape);
        stats.uploaded(shape.position());
        upload(shape.flip());
        glGenVertexArrays(arrays);
        glGenBuffers(streams);
        for (int i = 0; i < arrays.length; i++) {
            glBindVertexArray(arrays[i]);
            glBindBuffer(GL_ARRAY_BUFFER, mesh);
            glVertexAttribPointer(0, 4, GL_FLOAT, false, BirdShape.STRIDE, 0L);
            glVertexAttribPointer(1, 4, GL_UNSIGNED_BYTE, true, BirdShape.STRIDE, 16L);
            glBindBuffer(GL_ARRAY_BUFFER, streams[i]);
            int size = BirdShape.CAPACITY * BirdShape.INSTANCE_BYTES;
            glBufferData(GL_ARRAY_BUFFER, size, GL_STREAM_DRAW);
            requireSize(size);
            glVertexAttribPointer(2, 3, GL_FLOAT, false, BirdShape.INSTANCE_BYTES, 0L);
            glVertexAttribPointer(3, 4, GL_FLOAT, false, BirdShape.INSTANCE_BYTES, 12L);
            for (int a = 0; a < 4; a++) glEnableVertexAttribArray(a);
            glVertexAttribDivisor(2, 1);
            glVertexAttribDivisor(3, 1);
        }
    }

    private static void upload(ByteBuffer shape) {
        glBufferData(GL_ARRAY_BUFFER, shape, GL_STATIC_DRAW);
        requireSize(shape.remaining());
    }

    private static void requireSize(int bytes) {
        if (glGetBufferParameteri(GL_ARRAY_BUFFER, GL_BUFFER_SIZE) != bytes)
            throw new IllegalStateException("GPU buffer allocation failed");
    }

    private int acquire() {
        for (int n = 0; n < streams.length; n++) {
            int i = next;
            next = (next + 1) % streams.length;
            if (fences[i] == 0) return i;
            int status = glClientWaitSync(fences[i], 0, 0L);
            if (status == GL_TIMEOUT_EXPIRED) continue;
            if (status == GL_WAIT_FAILED) throw new IllegalStateException("GPU fence failed");
            glDeleteSync(fences[i]);
            fences[i] = 0;
            return i;
        }
        return -1;
    }

    boolean draw(BirdBatch batch, Matrix4f modelView, Matrix4f proj, float[] tint) {
        if (batch.count() == 0) return true;
        int i = acquire();
        if (i < 0) return false;
        int oldArray = glGetInteger(GL_VERTEX_ARRAY_BINDING);
        int oldBuffer = glGetInteger(GL_ARRAY_BUFFER_BINDING);
        int oldProgram = glGetInteger(GL_CURRENT_PROGRAM);
        try (var stack = MemoryStack.stackPush()) {
            if (program == 0) init(stack);
            glBindVertexArray(arrays[i]);
            glBindBuffer(GL_ARRAY_BUFFER, streams[i]);
            // UNSYNCHRONIZED is safe only after the fence for this exact buffer.
            ByteBuffer staging = glMapBufferRange(GL_ARRAY_BUFFER, 0, batch.bytes(),
                    GL_MAP_WRITE_BIT | GL_MAP_INVALIDATE_RANGE_BIT | GL_MAP_UNSYNCHRONIZED_BIT);
            if (staging == null) throw new IllegalStateException("No instance staging buffer");
            try {
                batch.write(staging.order(ByteOrder.nativeOrder()).asFloatBuffer());
            } finally {
                if (!glUnmapBuffer(GL_ARRAY_BUFFER)) throw new IllegalStateException("Invalid instance data");
            }
            stats.uploaded(batch.bytes());
            glUseProgram(program);
            glUniformMatrix4fv(view, false, modelView.get(stack.mallocFloat(16)));
            glUniformMatrix4fv(projection, false, proj.get(stack.mallocFloat(16)));
            glUniform4f(modulator, tint[0], tint[1], tint[2], tint[3]);
            stats.begin();
            glDrawArraysInstanced(GL_TRIANGLES, 0, BirdShape.TRIANGLE_VERTICES, batch.count());
            stats.end();
            fences[i] = glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            // Already drawn. Retire this whole ring if the driver could not fence it.
            if (fences[i] == 0) close();
            return true;
        } finally {
            glUseProgram(oldProgram);
            glBindVertexArray(oldArray);
            glBindBuffer(GL_ARRAY_BUFFER, oldBuffer);
        }
    }

    @Override public void close() {
        stats.close();
        for (int i = 0; i < arrays.length; i++) {
            if (fences[i] != 0) glDeleteSync(fences[i]);
            fences[i] = 0;
            if (arrays[i] != 0) glDeleteVertexArrays(arrays[i]);
            if (streams[i] != 0) glDeleteBuffers(streams[i]);
            arrays[i] = streams[i] = 0;
        }
        if (mesh != 0) glDeleteBuffers(mesh);
        if (program != 0) glDeleteProgram(program);
        mesh = program = 0;
    }
}
