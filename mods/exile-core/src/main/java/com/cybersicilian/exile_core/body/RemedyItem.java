package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile.rules.body.Herbalism;
import com.cybersicilian.exile.rules.body.Herbalism.Herb;
import com.cybersicilian.exile.rules.body.Herbalism.Preparation;
import com.cybersicilian.exile.rules.body.Herbalism.Verdict;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.SkillActs;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;

/** Each preparation is one stackable item. The species survives storage and trading. */
public final class RemedyItem extends TreatmentItem {
    final Preparation form;

    RemedyItem(Properties properties, Preparation form) {
        super(properties);
        this.form = form;
    }

    static Herb herb(ItemStack stack) {
        if (!(stack.getItem() instanceof RemedyItem r)) return null;
        Herb h = HerbalPlants.byId(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("herb"));
        if (h == null) return null;
        return r.form == h.form || r.form == Preparation.DRIED && h.form != Preparation.FRESH ? h : null;
    }

    public static net.minecraft.world.item.Item[] items() { return HerbalMedicine.items(); }

    /** Tint the plant or liquid. Glass and the vessel outline keep their native colour. */
    public static int tint(ItemStack stack, int layer) {
        if (layer != 0) return -1;
        Herb h = herb(stack);
        if (h == null) return -1;
        return switch (h) {
            case GINGER, NETTLE, GOLDENROD, CINDERBLOOM, FLICKERROOT -> 0xffffbb71;
            case RIBWORT, GARLIC, HYSSOP, SUNWORT, MEADOWSWEET -> 0xfffff196;
            case LAVENDER, GHOST_FERN, NIGHTLACE, WOLFSBANE, STARWORT -> 0xffd3adff;
            case FROSTSPINE, STORMBLOOM, SNOW_GENTIAN, RAINLEAF, CHIME_LILY -> 0xff92ddff;
            case LEMONGRASS, ALOE, MINT, SPIRIT_BLOOM, WEEPWORT -> 0xff92ffbb;
            case YARROW, HIBISCUS, ROOIBOS, ELDERBERRY, GRAVEBELL -> 0xffffa2a1;
            case FOXGLOVE, DEADLY_NIGHTSHADE, HENBANE -> 0xffee619c;
            case JUNIPER, MANDRAKE -> 0xffc3d2f3;
        };
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable("exile_core.medicine." + key, args);
    }

    private static MutableComponent title(Herb h, Preparation f) { return tr("name." + f.id(), tr("plant." + h.id)); }

    @Override public Component getName(ItemStack stack) {
        Herb h = herb(stack);
        return h == null ? super.getName(stack) : title(h, form);
    }

    static void recipe(List<Component> lines, Herb h, boolean dried) {
        if (h.hazardous()) lines.add(tr("specialist").withStyle(ChatFormatting.RED));
        if (!dried && h.form != Preparation.FRESH) lines.add(tr("recipe.dried").withStyle(ChatFormatting.GRAY));
        lines.add(tr("recipe." + h.form.id()).withStyle(ChatFormatting.AQUA));
    }

    public static List<Component> notes(Herb h, int studies) {
        List<Component> lines = new ArrayList<>();
        lines.add(title(h, h.form).withStyle(ChatFormatting.GOLD));
        if (studies >= 1) lines.add(tr("effect." + h.id).withStyle(ChatFormatting.GREEN));
        if (studies >= 2) recipe(lines, h, false);
        else {
            if (h.hazardous()) lines.add(tr("specialist").withStyle(ChatFormatting.RED));
            lines.add(tr("study").withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    public static List<Component> status(BodySync s) {
        List<Component> lines = new ArrayList<>();
        lines.add(tr("load", s.load(), Herbalism.LIMIT));
        lines.add(tr("clear", Herbalism.CLEAR_SECONDS).withStyle(ChatFormatting.GRAY));
        for (Herb h : Herb.values()) if ((s.medicines() & h.bit()) != 0) lines.add(title(h, h.form));
        return lines;
    }

    private static MutableComponent warning(Verdict verdict) {
        return tr(verdict.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.RED);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        Herb h = herb(stack);
        if (h == null) return;
        if (form == Preparation.DRIED) {
            recipe(lines, h, true);
            return;
        }
        lines.add(tr("effect." + h.id).withStyle(ChatFormatting.GREEN));
        if (h.hazardous()) lines.add(tr("specialist").withStyle(ChatFormatting.RED));
        lines.add(tr("dose", h.cost(), h.duration()).withStyle(ChatFormatting.GRAY));
        if (h.family != Herbalism.Family.MILD && h.family != Herbalism.Family.VENOM)
            lines.add(tr("family." + h.family.name().toLowerCase(Locale.ROOT)).withStyle(ChatFormatting.YELLOW));
        lines.add(tr(h == Herb.FLICKERROOT ? "rescue" : "use").withStyle(ChatFormatting.GRAY));
        BodySync s = BodyClientState.get();
        Verdict check = Herbalism.assess(s.medicines(), s.load(), h);
        if (check != Verdict.READY) lines.add(warning(check));
        else if (s.load() + h.cost() >= 5) lines.add(tr("weak").withStyle(ChatFormatting.RED));
    }

    @Override protected boolean available(Player patient) { return form != Preparation.DRIED; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return form.bottled() ? UseAnim.DRINK : super.getUseAnimation(stack); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (form == Preparation.DRIED) return InteractionResult.PASS;
        return super.interactLivingEntity(stack, user, target, hand);
    }

    @Override
    protected void apply(ItemStack stack, ServerPlayer healer, ServerPlayer patient) {
        Herb h = herb(stack);
        if (h == null || h.form != form || stack.isEmpty() || !patient.isAlive() || patient.isSpectator()) return;
        if (healer != patient && h != Herb.FLICKERROOT && !patient.isShiftKeyDown()) {
            healer.displayClientMessage(tr("consent"), true);
            return;
        }
        Herbalism m = ExileBody.data(patient).medicine;
        Verdict check = Herbalism.assess(m.mask(), m.load(), h);
        if (check != Verdict.READY) {
            healer.displayClientMessage(warning(check), true);
            return;
        }
        if (!m.apply(h, herb -> HerbalCare.administer(patient, herb))) {
            Cue.no(healer, patient, Why.DONE);
            return;
        }
        if (healer != patient) Cue.show(healer, patient.position().add(0, 1, 0), stack.copyWithCount(1));
        ExileBody.feel(patient, false);
        patient.displayClientMessage(tr("taken", title(h, form), m.load(), Herbalism.LIMIT), true);
        SkillActs.treated(healer, patient, stack);
        stack.consume(1, healer);
        if (form.bottled() && !healer.isCreative()) healer.getInventory().placeItemBackInInventory(new ItemStack(Items.GLASS_BOTTLE));
    }
}
