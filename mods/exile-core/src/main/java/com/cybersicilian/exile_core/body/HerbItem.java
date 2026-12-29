package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Ordinary alchemy stock, also usable without a cauldron or a limb backend. */
public final class HerbItem extends TreatmentItem {
    private final Sickness illness;
    private final Item source;

    public HerbItem(Properties properties, Sickness illness, Item source) {
        super(properties);
        this.illness = illness;
        this.source = source;
    }

    @Override
    protected boolean available(Player patient) {
        if (patient.level().isClientSide()) {
            BodySync state = BodyClientState.get();
            return (state.sick() & (1 << illness.ordinal())) != 0 && !state.relieved(illness);
        }
        var sick = ExileBody.data(patient).sicknesses();
        return sick.active(illness) && !sick.relieved(illness);
    }

    @Override
    protected void apply(ItemStack stack, ServerPlayer healer, ServerPlayer patient) {
        if (stack.isEmpty() || !ExileBody.data(patient).sicknesses().relieve(illness)) {
            Cue.no(healer, patient, Why.DONE);
            return;
        }
        ExileBody.feel(patient, false);
        if (healer != patient) Cue.show(healer, patient.position().add(0, 1, 0), stack.copyWithCount(1));
        com.cybersicilian.exile_core.event.SkillActs.treated(healer, patient, stack);
        stack.consume(1, healer);
    }

    public Component found() {
        return Component.translatable("exile_core.herb.found", source.getDescription());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("exile_core.herb." + illness.id()).withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("exile_core.herb.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.herb.once").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("exile_core.herb.tonic").withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("exile_core.herb.grind").withStyle(ChatFormatting.AQUA));
        lines.add(found().copy().withStyle(ChatFormatting.GRAY));
    }
}
