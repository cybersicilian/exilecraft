package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.Treatments.Treatment;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * A bandage or a splint (Design tab: The body, "Treated by"). No screen: hold use to dress the part that most needs
 * it, or use it on a friend to dress theirs. Treating trains Warding (#915), more on a friend; making it trains its own
 * skill.
 * <p>Warding's <b>Splint Self</b> puts your own splint on in half the time; its <b>Field Surgeon</b> dresses a second
 * part of an ally's in the same go (#2421).
 */
public final class TreatmentItem extends Item {
    private static final int USE_TICKS = 40;
    public static final String SPLINT_SELF = "warding.splint_self", FIELD_SURGEON = "warding.field_surgeon";
    private final Treatment treatment;

    public TreatmentItem(Properties properties, Treatment treatment) {
        super(properties);
        this.treatment = treatment;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!ExileBody.present()) return InteractionResultHolder.pass(player.getItemInHand(hand));
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        if (treatment != Treatment.SPLINT || !(entity instanceof Player player)) return USE_TICKS;
        boolean quick = player instanceof ServerPlayer server
                ? com.cybersicilian.exile_core.skills.ExileSkills.has(server, SPLINT_SELF)
                : player.isLocalPlayer() && com.cybersicilian.exile_core.skills.FightSync.clientHas(SPLINT_SELF);
        return quick ? USE_TICKS / 2 : USE_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.BOW; }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) apply(stack, player, player);
        return stack;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player user, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Player)) return InteractionResult.PASS;
        if (user instanceof ServerPlayer healer && target instanceof ServerPlayer patient) apply(stack, healer, patient);
        return InteractionResult.sidedSuccess(user.level().isClientSide());
    }

    private void apply(ItemStack stack, ServerPlayer healer, ServerPlayer patient) {
        Optional<BodyPart> part = ExileBody.treatNeediest(patient, treatment);
        if (part.isEmpty()) {
            Cue.no(healer, patient.position().add(0, 1, 0), Why.DONE);
            return;
        }
        ExileHints.fire(healer, "exile_core:limb_treated", stack);   // the progression's "Patched up"
        com.cybersicilian.exile_core.event.SkillActs.treated(healer, patient, stack);   // before the last one is used up
        stack.consume(1, healer);
        if (healer != patient && com.cybersicilian.exile_core.skills.ExileSkills.has(healer, FIELD_SURGEON)) ExileBody.treatNeediest(patient, treatment);
        if (healer != patient) com.cybersicilian.exile_core.skills.SoothePerks.healed(healer, patient);   // Warding's Soothe (#2421)
        // the wrap goes on: a soft cloth sound; the part shows bandaged or splinted on the patient's body figure
        patient.level().playSound(null, patient.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 1.2f);
    }
}
