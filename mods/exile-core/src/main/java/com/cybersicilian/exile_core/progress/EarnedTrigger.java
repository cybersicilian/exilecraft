package com.cybersicilian.exile_core.progress;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.EntityPredicate;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code exile_core:earned}: met when the player has every advancement named ({@code "any": true}: one of them). It
 * carries a node's {@code after}, an act root's opening (the previous act's root and required nodes) and {@code advancement}
 * steps. Checked when any advancement is earned, on login and every two seconds. A name the server doesn't know (its
 * mod isn't loaded, so its node was dropped) never blocks: it counts as met, as a missing lead never blocked a Lead.
 * Under {@code any} only names the server knows can meet it; when it knows none of them (every way was dropped with its
 * mod, as a core route step's three ways are in a run without Tinkers and Hexalia) there is nothing to do and it is
 * met, by the same rule. An act root also names the previous act's root, so acts open in order even where a missing
 * mod dropped every required node of an act.
 */
public final class EarnedTrigger extends SimpleCriterionTrigger<EarnedTrigger.Instance> {
    public record Instance(Optional<ContextAwarePredicate> player, List<ResourceLocation> advancements, boolean any)
            implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<Instance> CODEC = RecordCodecBuilder.create(i -> i.group(
                EntityPredicate.ADVANCEMENT_CODEC.optionalFieldOf("player").forGetter(Instance::player),
                ResourceLocation.CODEC.listOf().fieldOf("advancements").forGetter(Instance::advancements),
                Codec.BOOL.optionalFieldOf("any", false).forGetter(Instance::any)
        ).apply(i, Instance::new));

        boolean met(ServerPlayer player) {
            if (advancements.isEmpty()) return true;
            boolean anyKnown = false;
            for (ResourceLocation id : advancements) {
                boolean known = player.server.getAdvancements().get(id) != null;
                if (!known) continue;
                anyKnown = true;
                boolean has = Progress.has(player, id);
                if (any && has) return true;
                if (!any && !has) return false;
            }
            return !any || !anyKnown;
        }
    }

    @Override
    public Codec<Instance> codec() { return Instance.CODEC; }

    public void check(ServerPlayer player) { trigger(player, inst -> inst.met(player)); }
}
