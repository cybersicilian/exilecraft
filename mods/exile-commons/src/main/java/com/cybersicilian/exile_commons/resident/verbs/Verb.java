package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/**
 * A specialist's one verb besides keeping shop, as a button in their talk box (Terraria's Nurse has Heal, the Angler
 * Quest): the Wayfinder names your next step, the Mender heals for coin. A specialist's JSON picks a verb by id and
 * sets it up ({@link ResidentDefinition.VerbSpec}).
 */
public interface Verb {
    /** One talk with a specialist. */
    record Context(ServerPlayer player, ServerLevel level, SettlementData.Town town, Townsperson person,
                   TownspersonEntity entity, ResidentDefinition definition, ResidentDefinition.VerbSpec spec) {
        /** What the player holds that {@code wanted} accepts, main hand first; empty when neither hand does. */
        public ItemStack holding(Predicate<ItemStack> wanted) {
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack stack = player.getItemInHand(hand);
                if (!stack.isEmpty() && wanted.test(stack)) return stack;
            }
            return ItemStack.EMPTY;
        }

        /** A key in the town's daily tally ({@code waresSold}) for this verb, per player when {@code perPlayer}. */
        public String tally(boolean perPlayer) {
            town.rollWares(town.settlement.day);
            return "verb:" + person.specialist + (perPlayer ? "#" + Characters.id(player) : "");
        }

        public int used(String key) { return town.waresSold.getOrDefault(key, 0); }

        public void use(String key) { town.waresSold.merge(key, 1, Integer::sum); }
    }

    /** The button's label: {@code exile_commons.verb.<path>.button} unless a verb draws its own. */
    default Component label(Context c) {
        return Component.translatable("exile_commons.verb." + c.spec().id().substring(c.spec().id().indexOf(':') + 1) + ".button");
    }

    /** Items drawn after the label (the Mender's fee in coins); none by default. */
    default List<ItemStack> icons(Context c) { return List.of(); }

    /** The mark over their head for this player: a quest open today, or one the player can hand in now. */
    default Marks.Mark mark(Context c) { return Marks.Mark.NONE; }

    /** The button was pressed: do the verb and say what comes of it; null to close the box. */
    @Nullable
    Component press(Context c);

    default Talk.Option button(Context c) { return new Talk.Option(Verbs.BUTTON, label(c), icons(c)); }
}
