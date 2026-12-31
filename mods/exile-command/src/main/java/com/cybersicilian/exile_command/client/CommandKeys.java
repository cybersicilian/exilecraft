package com.cybersicilian.exile_command.client;

import java.util.HashSet;
import java.util.Set;
import org.lwjgl.glfw.GLFW;

/** Keep a single physical press from firing on a destination page too. Movement and text still repeat. */
final class CommandKeys {
    private final Set<Integer> down = new HashSet<>();

    boolean repeated(int key) {
        return switch (key) {
            case GLFW.GLFW_KEY_1, GLFW.GLFW_KEY_2, GLFW.GLFW_KEY_3, GLFW.GLFW_KEY_4, GLFW.GLFW_KEY_5,
                    GLFW.GLFW_KEY_6, GLFW.GLFW_KEY_7, GLFW.GLFW_KEY_8,
                    GLFW.GLFW_KEY_J, GLFW.GLFW_KEY_K, GLFW.GLFW_KEY_N, GLFW.GLFW_KEY_C,
                    GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD,
                    GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_ESCAPE,
                    GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_O, GLFW.GLFW_KEY_M,
                    GLFW.GLFW_KEY_F, GLFW.GLFW_KEY_U, GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_END,
                    GLFW.GLFW_KEY_HOME, GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_0, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_I, GLFW.GLFW_KEY_P, GLFW.GLFW_KEY_SPACE -> !down.add(key);
            default -> false;
        };
    }

    void release(int key) { down.remove(key); }
}
