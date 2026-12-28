package com.cybersicilian.exile_core.compat;

/** Keeps a journal shot bound to its original builder even if the cannon changes sheets. */
public interface JournalShot {
    void exile$builder(String name);
}
