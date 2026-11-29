package com.cybersicilian.exile_commons.commission;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Builders' commissions (#459). Talk to the specialist a commission names: empty-handed you hear the open briefs;
 * holding a survey photo of a room, it is judged against them, and the first brief it meets pays once per town.
 * Which items are survey photos, and how the survey gets onto them, is the camera mod's adapter's job
 * ({@link #setPhotoReader}; Exposure's is {@code compat/ExposureSurveys}).
 */
public final class Commissions extends SimpleJsonResourceReloadListener {
    private static volatile Map<ResourceLocation, Commission> all = Map.of();
    private static Function<ItemStack, Optional<Survey>> photos = stack -> Optional.empty();

    public Commissions() {
        super(new Gson(), "exile/commissions");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, Commission> loaded = new LinkedHashMap<>();
        files.forEach((id, json) -> Commission.CODEC.parse(JsonOps.INSTANCE, json)
                .resultOrPartial(error -> ExileCommons.LOG.error("Commission {} is invalid: {}", id, error))
                .ifPresent(c -> loaded.put(id, c)));
        all = Map.copyOf(loaded);
        ExileCommons.LOG.info("Loaded {} commissions", loaded.size());
    }

    public static void setPhotoReader(Function<ItemStack, Optional<Survey>> reader) {
        photos = Objects.requireNonNull(reader);
    }

    /** Commissions posted by one specialist, in id order. */
    public static List<Map.Entry<ResourceLocation, Commission>> by(ResourceLocation resident) {
        return all.entrySet().stream().filter(e -> e.getValue().by().equals(resident))
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString))).toList();
    }

    /** Handles a talk with {@code resident}; false when it posts no commissions, so the usual greeting runs. */
    public static boolean interact(ServerLevel level, SettlementData.Town town, ResourceLocation resident, Player player) {
        List<Map.Entry<ResourceLocation, Commission>> posted = by(resident);
        if (posted.isEmpty()) return false;
        CommissionData done = CommissionData.get(level.getServer());
        List<Map.Entry<ResourceLocation, Commission>> open = posted.stream()
                .filter(e -> !done.isDone(town.settlement.id, e.getKey())).toList();
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        Optional<Survey> survey = photos.apply(held);
        if (open.isEmpty()) {
            player.sendSystemMessage(Component.translatable("exile_commons.commission.all_done").withStyle(ChatFormatting.GRAY));
        } else if (survey.isEmpty()) {
            player.sendSystemMessage(Component.translatable("exile_commons.commission.open").withStyle(ChatFormatting.GOLD));
            for (var e : open) player.sendSystemMessage(brief(e.getValue()));
        } else {
            judge(level, town, player, held, survey.get(), open, done);
        }
        return true;
    }

    private static void judge(ServerLevel level, SettlementData.Town town, Player player, ItemStack photo, Survey survey,
                              List<Map.Entry<ResourceLocation, Commission>> open, CommissionData done) {
        Map.Entry<ResourceLocation, Commission> closest = null;
        List<Component> closestMissing = List.of();
        for (var e : open) {
            List<Component> missing = e.getValue().missing(survey);
            if (missing.isEmpty()) {
                pay(level, town, player, photo, e.getKey(), e.getValue(), done);
                return;
            }
            if (closest == null || missing.size() < closestMissing.size()) {
                closest = e;
                closestMissing = missing;
            }
        }
        MutableComponent line = Component.translatable("exile_commons.commission.not_yet",
                Component.translatable(closest.getValue().title())).withStyle(ChatFormatting.GRAY);
        for (int i = 0; i < closestMissing.size(); i++) {
            line.append(i == 0 ? Component.literal(" ") : Component.literal("; "));
            line.append(closestMissing.get(i).copy().withStyle(ChatFormatting.RED));
        }
        player.sendSystemMessage(line);
    }

    private static void pay(ServerLevel level, SettlementData.Town town, Player player, ItemStack photo,
                            ResourceLocation id, Commission c, CommissionData done) {
        done.markDone(town.settlement.id, id);
        photo.shrink(1); // the builder keeps the photo
        ItemStack reward = new ItemStack(BuiltInRegistries.ITEM.get(c.reward()), c.count());
        if (!player.getInventory().add(reward)) player.drop(reward, false);
        player.sendSystemMessage(Component.translatable("exile_commons.commission.paid",
                Component.translatable(c.title()), reward.getHoverName()).withStyle(ChatFormatting.GREEN));
    }

    static Component brief(Commission c) {
        List<Component> asks = new ArrayList<>();
        if (!c.room().equals("any")) asks.add(Component.translatableWithFallback("exile_commons.room." + c.room(), c.room()));
        if (c.minScore() > 0) asks.add(Component.translatable("exile_commons.commission.ask.score", String.format("%.0f", c.minScore())));
        if (c.windows() > 0) asks.add(Component.translatable("exile_commons.commission.ask.windows", c.windows()));
        c.furniture().forEach((k, n) -> asks.add(Component.translatable("exile_commons.commission.ask.furniture", n,
                Component.translatableWithFallback("exile_commons.furniture." + k, k))));
        for (ResourceLocation w : c.work()) asks.add(BuiltInRegistries.BLOCK.get(w).getName());
        MutableComponent line = Component.literal("• ").append(Component.translatable(c.title())).withStyle(ChatFormatting.WHITE);
        for (int i = 0; i < asks.size(); i++) {
            line.append(Component.literal(i == 0 ? ": " : ", ").withStyle(ChatFormatting.GRAY));
            line.append(asks.get(i).copy().withStyle(ChatFormatting.GRAY));
        }
        return line.append(Component.translatable("exile_commons.commission.pays",
                BuiltInRegistries.ITEM.get(c.reward()).getDescription()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
