package com.cybersicilian.exile_core.multiblock.service;

import net.minecraft.network.chat.Component;
import com.cybersicilian.exile_core.compat.jade.LookAtTable;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

/** Inspection shares the live link, missing-part hints and the player's usual
 * comprehension. Incomplete optional courses must never count as refusals. */
final class YardReadout {
    private YardReadout() {}

    static boolean show(ServerPlayer who, ServiceLink link, ServiceBook.Module module,
                        ServiceYards.Plan plan, MutableComponent text) {
        var level = who.serverLevel();
        var fit = ServiceYards.installed(level,link);
        if (!fit.built() && fit.next() == null) return false;
        int line = LookAtTable.rules().match("exile_core:service_yard");
        boolean reads = line >= 0 && LookAtTable.known(who).get(line);
        boolean loaded = fit.next() == null || level.isLoaded(fit.next().at(link));
        long ticks = ServiceBoost.remaining(level,link,module);
        var core=ServiceLink.id(level.getBlockState(link.core()));
        var base=ServiceLink.tier(level,link.core());
        var rating=YardRating.forCore(link.host(),core,base,module,plan.sections(),ticks>0);
        var actual=ServiceLink.effectiveTier(base,fit,ticks>0);
        var measure=rating.measure();
        double amount=measure.amount(module.at(actual).effect());
        int count=fit.built()?fit.sections():-1;
        boolean full=loaded && amount>=rating.ceiling();
        boolean canGrade=rating.upgrade(count);
        boolean canGrow=rating.next(count,fit.upgraded())>=0;
        // The number of fitted courses and the installed grade are physical facts.
        // Neither is reduced just because a different core could use fewer parts.
        text.append(plan.name());
        if(fit.built() || !full)text.append(status(fit,fit.upgraded() || canGrade,loaded));
        if(reads && loaded)text.append("  ").append(measure.title()).append(" "+measure.figure(amount));
        if(full)text.append("  ").append(Component.translatable("exile_core.service.limit"));
        if(ticks>0)text.append(" ↑ "+((ticks+19)/20)+"s");

        if (fit.next() != null && loaded && !full && canGrow) {
            var at = fit.next().at(link);
            var choices = fit.next().choices().options();
            // If the existing courses are high, offer choices which preserve
            // the installed grade. Lower alternatives remain legal in the book.
            if(fit.upgraded() && fit.next().key().equals(plan.sections().role()))
                choices=choices.stream().filter(plan.sections().high()::contains).toList();
            var options = items(choices);
            if (options.length == 0) Cue.mark(who,at);
            else if (fit.built()) {
                Cue.glance(who,at,Cue.Gauge.FILL,fit.sections() / (double)fit.maximum(),options);
            } else if (level.getBlockState(at).canBeReplaced()) Cue.want(who,at,options);
            else Cue.no(who,at,Why.PLACE,options);
        }
        if (reads && loaded && !full && canGrade && fit.built() && !fit.upgraded()) {
            var low = firstSwap(plan,fit,c -> {
                var pos = c.at(link);
                return level.isLoaded(pos) ? ServiceLink.id(level.getBlockState(pos)) : null;
            });
            if (low != null) {
                var high = low.choices().options().stream().filter(plan.sections().high()::contains).toList();
                var options = items(high);
                if (options.length != 0) Cue.show(who,low.at(link),options);
            }
        }
        return true;
    }

    static String status(ServiceYards.Installed fit, boolean graded, boolean loaded) {
        if (!fit.built()) return loaded ? "  !" : "  ?";
        return "  ✓" + (fit.maximum() == 0 ? "" : " +" + fit.sections() + "/" + fit.maximum())
                + (graded ? fit.upgraded() ? " ◆" : " ◇" : "") + (loaded ? "" : " ?");
    }

    /** A partly fitted course is excluded from both the boost and swap hints. */
    static ServiceYards.Cell firstSwap(ServiceYards.Plan plan, ServiceYards.Installed fit,
                                        Function<ServiceYards.Cell, ResourceLocation> read) {
        var rules = plan.sections();
        if (!fit.built() || fit.upgraded() || rules.high().isEmpty()) return null;
        for (int n = 0; n <= fit.sections(); n++) {
            var course = n == 0 ? plan.cells() : rules.courses().get(n - 1);
            for (var cell : course) if (rules.role().equals(cell.key())) {
                var id = read.apply(cell);
                if (cell.choices().accepts(id) && !rules.high().contains(id)) return cell;
            }
        }
        return null;
    }

    private static ItemStack[] items(List<ResourceLocation> ids) {
        return ids.stream().map(BuiltInRegistries.BLOCK::get).filter(b -> b != Blocks.AIR)
                .distinct().map(ItemStack::new).filter(s -> !s.isEmpty()).limit(8).toArray(ItemStack[]::new);
    }
}
