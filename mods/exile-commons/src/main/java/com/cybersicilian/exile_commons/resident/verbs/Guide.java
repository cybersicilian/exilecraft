package com.cybersicilian.exile_commons.resident.verbs;

import com.cybersicilian.exile.rules.leads.Chapter;
import com.cybersicilian.exile.rules.leads.Lead;
import com.cybersicilian.exile.rules.leads.LeadBook;
import com.cybersicilian.exile.rules.leads.LeadProgress;
import com.cybersicilian.exile.rules.leads.Step;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.leads.ExileLeads;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Wayfinder's verb ({@code exile_commons:guide}), their Help button: names your next step. They pick the lead
 * you pinned, else the earliest open one, and say its title and the first step not yet done, holding up that step's
 * sketch.
 */
final class Guide implements Verb {
    @Override
    public Component press(Context c) {
        LeadProgress progress = ExileLeads.of(c.player());
        LeadBook book = ExileLeads.book();
        List<VerbRules.Candidate> open = new ArrayList<>();
        for (String id : progress.open()) {
            Lead lead = book.lead(id);
            if (lead == null || LeadBook.next(progress, lead) < 0) continue;
            Chapter chapter = book.chapter(lead.chapter());
            open.add(new VerbRules.Candidate(id, chapter == null ? Integer.MAX_VALUE : chapter.act(), lead.order()));
        }
        Lead lead = VerbRules.nextLead(open, progress.pinned()).map(book::lead).orElse(null);
        if (lead == null) return Component.translatable("exile_commons.verb.guide.none");
        Step step = lead.steps().get(LeadBook.next(progress, lead));
        ItemStack sketch = sketch(step);
        if (!sketch.isEmpty()) Cue.show(c.player(), c.entity().blockPosition().above(2), sketch);
        return Component.translatable("exile_commons.verb.guide.step", Component.translatable(lead.title()),
                Component.translatable(step.text()));
    }

    /** The step's sketch: its icon, else its match when that names an item. */
    private static ItemStack sketch(Step step) {
        String id = step.icon() != null ? step.icon() : step.match();
        ResourceLocation rl = id == null ? null : ResourceLocation.tryParse(id.split("\\|")[0].trim());
        if (rl == null) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(rl).filter(i -> i != Items.AIR).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }
}
