# Talking with townsfolk

Ian, 2026-12-11: "We also need vastly more dialogue options." The talk box (Exile Core `cue/Talk`, Terraria style)
already held Shop, a specialist's verb, Commissions, errands, Rent, a room offer, Happiness, dialogue-tag asks
(`TaggedTalk`), lessons, hiring, the Scribe, the law's and the watch's replies, and Exile Legends' chat, town, work,
news, family and courting. Conversation now sits behind one button, **Talk a while**, so the everyday row keeps room
(the box shows at most 18 buttons). It opens a row of topics that stays up after each answer until **Back**.

Every answer is said by the person in the box, from what is true in their town right now; nothing is shown as a figure
or as screen text (docs/diegetic-tells.md). Code: `exile_commons` `world/TownChatter`, `world/TownTopics`; line counts
in `town/ChatterLines` and `town/TopicLines`, checked against the lang file by `TownTopicsTest`.

| Topic | Who | What they say, from what |
| --- | --- | --- |
| How's your work? | everyone | Four lines a trade (42 trades), the old topic |
| Who lives here? | everyone | Two neighbours about now, by name |
| How's the weather? | everyone | Four lines for clear, rain, storm and night |
| Any advice? | everyone | Sixteen pieces of advice about the town's systems |
| How's business? | shopkeepers, grown | Their product's stock against the town's want (plenty, some, low, out), whether the treasury can pay for their inputs, whether their shop room is their own |
| Tell me about yourself. | everyone | Their skill (apprentice, journeyman, master), founder or settled, their room, their mood; children say children's things |
| Heard any gossip? | everyone | One grown neighbour, by name if about, else by trade: fond of you or sour on you (their regard), miserable or joyful, without a room, can't abide a neighbour's trade (`Affinities`), rich or broke (purse), master of their trade, a founder |
| What do you make of me? | everyone | Their regard for your character (hostile to devoted, or a stranger's reserve), then the town's standing |
| What does the town need? | grown | The town's two worst shortages (`TownWants.shortages`, what errands ask for), and an input their own trade lacks |
| Tell me about this place. | everyone | Hamlet, village, town or city, its name and how many live there |
| Pay a compliment | everyone | Once a day each: a point of regard from someone at least neutral and not miserable; brushed off otherwise |

**Greetings** know the speaker: a stranger's hello on first meeting, else their regard when it is more or less than
neutral, else now and then their mood when it shows, else the hour (morning, day, evening, night); one time in five the
old four. Specialists keep their own greetings.

Lines are lang keys `exile_commons.topic.<topic>.<shade>.<n>`; add a shade's lines and its count in `ChatterLines`
together. Exile Legends' talk (`talk/TalkActions`) adds its own buttons beside these through `TownTopics.register`.
