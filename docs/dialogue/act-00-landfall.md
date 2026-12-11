# Act 0: Landfall

Opener: waking in the pod. Closer: copper sings (the Cracked Tuning Fork), which opens the Tolling Ring
([progression/acts/act-0-landfall.md](../progression/acts/act-0-landfall.md)). Rules: [README](README.md).

| Moment | Who | Line | Carries | Status |
| --- | --- | --- | --- | --- |
| Out of the pod | Caretaker | "There you are. Awake. Good." | someone here answers questions | wired (`caretaker.talk.greet`) |
| First talk | Caretaker | "You are awake. Good." Then: who it is, where this is, the way out ("The big door, then up. Mind the stair."), the others ("They went out the south door, into the cold."), what is below | the way out; that the Foundry below is shut | wired (tree `caretaker`) |
| What now | Caretaker, "What is still out there?" | "The artificers hung a great bell over their towers on the high ground. It fell. They said a cracked fork, struck under a clear night, would call it down to listen." | where Act 1's boss is and how it is called | wired (`next.tolling_ring`, until `boss/tolling_ring`) |
| First death | Caretaker | "In the pod and out again. That makes %s. I put the number on the glass." / "I died out there." "I know. You came back in cold, so I wiped the glass and put up a %s." | the Iteration counter, and that the pod keeps you | wired |
| First town met | townsperson | a stranger's hello the first time, then their regard or mood | where you stand with them | wired (`TownChatter.greeting`) |
| A shop is empty | keeper | why: out of their product, no coin to buy inputs, no shop room | what to bring or build | wired (`TownChatter.whyEmpty`) |
| A stranger's tongue | townsperson of another people, unnoticed | one of their people's mutters, in their tongue | true advice about that people (what sickens them, what they need) | wired (tongue `mutters`) |
| First roof | no speaker | the home score counts the room (Ledger) | | no line: a roof isn't a conversation |
| Copper sings | the tuner's log (a book in the Cant) at a tuning tower | the fork and the clear sky | how to call the Ring | wired (landmark book, #1725) |

Script ([#3320](https://github.com/cybersicilian/exilecraft/issues/3320)):

| Moment | Who | Line | Carries |
| --- | --- | --- | --- |
| First Blood Moon survived, back in town | the nearest townsperson, once | "You were out in that? The red nights bring more of them, and stronger. Next time, be under a roof." | blood moons are a recurring danger; shelter |
| Turning (first water wheel) | a town's miller, first visit after | "A wheel of your own? Bring me grain; a millstone grinds it faster than my arms." | the millstone's job |
