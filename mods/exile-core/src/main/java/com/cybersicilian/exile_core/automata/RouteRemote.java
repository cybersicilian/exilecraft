package com.cybersicilian.exile_core.automata;

import java.util.Map;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A handheld vehicle controller. Resolve the live target from the item on every call.
 * The expected identity prevents accidental retargeting and never grants access. */
public interface RouteRemote {
    Map<String, Object> exile$route(ServerPlayer player, ItemStack remote, String expected, String action, int x, int z);
}
