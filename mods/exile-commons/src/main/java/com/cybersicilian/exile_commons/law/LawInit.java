package com.cybersicilian.exile_commons.law;

import net.neoforged.bus.api.IEventBus;

/**
 * Crime and law in Exile Commons (docs/crime/README.md, #1427): one entry for its parts, each in its own package.
 * Each part registers its own events, talk topics and GameTests from its {@code init}.
 */
public final class LawInit {
    private LawInit() {}

    public static void init(IEventBus modBus) {
        Law.init(modBus);                                                    // the law core: ownership, witnesses, heat
        com.cybersicilian.exile_commons.law.watch.Watch.init(modBus);        // guards, fines, the cell
        com.cybersicilian.exile_commons.law.fence.Fences.init(modBus);       // fences and the stores' side of stolen goods
        com.cybersicilian.exile_commons.law.contraband.DeadDrops.init();     // Dead Drop and Smuggler's Cove (#2720)
        LawPerks.init();                                                     // Lying's and Fencing's perks (#2629)
        CrimePerks.init();                                                   // Bribery's and Intimidation's perks (#1501)
        YardTheft.init(modBus);                                              // a town's yard carts are the town's (#1860)
        Rustling.init(modBus);                                               // a town's livestock is the town's (#1501)
        Forgery.init(modBus);                                                // forged papers, shown at a guard's stop (#1501)
        com.cybersicilian.exile_commons.law.talk.LawTalk.init(modBus);       // talking to witnesses and townsfolk
    }
}
