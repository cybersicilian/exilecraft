package com.cybersicilian.exile_core.compat.jade;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.larder.ChamberRacks;
import com.cybersicilian.exile_core.food.larder.CuringChamber;
import com.cybersicilian.exile_core.food.larder.CuringRack;
import com.cybersicilian.exile_core.food.larder.LarderBlock;
import com.cybersicilian.exile_core.food.larder.LarderBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedBlock;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.TooltipPosition;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

/**
 * How far each hook's cure has got, on the look-at panel (#2363 item 3): looking at a larder, or at one chain of a
 * formed curing chamber, shows one row of marks, one per filled hook: the cut's own icon, then its cool days over the
 * cool days of its next step ({@code 2/3d}: the cure; {@code 5/10d}: the next aged grade, with the Curing Chamber perk).
 * A cut with no step left shows its days alone; a cured one is green. The figures come from the server, so they are
 * today's and fit the looker's perk. Jade alone loads this class, so the pack runs without Jade.
 */
@WailaPlugin
public final class CuringJade implements IWailaPlugin {
    static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "cure");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Marks.INSTANCE, LarderBlock.class);
        registration.registerBlockDataProvider(Marks.INSTANCE, FormedBlock.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Marks.INSTANCE, LarderBlock.class);
        registration.registerBlockComponent(Marks.INSTANCE, FormedBlock.class);
    }

    enum Marks implements IBlockComponentProvider, StreamServerDataProvider<BlockAccessor, List<CuringRack.Mark>> {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            decodeFromData(accessor).ifPresent(marks -> {
                IElementHelper h = IElementHelper.get();
                boolean first = true;
                for (CuringRack.Mark m : marks) {
                    if (first) tooltip.add(h.item(m.item(), 0.5f));
                    else {
                        tooltip.append(h.spacer(4, 0));
                        tooltip.append(h.item(m.item(), 0.5f));
                    }
                    first = false;
                    tooltip.append(h.spacer(1, 0));
                    tooltip.append(h.text(figure(m)));
                }
            });
        }

        private static Component figure(CuringRack.Mark m) {
            Component c = m.next() > 0
                    ? Component.translatableWithFallback("exile_core.jade.cure.step", "%s/%sd", m.days(), m.next())
                    : Component.translatableWithFallback("exile_core.jade.cure.days", "%sd", m.days());
            return m.cured() ? c.copy().withStyle(ChatFormatting.GREEN) : c;
        }

        @Override
        @Nullable
        public List<CuringRack.Mark> streamData(BlockAccessor accessor) {
            if (!(accessor.getPlayer() instanceof ServerPlayer p)) return null;
            boolean perk = ExileSkills.has(p, CuringRack.CURING_CHAMBER);
            CuringRack rack = accessor.getBlockEntity() instanceof LarderBlockEntity larder ? larder.rack()
                    : FormedParts.master(accessor.getLevel(), accessor.getPosition())
                    .filter(m -> CuringChamber.ID.equals(m.definition()))
                    .map(m -> ChamberRacks.read(m.data(), accessor.getLevel().registryAccess()).at(accessor.getPosition().subtract(m.controllerPos())))
                    .orElse(null);
            if (rack == null) return null;
            List<CuringRack.Mark> marks = rack.marks(perk);
            return marks.isEmpty() ? null : marks;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, List<CuringRack.Mark>> streamCodec() { return CuringRack.Mark.LIST; }

        @Override
        public ResourceLocation getUid() { return UID; }

        @Override
        public int getDefaultPriority() { return TooltipPosition.BODY; }
    }
}
