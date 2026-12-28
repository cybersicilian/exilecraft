package com.cybersicilian.exile.compat;

import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectIterators;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/** Start small but preserve the default FastUtil probing and traversal order before the second distinct contact. */
public final class ParticleContacts<T> extends ObjectOpenHashSet<T> {
    public ParticleContacts() { super(0); }

    @Override public boolean add(T contact) {
        if (size() == 1 && !contains(contact)) ensureCapacity(DEFAULT_INITIAL_SIZE);
        return super.add(contact);
    }

    @Override public ObjectIterator<T> iterator() {
        return isEmpty() ? ObjectIterators.emptyIterator() : super.iterator();
    }
}
