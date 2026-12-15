# Act 1: The Tolling Ring

Opener: the Cracked Tuning Fork, struck at night. Closer: bellbronze and the Tuned Core, which open the Dissonance.
The Ring is a machine: it does not speak ([README](README.md) rule 4).

| Moment | Who | Line | Carries | Status |
| --- | --- | --- | --- | --- |
| Before the fight | Caretaker | `next.tolling_ring` (Act 0) | where and how | wired |
| The Ring falls | Caretaker, next visit | "Something sings out in the Dissonance. The ones who came back cold said it keeps hearts in hollows. Break three, and the singer comes down to see." | Act 2's boss and its call | wired (`next.splinter_matriarch`) |
| A wipe | the roster | "Everyone fell. <boss> is gone." | the summon is spent | wired (Core `bossfight`) |
| Holding bellbronze in a town with a smith | the smith, in the greeting | "That's bell metal. It rings true; tools of it hold an edge on the hard stone." | what bellbronze is for | wired (`TownChatter.scriptGreeting`, #3320) |
| First iron cast (smeltery) | a town's smith, once | "Iron from your own smeltery? Then you don't need me for nails. You'll need me for steel." | iron is self-serve now; steel is a later step | wired (`TownChatter.scriptGreeting`, once the player takes iron off a casting table or basin: `exile_tinkers` `molten.CastIron`, #3320) |
