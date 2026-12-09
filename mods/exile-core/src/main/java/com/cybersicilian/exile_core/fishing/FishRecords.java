package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.INBTSerializable;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * What a fish on the line teaches (#2709): one Bestiary study of its creature (so Tide's fish fill their pages from the
 * line, as a kill or a sketch fills others'), and its length against the angler's best of that species, which the
 * Ledger's fish gallery shows. Lengths are Tide's {@code tide:fish_length} component (cm), read by id. Kept through death.
 */
public final class FishRecords implements INBTSerializable<CompoundTag> {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<FishRecords>> DATA =
            ATTACHMENTS.register("fish_records", () -> AttachmentType.serializable(FishRecords::new).copyOnDeath().build());
    private static final ResourceLocation LENGTH = ResourceLocation.fromNamespaceAndPath("tide", "fish_length");

    /** Best length in cm, by fish item. */
    private final Map<ResourceLocation, Double> best = new HashMap<>();

    public static void init(IEventBus modBus) { ATTACHMENTS.register(modBus); }

    public static FishRecords of(ServerPlayer player) { return player.getData(DATA); }

    /** A fish a player brought up on a line; a machine's fake player learns nothing. */
    public static void caught(ServerPlayer player, ItemStack stack) {
        if (player instanceof FakePlayer) return;
        FishBook.of(player.server, stack.getItem()).map(FishBook.Fish::creature).ifPresent(c -> Bestiary.study(player, c, 1));
        double cm = lengthOf(stack);
        if (cm > 0) of(player).note(BuiltInRegistries.ITEM.getKey(stack.getItem()), cm);
    }

    /** A caught fish's length in cm, or 0 when it carries none (no Tide, or not a Tide catch). */
    public static double lengthOf(ItemStack stack) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(LENGTH);
        Object length = type == null ? null : stack.get(type);
        return length instanceof Number n ? n.doubleValue() : 0;
    }

    /** The best length of a fish caught, or 0. */
    public double best(ResourceLocation item) { return best.getOrDefault(item, 0.0); }

    /** Notes a length; true when it beats the best. */
    public boolean note(ResourceLocation item, double cm) {
        if (cm <= best(item)) return false;
        best.put(item, cm);
        return true;
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider provider) {
        CompoundTag tag = new CompoundTag();
        best.forEach((id, cm) -> tag.putDouble(id.toString(), cm));
        return tag;
    }

    @Override
    public void deserializeNBT(HolderLookup.Provider provider, CompoundTag tag) {
        best.clear();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && tag.getDouble(key) > 0) best.put(id, tag.getDouble(key));
        }
    }
}
