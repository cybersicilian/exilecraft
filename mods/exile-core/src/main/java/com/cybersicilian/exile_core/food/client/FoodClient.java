package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.food.FoodStacks;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The food system on the client: the spoilage stage and quality grade in food tooltips (Design tab: stages, not
 * timers), and a calorie bar in place of the vanilla hunger bar (Design tab: HUD; vanilla's hunger bar is hidden).
 * The bar reads the vanilla food level, which the server keeps as a 1..20 calorie gauge.
 */
public final class FoodClient {
    static final ResourceLocation CALORIES = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "calories");
    static final int BAR_WIDTH = 81;

    private FoodClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.replaceLayer(VanillaGuiLayers.FOOD_LEVEL, FoodClient::renderCalories));
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, FoodClient::onTooltip);
    }

    static void onTooltip(ItemTooltipEvent event) {
        FoodStamp stamp = event.getItemStack().get(ExileFood.STAMP.get());
        Minecraft mc = Minecraft.getInstance();
        if (stamp == null || mc.level == null) return;
        Spoilage.Stage stage = stamp.stage(FoodStacks.today(mc.level));
        ChatFormatting colour = switch (stage) {
            case FRESH -> ChatFormatting.GREEN;
            case GOOD -> ChatFormatting.DARK_GREEN;
            case STALE -> ChatFormatting.YELLOW;
            case SPOILING -> ChatFormatting.GOLD;
            case ROTTEN -> ChatFormatting.DARK_RED;
        };
        event.getToolTip().add(Component.translatable("exile_core.food.stage." + stage.name().toLowerCase(Locale.ROOT)).withStyle(colour));
        if (stamp.grade() > 0) {
            event.getToolTip().add(Component.translatable("exile_core.food.grade", stamp.grade()).withStyle(ChatFormatting.AQUA));
        }
    }

    /** A slim calorie bar where the hunger bar was. */
    static void renderCalories(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        if (player.getVehicle() instanceof LivingEntity) return;   // the mount's hearts sit here
        int right = g.guiWidth() / 2 + 91;
        int y = g.guiHeight() - mc.gui.rightHeight;
        mc.gui.rightHeight += 10;
        double fraction = Math.max(0, (player.getFoodData().getFoodLevel() - 1) / 19.0);
        int x = right - BAR_WIDTH;
        // Too tired for that (a cue), the bar shudders; empty (no calories, so no XP), its frame pulses red. This
        // replaces the old "No calories, no XP" line: the bar says it.
        long now = System.currentTimeMillis();
        if (now < com.cybersicilian.exile_core.cue.client.CueRenderer.shudderUntil) x += (int) Math.round(Math.sin(now / 25.0) * 1.5);
        int frame = 0xC0201810;
        if (fraction <= 0) {
            float pulse = 0.5f + 0.5f * (float) Math.sin(now / 300.0);
            frame = 0xC0000000 | (int) (0x40 + 0x70 * pulse) << 16 | 0x1810;
        }
        g.fill(x, y + 2, x + BAR_WIDTH, y + 7, frame);
        int fill = (int) Math.round((BAR_WIDTH - 2) * fraction);
        int colour = fraction < 0.10 ? 0xFFB03A2E : fraction < 0.25 ? 0xFFD08A2E : 0xFFD9B44A;
        if (fill > 0) g.fill(x + 1, y + 3, x + 1 + fill, y + 6, colour);
    }
}
