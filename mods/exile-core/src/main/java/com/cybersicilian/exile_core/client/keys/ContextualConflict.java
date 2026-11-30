package com.cybersicilian.exile_core.client.keys;

import com.cybersicilian.exile.rules.keys.KeyCondition;
import com.cybersicilian.exile.rules.keys.KeyRules;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;

/**
 * The conflict context Exile Core puts on every key binding. It keeps the mod's own context (in game, in a screen,
 * everywhere) and adds the pack's rule: the binding is live only while its own context is, and only while it wins
 * its key ({@link KeyContexts}). Two bindings on one key are shown as a conflict in Controls only when the rules can't
 * tell them apart: same priority and conditions that can hold at once.
 */
final class ContextualConflict implements IKeyConflictContext {
    final String binding;
    final IKeyConflictContext original;
    KeyRules.Rule rule;

    ContextualConflict(String binding, IKeyConflictContext original, KeyRules.Rule rule) {
        this.binding = binding;
        this.original = original;
        this.rule = rule;
    }

    int priority() {
        return rule == null ? 0 : rule.priority();
    }

    KeyCondition when() {
        return rule == null ? KeyCondition.ALWAYS : rule.when();
    }

    @Override
    public boolean isActive() {
        return original.isActive() && KeyContexts.wins(binding);
    }

    @Override
    public boolean conflicts(IKeyConflictContext other) {
        if (!(other instanceof ContextualConflict o)) return original.conflicts(other);
        boolean contextsOverlap = original.conflicts(o.original) || o.original.conflicts(original);
        return contextsOverlap && priority() == o.priority() && !KeyCondition.disjoint(when(), o.when());
    }

    @Override
    public String toString() {
        return original + (rule == null ? "" : " p" + rule.priority());
    }
}
