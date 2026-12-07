# Niche skills: wave 10 (Commanding)

Ian, 2026-12-03: "we should have a Commanding skill that affects Command Post, etc."
([#1951](https://github.com/cybersicilian/exilecraft/issues/1951)). One new skill. Same rules and
format as [wave 1](skills-niche.md). The Command Post plan already says the pack's acts and skills are the post's
progression, not a tech tree ([command-post-rts.md](../plans/command-post-rts.md) §6); this is that skill.

**Its one verb is directing others from the post.** The neighbours keep theirs: Watchkeeping stands the watch and spots
raids, Coaching helps allies fighting beside you, Middle Management pays station workers, Siegecraft crews turrets by
hand. "Under your orders" means a unit whose standing order you gave last (Command's `Order.by`), so the skill follows
the orders even after you step off the post.

Every unlock, perk and bonus acts (exile-command `skill/Commanding`, `compat/CoreSkills`). Read the Raid shows on the
weak-points layer (#1908). Without Exile Core the post works as before, with no skill. Ian kept every piece as drawn
when he reviewed them by cards on 2026-12-03, and added plans raised and battles seen out to what trains it.

### Commanding

- **Line:** "New skill: Commanding. You pointed at a hill from a tower, and somebody walked up it. Power is strange."
- **Trained by:** foes that fall to units under your orders, more for a raider (`exile_command:order_kill`; only
  hostile mobs and raiders count, so it can't be farmed on livestock); each block a builder raises from a plan you drew
  at the post (`plan_raised`); and a battle in your town that ends while you're at its post, more for more hostiles
  felled in it, by anyone, up to five (`battle_held`; a bell rung for nothing trains no one). The rows are in
  `act_xp/command.json`.
- **Unlocks:** 20 Read the Raid: the post's weak-points layer marks what each kind of raider goes for on the side they
  strike. 45 Runners: your orders reach your units out of sight, as long as they stand on the town's land. 70 Rally
  Cry: ring an alarm bell yourself, and every guard and unit under your orders within 32 blocks hits harder and moves
  faster for 30 seconds, once every five minutes. 99 Veterans: a unit under your orders that kills a raider gains a heart
  of health for good, up to five.
- **Branch, Field Command:** 15 Double Time (units you send to a spot run there) · 30 Steady Ranks (units under your
  orders can't be knocked back) · 50 Pay Parade (on a payday you spend at their town's post, squads take a quarter less
  pay) · 70 Second Wind (a unit under your orders that kills a foe heals two hearts) · 90 Not Today (once every five
  minutes, a unit under your orders that would die is left at one heart).
- **Bonus:** +30% harm dealt by units under your orders; −20% harm taken by units under your orders.

## Where it acts

| Piece | Hook |
| --- | --- |
| Training, Second Wind, Veterans | `Commanding` on a living death: the killer is a unit with an order, its giver online |
| Plans raised | `role/PlanBook` remembers who drew each plan (saved); `role/work/Mender.place` trains them as it raises one |
| Battles seen out | `post/Alarms.move` tells `Commanding.alarmMoved`; hostiles felled in a town at battle are counted until it ends |
| Both bonuses, Not Today | `Commanding` on incoming damage: the attacker's or the victim's order names the giver |
| Steady Ranks | `Commanding` on knockback |
| Rally Cry | `Commanding` on a right click on an alarm bell |
| Runners | `order/Orders.units`: a unit out of sight still counts when it stands on the town's land |
| Double Time | `order/Combat.walk`: every walk to an order's spot (a move, a patrol, a hold, a volley's stand, a shield-wall slot) paths at 1.3x |
| Pay Parade | `squad/Payday`: a quarter off the pay when a commander with the perk has the town's post open |
| Read the Raid | `net/DefenceView.forCommander`: each send leaves the raiders' aims off below 20 (views are shared per post, so it filters at send) |

Each check is a map lookup on the order's giver, made when the event fires, so the skill costs nothing per tick.
