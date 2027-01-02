package com.cybersicilian.exile_core.critters.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPlates;
import com.cybersicilian.exile_core.critters.CritterNet;
import com.cybersicilian.exile_core.critters.SpecimenCase;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Show the confirmed contents of a held net, including when reselected from the hotbar. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class NetPortrait {
    private static ItemStack held = ItemStack.EMPTY;
    private static NetPortrait current;

    private final BestiaryPlates plates = new BestiaryPlates();
    private final String id;
    private final Component name;
    private final LivingEntity model;
    private int age;

    private NetPortrait(ItemStack stack, SpecimenCase.Held catchInfo) {
        id = catchInfo.entity().toString();
        var saved = stack.get(CritterNet.NETTED.get());
        name = saved == null ? BuiltInRegistries.ENTITY_TYPE.get(catchInfo.entity()).getDescription() : saved.name();
        LivingEntity preview = plates.model(id);
        if (preview != null && saved != null) {
            try {
                preview.load(saved.entity().copyTag());
            } catch (RuntimeException failure) {
                ExileCore.LOGGER.debug("Cannot preview netted {}", id, failure);
                preview = null;
            }
        }
        model = preview;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        held = ItemStack.EMPTY;
        current = null;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        ItemStack stack = mc.player.getMainHandItem();
        if (!ItemStack.isSameItemSameComponents(stack, held)
                || (current != null && current.model != null && current.model.level() != mc.level)) {
            held = stack.copy();
            current = SpecimenCase.held(stack).map(info -> new NetPortrait(stack, info)).orElse(null);
        }
        if (current != null && mc.screen == null && !mc.isPaused()) current.age++;
    }

    @SubscribeEvent
    public static void draw(RenderGuiEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (current == null || mc.player == null || mc.screen != null || mc.options.hideGui) return;
        var g = event.getGuiGraphics();
        float t = current.age + mc.getTimer().getGameTimeDeltaPartialTick(false);
        boolean motion = mc.options.bobView().get();
        float settle = motion ? Math.max(0, 1 - t / 12) : 0;
        float turn = motion ? (float) (18 * Math.sin(t * 0.14) - 42 * settle * settle) : 0;
        int x = g.guiWidth() - 44;
        int y = g.guiHeight() / 2 - 24 + Math.round(12 * settle * settle);
        if (motion) y += Math.round(2 * (float) Math.sin(t * 0.25));
        if (current.model != null) {
            current.model.tickCount = motion ? current.age : 0;
            current.plates.portrait(g, current.id, current.model, x, y, 40, turn);
        } else {
            g.renderItem(held, x + 12, y + 12);
        }
        var label = mc.font.substrByWidth(current.name, g.guiWidth() / 3);
        int right = g.guiWidth() - 6;
        int left = right - mc.font.width(label);
        int top = g.guiHeight() / 2 + 30;
        g.fill(left - 3, top - 2, right + 3, top + 10, 0xB0000000);
        g.drawString(mc.font, net.minecraft.locale.Language.getInstance().getVisualOrder(label), left, top, 0xFFFFEDBD);
    }
}
