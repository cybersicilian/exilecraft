package com.cybersicilian.exile_commons.commission;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.ask.Ask;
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
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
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

    private static List<Map.Entry<ResourceLocation, Commission>> open(ServerLevel level, SettlementData.Town town, ResourceLocation resident) {
        CommissionData done = CommissionData.get(level.getServer());
        return by(resident).stream().filter(e -> !done.isDone(town.settlement.id, e.getKey())).toList();
    }

    /**
     * A specialist's open briefs as asks (#2490 M4): one {@link Ask.Kind#COMMISSION} each, so the mark over their head
     * is Exile Core's {@code Asks}' ("!" while one is open, "?" with a photo that meets it, {@link #meets}).
     */
    public static List<Ask> asks(ServerLevel level, SettlementData.Town town, ResourceLocation resident, java.util.UUID giver) {
        // rated in stars by what the brief pays (#2726): a commission is a build, so it never counts as a rush
        return open(level, town, resident).stream().map(e -> new Ask(Ask.Kind.COMMISSION, e.getKey().toString(), giver,
                town.settlement.id, e.getKey().toString(), 1, 0, Long.MAX_VALUE,
                com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(
                        Ask.Kind.COMMISSION, 0, e.getValue().copper(), Integer.MAX_VALUE),
                        com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT))).toList();
    }

    /** Whether {@code player} carries a survey photo that meets the brief {@code ask} stands for. */
    public static boolean meets(ServerPlayer player, Ask ask) {
        Commission c = all.get(ResourceLocation.parse(ask.want()));
        return c != null && player.getInventory().contains(s -> photos.apply(s)
                .filter(photo -> c.missing(photo).isEmpty()).isPresent());
    }

    /** The open briefs as a page; the line to say instead when all are done. */
    public static Optional<Component> read(ServerPlayer player, SettlementData.Town town, ResourceLocation resident) {
        List<Map.Entry<ResourceLocation, Commission>> open = open(player.serverLevel(), town, resident);
        if (open.isEmpty()) return Optional.of(Component.translatable("exile_commons.commission.all_done"));
        List<Component> page = new ArrayList<>();
        page.add(Component.translatable("exile_commons.commission.open"));
        for (var e : open) page.add(brief(e.getValue()));
        Cue.read(player, page);
        return Optional.empty();
    }

    /**
     * Handles a photo shown to {@code resident} ({@code speaker} in the world); false when it posts no commissions or no
     * survey photo is held, so the usual talk runs ({@link #read} lists the briefs there). Spoken lines are bubbles over the speaker, lists are a page (docs/feedback.md).
     */
    public static boolean interact(ServerLevel level, SettlementData.Town town, ResourceLocation resident,
                                   Entity speaker, ServerPlayer player) {
        List<Map.Entry<ResourceLocation, Commission>> posted = by(resident);
        if (posted.isEmpty()) return false;
        CommissionData done = CommissionData.get(level.getServer());
        List<Map.Entry<ResourceLocation, Commission>> open = open(level, town, resident);
        ItemStack held = player.getItemInHand(InteractionHand.MAIN_HAND);
        Optional<Survey> survey = photos.apply(held);
        if (survey.isEmpty()) return false;
        if (open.isEmpty()) {
            Cue.say(speaker, Component.translatable("exile_commons.commission.all_done"));
        } else {
            judge(level, town, speaker, player, held, survey.get(), open, done);
        }
        return true;
    }

    private static void judge(ServerLevel level, SettlementData.Town town, Entity speaker, ServerPlayer player,
                              ItemStack photo, Survey survey,
                              List<Map.Entry<ResourceLocation, Commission>> open, CommissionData done) {
        Map.Entry<ResourceLocation, Commission> closest = null;
        List<Component> closestMissing = List.of();
        for (var e : open) {
            List<Component> missing = e.getValue().missing(survey);
            if (missing.isEmpty()) {
                pay(speaker, town, player, photo, e.getKey(), e.getValue(), done);
                return;
            }
            if (closest == null || missing.size() < closestMissing.size()) {
                closest = e;
                closestMissing = missing;
            }
        }
        List<Component> page = new ArrayList<>();
        page.add(Component.translatable("exile_commons.commission.not_yet", Component.translatable(closest.getValue().title())));
        page.addAll(closestMissing);
        Cue.no(player, speaker, Why.MISSING);
        Cue.read(player, page);
    }

    private static void pay(Entity speaker, SettlementData.Town town, ServerPlayer player, ItemStack photo,
                            ResourceLocation id, Commission c, CommissionData done) {
        done.markDone(town.settlement.id, id);
        photo.shrink(1); // the builder keeps the photo
        Component names = payment(c);
        player.getInventory().placeItemBackInInventory(new ItemStack(BuiltInRegistries.ITEM.get(c.reward()), c.count()));
        furnishing(c).ifPresent(player.getInventory()::placeItemBackInInventory);
        Cue.say(speaker, Component.translatable("exile_commons.commission.paid", Component.translatable(c.title()), names));
    }

    /** These briefs are open on arrival. An absent decor mod leaves the exclusive reward and resale intact. */
    private static Optional<ItemStack> furnishing(Commission c) {
        return c.furnishing().filter(id -> StockActs.open(id, 0)).map(id -> new ItemStack(BuiltInRegistries.ITEM.get(id)));
    }

    private static Component payment(Commission c) {
        MutableComponent name = BuiltInRegistries.ITEM.get(c.reward()).getDescription().copy();
        furnishing(c).ifPresent(stack -> name.append(" + ").append(stack.getHoverName()));
        return name;
    }

    static Component brief(Commission c) {
        List<Component> asks = new ArrayList<>();
        if (!c.room().equals("any")) asks.add(Component.translatableWithFallback("exile_commons.room." + c.room(), c.room()));
        if (c.minScore() > 0) asks.add(Component.translatable("exile_commons.commission.ask.score", String.format("%.0f", c.minScore())));
        if (c.windows() > 0) asks.add(Component.translatable("exile_commons.commission.ask.windows", c.windows()));
        c.furniture().forEach((k, n) -> asks.add(Component.translatable("exile_commons.commission.ask.furniture", n,
                Component.translatableWithFallback("exile_commons.furniture." + k, k))));
        for (ResourceLocation w : c.work()) asks.add(BuiltInRegistries.BLOCK.get(w).getName());
        MutableComponent line = Component.literal("• ").append(Component.translatable(c.title()));
        for (int i = 0; i < asks.size(); i++) {
            line.append(Component.literal(i == 0 ? ": " : ", "));
            line.append(asks.get(i));
        }
        return line.append(Component.translatable("exile_commons.commission.pays", payment(c))
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
