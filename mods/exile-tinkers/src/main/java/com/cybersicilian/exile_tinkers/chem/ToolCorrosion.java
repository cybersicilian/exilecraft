package com.cybersicilian.exile_tinkers.chem;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.chemistry.Corrosion;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Corrosion on Tinkers tools and armour, read from makeup (#982; the rule is {@link Corrosion}). Nothing is assigned by
 * hand: a Tinkers material's metal is the one the forging table works it from ({@code exile/forging/metals}: an ingot
 * tag and its material), that ingot's makeup ({@link MakeupData}, #974) gives its {@link Corrosion.Kind}, and a tool
 * rusts when more than half of its metal parts do. A rusting tool wears twice as fast while its holder is in water or
 * rain ({@code mixin/ToolRustMixin} on Tinkers' one damage path), unless it was oiled: sneak-use the tool with an oil
 * of {@code #exile_tinkers:tool_oils} (rendered fat or tallow, or pressed seed oil: {@code #c:cooking_oil}, whose
 * bottle comes back) in the off hand, and the wet stays off it for a day
 * ({@link #OILED_UNTIL} on the stack). Bronze, brass and stainless resist by makeup; copper patinas at no cost. The
 * kind shows on tools and parts ({@code chem/client/CorrosionTooltips}). Items only: blocks rust through Immersive
 * Weathering (#650).
 */
public final class ToolCorrosion {
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);
    /** The game time until which an oiled tool keeps the wet off. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> OILED_UNTIL =
            COMPONENTS.registerComponentType("oiled_until",
                    b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));
    /** What oils a tool: fats and pressed oils. */
    public static final TagKey<Item> OILS = TagKey.create(Registries.ITEM, ExileTinkers.id("tool_oils"));

    /** Material id to its kind; emptied when tags (and so the ingots behind the metals) reload. */
    private static final Map<String, Corrosion.Kind> KINDS = new ConcurrentHashMap<>();

    private ToolCorrosion() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((TagsUpdatedEvent e) -> KINDS.clear());
        NeoForge.EVENT_BUS.addListener(ToolCorrosion::onUse);
    }

    /** What the wet does to a Tinkers material (its id, as {@code tconstruct:iron}); inert when no metal forges into it. */
    public static Corrosion.Kind kind(String material) {
        if (com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) {
            var sample=com.cybersicilian.exile_tinkers.forge.ComponentMaterials.of(material);
            if (sample.isPresent()) return Corrosion.of(sample.get().makeup().elements());
        }
        return KINDS.computeIfAbsent(material, ToolCorrosion::read);
    }

    private static Corrosion.Kind read(String material) {
        for (ForgeTable.Metal metal : ForgeTable.metals()) {
            if (!metal.material().equals(material)) continue;
            var ingots = BuiltInRegistries.ITEM.getTag(metal.tag());
            if (ingots.isEmpty()) continue;
            // A mod can put an unanalysed alias first in a shared ingot tag (#982). Use the first
            // known makeup, including known inert materials, before falling back to inert.
            for (var ingot : ingots.get()) {
                var elements = MakeupData.of(ingot.value()).elements();
                if (!elements.isEmpty()) return Corrosion.of(elements);
            }
        }
        return Corrosion.Kind.INERT;
    }

    /** What the wet does to a tool or a piece of armour: the vote of its parts' materials. */
    public static Corrosion.Kind kind(IToolStackView tool) {
        List<Corrosion.Kind> parts = new ArrayList<>();
        for (MaterialVariant m : tool.getMaterials().getList()) parts.add(kind(m.getId().toString()));
        return Corrosion.ofParts(parts);
    }

    /** Whether {@code stack} was oiled and the oil still holds at {@code now}. */
    public static boolean oiled(@Nullable ItemStack stack, long now) {
        Long until = stack == null ? null : stack.get(OILED_UNTIL.get());
        return until != null && Corrosion.oiled(until, now);
    }

    /** Oils {@code stack} for a day from {@code now}. */
    public static void oil(ItemStack stack, long now) {
        stack.set(OILED_UNTIL.get(), now + Corrosion.OIL_TICKS);
    }

    /** The wear a use of {@code amount} costs {@code tool} in {@code holder}'s hands (the mixin's hook). */
    public static int wear(IToolStackView tool, int amount, @Nullable LivingEntity holder, @Nullable ItemStack stack) {
        if (amount <= 0 || holder == null || holder.level().isClientSide || !com.cybersicilian.exile_core.skills.FeatKit.wetGear(holder)) return amount;
        Corrosion.Kind kind = kind(tool);
        if (kind != Corrosion.Kind.RUSTS) return amount;
        return Corrosion.wear(kind, true, oiled(stack, holder.level().getGameTime()), amount);
    }

    /** Sneak-use a rusting tool with an oil in the off hand: the oil is spent and the tool is oiled for a day. */
    private static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player instanceof FakePlayer || !player.isShiftKeyDown()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        ItemStack oil = player.getOffhandItem();
        if (!oil.is(OILS) || !(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) return;
        if (kind(ToolStack.from(stack)) != Corrosion.Kind.RUSTS) return;
        oil(stack, player.level().getGameTime());
        if (!player.getAbilities().instabuild) {
            ItemStack bottle = oil.getCraftingRemainingItem();
            oil.shrink(1);
            if (!bottle.isEmpty() && !player.getInventory().add(bottle)) player.drop(bottle, false);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.HONEYCOMB_WAX_ON, SoundSource.PLAYERS, 0.8F, 0.9F);
        Beats.beat(player, WorkBeat.TIP_IN, "smithy");
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
