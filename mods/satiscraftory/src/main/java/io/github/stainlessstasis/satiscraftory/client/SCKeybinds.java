package io.github.stainlessstasis.satiscraftory.client;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.client.building.BuildingSelectScreen;
import io.github.stainlessstasis.satiscraftory.building.BuildGunItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.util.Lazy;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Satiscraftory.MODID, value = Dist.CLIENT)
public class SCKeybinds {
    // 1.21.1 port: key categories are translation keys, not registered ids
    public static final String CATEGORY = "key.category." + Satiscraftory.MODID + ".building";

    public static final Lazy<KeyMapping> OPEN_BUILD_MENU = Lazy.of(() ->
        new KeyMapping(
            "key."+Satiscraftory.MODID+".open_build_menu",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            CATEGORY
    ));

    @SubscribeEvent
    static void registerBindings(RegisterKeyMappingsEvent event) {
        event.register(SCKeybinds.OPEN_BUILD_MENU.get());
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        while (OPEN_BUILD_MENU.get().consumeClick()) {
            if (mc.player.getMainHandItem().getItem() instanceof BuildGunItem) {
                mc.setScreen(new BuildingSelectScreen());
            }
        }
    }

}