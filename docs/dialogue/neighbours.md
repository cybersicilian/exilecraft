# Wake Hall and the neighbours

[Survival check #3702](https://github.com/cybersicilian/exilecraft/issues/3702) remains open. These are the source rules for the next matching pack. Check a new world and a returning character.

## Entering the conversation

* In the Wake Hall choose **Where do I start?**. The Caretaker checks this character’s first missing Landfall mark, including alternate credit. Its home answer uses the character’s own recorded home. It gives coordinates only for the same dimension. The existing spares page owns every transfer.
* Ask a willing adult **How’s the town?** in the ordinary talk box. Follow the trade, the current act, the next tier, language practice or a local job. The speaker’s everyday services return in one choice. A held conversation, such as a witness stopping the player, keeps precedence.
* The 28 professions, guard, lamplighter and a fallback resident each have a first greeting, a return greeting and a friendly return, then three questions with one follow-up each. Familiarity is recorded per character and trade. Friendly standing is checked against this individual. The act branch is personal and can only name the current act through First Spark. Neither branch awards a mark.
* All new scripts use the existing translation keys, dialogue reader and talk stages. There are 465 distinct written replies across 31 role trees, four route trees and the new Caretaker branch. That count excludes labels, random frames, live reports, the 36 practice sentences, tips and all language variants.

## Working through a town problem

1. Ask about growth. The count names the next tier and missing features. Ask which blocks count to see examples from the current server’s town feature tags.
2. Ask who can move in. A free bed in a shared bedroom will not do. With a free bedroom, a specialist may arrive first. An unfilled core work site can then attract its founder before the ordinary mood and food checks. Advice makes no promise about who arrives.
3. In town, open the stores. The first shelf leads with last day’s shortages and the speaker’s usual product. Inspect the trade behind a good to see room, reserved posts, staff and market inputs. Follow an input to its own shelf. The market can track partial units. The row shows whole units. Production is an estimate, since a task may also need a station, district or tool.
4. The charter holder and their house can set a shipment floor above target, hold the entire good or restore ordinary exports. The suggested floor rounds the usual target up, then adds a day of use rounded up, with at least one extra unit. These choices affect exports. They do not freeze consumption, give out stock or change the Command Post’s staff book.
5. Open builders’ orders to inspect an existing, funded request. Only an explicit sale transfers ordinary unlocked goods and payment. If another carrier got there first or the offer changed, read the board again. Guests can help. Staffing, job restrictions, plans and construction remain at the Command Post.

## Listening

The first lesson takes the speaker’s profession and actual birth or home tongue. Hear the word and its common meaning, pick it out of a sentence, and choose from three different sounding nouns. A correct or missed answer gives the meaning and a practical tip. Repeat, try a different word blind or continue through the 36 lessons. Speaker changes invalidate stale language choices.

Short listening drills use subject, verb and object in the order in each grammar under `tools/conlang/tongues`. `Tongue.word` coins the words. In a tongue without a drill grammar, practise a single word. This adds no regional spawns or interface locales. The normal speech timer and interpreter remain in force. Practising a word deliberately preserves its sound even when fluent.

## Editing and checking

* Author the conversations in `tools/dialogue/neighbours/{fields,shops,square}.py`. Each exchange has a question, answer, follow-up and second answer. Edit `roads.py` for act topics and `landmarks.py` for one hint per stable route id. The order comes from `tools/stages/spine.json`. Edit `lessons.py` for vocabulary or `ui.py` for town controls.
* Run `python3 -B tools/dialogue/neighbours/build.py` after edits. The native trees, drill table and two flat language resources in Legends are generated. The Caretaker tree and its extra language keys in Frontier are hand-authored. The files use separate resource namespaces so they can be reloaded alongside existing translations.
* `Dialogues.visit` embeds a pure node in another menu. Its host supplies the live facts, navigation and one-use buttons. The service rechecks listener, speaker, town, position, privileges and current offer. Existing `BuildAsks` prices and settles orders. No new packet format or player save schema is needed.

```sh
python3 -B tools/dialogue/neighbours/build.py --check
python3 -B -m unittest discover -s tools/dialogue/neighbours
python3 -B -m unittest discover -s tools/advancements -p 'test_landfall*.py'
python3 -B tools/advancements/walk.py --quiet
```

## Private alpha check · 27 December 2026

Content `aefaf894a4` is in the paired alpha at `44f91ba79`. Its 8 Java classes and 41 resources matched between the shared client overrides and the dedicated server. The packaged chapter files include 25, 24, 26 and 24 route marks. The game parser checked 36 trees, reached 295 nodes and followed 2,099 choices across test states. The word engine rendered 432 sentences and 108 single words across the 15 definitions.

Five Minecraft GameTests passed in one fresh NeoForge development world with the already compiled code. The run enabled namespaces `exile_legends,exile_commons` and selected `EXILE_GAMETEST_BATCHES=legends_neighbours,commons_build_orders`. Three cases use `NeighbourTalkGameTest` and two use `BuildAsksGameTest`.

* Different listeners, returning and Friendly replies, a follow-up, right and wrong answers, changed tongue and profession, and child exclusion.
* Bedroom versus bed, staffing, feature advice, visitor access and reserve changes including stale choices.
* Two sellers, one paid order and replay of a spent button.
* Meal and freight limits, then two carriers competing for one funded order.

The test fixtures use mock players and controlled building demand. A full pack, two real logins and a restart are separate checks. See the [99-step field guide](http://exo/office/o-c1b2032003f6) and [dialogue and listening book](http://exo/office/o-769f42c51b43).

## Survival acceptance

Run `WakeSparesGameTest` in Frontier with the next game test pass. In Survival have two players ask the Caretaker about different personal marks, then claim the same donated blade. Check the original item reaches exactly one player. Run a funded order with a staffed building, a visitor and the charter holder. Confirm old and new characters can use ordinary shops, that speech still teaches through the usual cooldown, and that a saved hold, a paid delivery and a second listener’s independent marks survive a restart.
