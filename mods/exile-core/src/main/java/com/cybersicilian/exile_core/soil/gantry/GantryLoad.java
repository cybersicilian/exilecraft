package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.TransferShelf;

/** Preserve the source key and harvest-only receipt semantics. */
final class GantryLoad extends TransferShelf {
    static final String KEY = "gantry_load";

    GantryLoad(FormedMachine m) { super(m, KEY); }

    static boolean pending(FormedMachine m) { return pending(m, KEY); }
}
