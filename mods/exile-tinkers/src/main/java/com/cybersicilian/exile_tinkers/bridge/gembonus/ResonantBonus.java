package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemView;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.AttributeBonus;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import dev.shadowsoffire.apothic_attributes.modifiers.StackAttributeModifiersEvent;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialManager;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * {@code exile_tinkers:resonant}: Apotheosis's attribute bonus that counts only in an item that carries Resonance
 * (#1509; docs/gemcutting-and-jewelry.md, band traits). The quartz spell gems use it for Iron's attributes, so they
 * work only in an electrum band or setting, the way Resonance parts need electrum contacts. An item carries Resonance
 * when it is in {@code #exile_tinkers:resonant_settings} or is a Tinkers build with a part of a
 * {@code exile_tinkers:resonant} material (electrum). Elsewhere the gem sets but its bonus adds nothing.
 */
public final class ResonantBonus extends AttributeBonus {
    public static final TagKey<Item> SETTINGS = TagKey.create(Registries.ITEM, ExileTinkers.id("resonant_settings"));
    public static final TagKey<IMaterial> MATERIALS = MaterialManager.getTag(ExileTinkers.id("resonant"));
    public static final Codec<ResonantBonus> CODEC = RecordCodecBuilder.create(i -> i.group(
            GemBonus.gemClass(),
            BuiltInRegistries.ATTRIBUTE.holderByNameCodec().fieldOf("attribute").forGetter(b -> b.attribute),
            AttributeModifier.Operation.CODEC.fieldOf("operation").forGetter(b -> b.operation),
            Purity.mapCodec(Codec.DOUBLE).fieldOf("values").forGetter(b -> b.values)).apply(i, ResonantBonus::new));

    public ResonantBonus(GemClass gemClass, Holder<Attribute> attribute, AttributeModifier.Operation operation,
            Map<Purity, Double> values) {
        super(gemClass, attribute, operation, values);
    }

    /** Whether the item carries Resonance: a resonant setting, or a Tinkers build with an electrum part. */
    public static boolean carries(ItemStack stack) {
        if (stack.is(SETTINGS) || com.cybersicilian.exile_tinkers.jewel.JewelTraits.isResonant(stack)) {
            return true;
        }
        if (!(stack.getItem() instanceof IModifiable) || !ToolStack.isInitialized(stack)) {
            return false;
        }
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        var materials = ToolStack.from(stack).getMaterials().getList();
        // On a gem staff only the setting conducts. The shaft can itself be electrum.
        if (com.cybersicilian.exile_tinkers.jewel.GemStaves.isStaff(stack)) {
            return !materials.isEmpty() && registry.isInTag(materials.getFirst().getId(), MATERIALS);
        }
        for (MaterialVariant m : materials) {
            if (registry.isInTag(m.getId(), MATERIALS)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void addModifiers(GemInstance gem, StackAttributeModifiersEvent event) {
        if (carries(event.getItemStack())) {
            super.addModifiers(gem, event);
        }
    }

    @Override
    public Component getSocketBonusTooltip(GemView gem, AttributeTooltipContext ctx) {
        return super.getSocketBonusTooltip(gem, ctx).copy()
                .append(Component.translatable("bonus.exile_tinkers.resonant.desc").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Codec<? extends GemBonus> getCodec() {
        return CODEC;
    }
}
