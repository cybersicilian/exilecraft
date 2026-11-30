package com.jamming_dino.jd_resource_nodes.client;

import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

// Registered from ResourceNodesClient so dedicated servers never load this class.
public class ResourceNodesKeys {

    public static final KeyMapping PING_KEY = new KeyMapping(
            "key.jd_resource_nodes.ping", // Lang key
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN, // Friendsgiving fork (FORK.md, change 4): unbound; upstream's default is V
            "key.categories.jd_resource_nodes" // Category
    );

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(PING_KEY);
    }
}