package com.cybersicilian.exile_core.food.client;

import com.cybersicilian.exile.rules.Spoilage;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.Beverages;
import com.cybersicilian.exile_core.food.campfire.CampfireRegistry;
import com.cybersicilian.exile_core.hunt.pelt.Pelts;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.food.FoodStamp;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.hud.client.HudGauge;
import com.cybersicilian.exile_core.hud.client.HudGlyph;
import com.cybersicilian.exile_core.hud.client.HudPlate;
import com.cybersicilian.exile_core.hud.client.InnerEar;
import com.cybersicilian.exile_core.ui.client.IconLine;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * The food system on the client: the spoilage stage and quality grade in food tooltips (Design tab: stages, not
 * timers), and calories, a vital bar on the HUD plate, in place of the vanilla hunger bar (Design tab: HUD; the plate hides
 * vanilla's). The row reads the vanilla food level, which the server keeps as a 1..20 calorie gauge.
 */
public final class FoodClient {
    static final ResourceLocation CALORIES = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "calories");

    private FoodClient() {}

    public static void init(IEventBus modBus) {
        HudPlate.vital(CALORIES, HudPlate.ORDER_CALORIES, FoodClient::calories);
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent.class, FoodClient::onTooltip);
        NeoForge.EVENT_BUS.addListener(RenderTooltipEvent.GatherComponents.class, FoodClient::freshnessMeter);
        KeepsTooltip.init();   // where food in an open container keeps (#2923)
        TaintClient.init(modBus);   // the tell on food carrying mercury or arsenic (#981)
        modBus.addListener(FoodClient::drinkFluids);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, VesselRenderer::register);
        modBus.addListener(EntityRenderersEvent.RegisterRenderers.class, LarderRenderer::register);
    }

    static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    static final ResourceLocation WATER_FLOW = ResourceLocation.withDefaultNamespace("block/water_flow");

    /** Exile Core's drink fluids draw as tinted water in tanks, pipes and basins. */
    static void drinkFluids(RegisterClientExtensionsEvent e) {
        for (Beverages.DrinkFluid f : Beverages.FLUIDS) {
            e.registerFluidType(new IClientFluidTypeExtensions() {
                @Override public ResourceLocation getStillTexture() { return WATER_STILL; }
                @Override public ResourceLocation getFlowingTexture() { return WATER_FLOW; }
                @Override public int getTintColor() { return f.tint(); }
            }, f.type().get());
        }
    }

    static void onTooltip(ItemTooltipEvent event) {
        ItemStack item = event.getItemStack();
        String tip = null;
        if (item.is(Items.ROTTEN_FLESH)) tip = item.has(Pelts.SALTED.get()) ? "cure" : "flesh";
        else if (item.is(Items.LEATHER)) tip = "finish";
        else if (item.is(CampfireRegistry.DRY_LEATHER.get())) tip = "cordage";
        else if (item.is(CampfireRegistry.SALT_PAN_ITEM.get())) tip = "pan";
        if (tip != null) event.getToolTip().add(Component.translatable("exile_core.rack." + tip).withStyle(ChatFormatting.GRAY));
        FoodStamp stamp = event.getItemStack().get(ExileFood.STAMP.get());
        Minecraft mc = Minecraft.getInstance();
        if (event.getItemStack().has(ExileFood.SAVOURY.get()))   // a savoury crop (#1014)
            event.getToolTip().add(Component.translatable("exile_core.food.savoury").withStyle(ChatFormatting.GOLD));
        if (event.getItemStack().has(ExileFood.SPICED.get()))   // rubbed at the smoking station (#1402)
            event.getToolTip().add(Component.translatable("exile_core.food.spiced").withStyle(ChatFormatting.GOLD));
        com.cybersicilian.exile_core.food.SignatureDish signature = event.getItemStack().get(ExileFood.SIGNATURE.get());
        if (signature != null && !signature.effects().isEmpty()) {   // the cook's chosen table effects (#1822)
            net.minecraft.network.chat.MutableComponent effects = Component.empty();
            for (int i = 0; i < signature.effects().size(); i++) {
                if (i > 0) effects.append(", ");
                effects.append(Component.translatable("exile_core.table_effect." + signature.effects().get(i)));
            }
            event.getToolTip().add(Component.translatable(signature.named() ? "exile_core.food.signature" : "exile_core.food.master_chef",
                    effects, (int) signature.minutes()).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (mc.level != null) {
            var food = FoodStacks.food(item);
            if (food != null) {
                String key = com.cybersicilian.exile_core.food.EatingPerks.isLeftover(item)
                        ? "exile_core.food.half_calories" : "exile_core.food.serving_calories";
                event.getToolTip().add(Component.translatable(key, food.calories()).withStyle(ChatFormatting.GOLD));
            }
        }
        if (stamp == null || mc.level == null) return;
        long today = FoodStacks.today(mc.level);
        Spoilage.Stage stage = stamp.stage(today);
        event.getToolTip().add(stageWords(stage));
        if (com.cybersicilian.exile_core.skills.FightSync.clientHas(com.cybersicilian.exile_core.food.EatingPerks.SNIFF)) {
            if (stage == Spoilage.Stage.SPOILING || stage == Spoilage.Stage.ROTTEN) {
                event.getToolTip().add(Component.translatable("exile_core.food.sniff.turned").withStyle(ChatFormatting.DARK_RED));
            } else if (stamp.rots()) {
                int daysLeft = Math.max(0, (int) Math.ceil(stamp.rotDays() - (today - stamp.batchDay())));
                event.getToolTip().add(Component.translatable("exile_core.food.sniff.fresh", daysLeft).withStyle(ChatFormatting.GREEN));
            }
        }
        boolean nitre = event.getItemStack().has(com.cybersicilian.exile_core.hunt.pelt.Pelts.NITRE.get());
        if (event.getItemStack().has(ExileFood.CURED.get())) {
            event.getToolTip().add(Component.translatable(nitre ? "exile_core.food.cured_nitre" : "exile_core.food.cured").withStyle(ChatFormatting.GRAY));
        } else if (nitre) {
            event.getToolTip().add(Component.translatable("exile_core.food.nitre").withStyle(ChatFormatting.GRAY));
        } else if (!item.is(Items.ROTTEN_FLESH) && item.has(Pelts.SALTED.get())) {
            event.getToolTip().add(Component.translatable("exile_core.food.salted").withStyle(ChatFormatting.GRAY));
        }
        if (stamp.grade() > 0) {
            event.getToolTip().add(Component.translatable("exile_core.food.grade", stamp.grade()).withStyle(ChatFormatting.AQUA));
        }
    }

    /** The spoilage stage as words, in its colour: what search reads and Alt shows. */
    static Component stageWords(Spoilage.Stage stage) {
        return Component.translatable("exile_core.food.stage." + stage.name().toLowerCase(Locale.ROOT)).withStyle(stageColour(stage));
    }

    static ChatFormatting stageColour(Spoilage.Stage stage) {
        return switch (stage) {
            case FRESH -> ChatFormatting.GREEN;
            case GOOD -> ChatFormatting.DARK_GREEN;
            case STALE -> ChatFormatting.YELLOW;
            case SPOILING -> ChatFormatting.GOLD;
            case ROTTEN -> ChatFormatting.DARK_RED;
        };
    }

    /**
     * Icons before words (docs/feedback.md): the stage as a freshness meter, five pips for fresh down to one for
     * rotten, in the stage's colour; Alt gives the word back.
     */
    static void freshnessMeter(RenderTooltipEvent.GatherComponents e) {
        FoodStamp stamp = e.getItemStack().get(ExileFood.STAMP.get());
        Minecraft mc = Minecraft.getInstance();
        if (stamp == null || mc.level == null) return;
        Spoilage.Stage stage = stamp.stage(FoodStacks.today(mc.level));
        Integer rgb = stageColour(stage).getColor();
        int total = Spoilage.Stage.values().length;
        IconLine.swap(e.getTooltipElements(), stageWords(stage),
                List.of(IconLine.Piece.meter(total - stage.ordinal(), total, 0xFF000000 | (rgb == null ? 0xAAAAAA : rgb))));
    }

    /**
     * Calories, the plate's bottom vital bar. Too tired for that (a cue), the bar shudders; empty (no
     * calories, so no XP), its track pulses red. This replaces the old "No calories, no XP" line: the bar says it.
     * Self Awareness's Gut Feeling pulses it from a minute before it turns red ({@link InnerEar#gutFeeling}).
     */
    static HudGauge.Reading calories(LocalPlayer player, long now) {
        float fraction = Math.max(0, (player.getFoodData().getFoodLevel() - 1) / 19f);
        int colour = fraction < 0.10f ? 0xFFB03A2E : fraction < 0.25f ? 0xFFD08A2E : 0xFFD9B44A;
        boolean gut = InnerEar.gutFeeling(fraction, now);
        HudGauge.Signal signal = now < CueRenderer.shudderUntil ? HudGauge.Signal.SHUDDER
                : fraction <= 0 || gut ? HudGauge.Signal.LOW : HudGauge.Signal.NONE;
        return new HudGauge.Reading(fraction, colour, HudGlyph.CALORIES, signal);
    }
}
