# Wake Hall and the neighbours

[Survival check #3702](https://github.com/cybersicilian/exilecraft/issues/3702) remains open. These are the source rules for the next matching pack. Check a new world and a returning character.

## Diary

Press **J** and open **Diary**. Select a line on the left to read it on the right. Each list keeps its own search while the book is open. Use **Ctrl+F** to search, **Tab** to switch lists, **↑ / ↓** to change selection and **Page Up / Page Down** to read a long entry.

* **Quests** puts work ready to hand in first. Follow the red name to the person who asked. A board job can have a destination without a named contact.
* **People** shows the most recent meetings first. Search for a name, trade, town or phrase you remember. The book filter shows questgivers. A meeting records where the person was when you spoke. They may have moved since then. Follow a job title to its current step or receipt.
* **History** holds dated notes, completed favours, errand receipts and places. Select a place to open Places. The feather narrows the list to finished work.
* **Hints** keeps the hints you’ve seen, even after you clear the small tab on the HUD.

A flag marks work in progress, a red seal marks a hand-in, a bent arrow marks a follow-up and a green check marks completed work. Click the portrait or the red name on a quest to open the giver’s page. A request you heard from that person under the same favour title appears below the objective.

In **People**, the small flag marks a questgiver. The language symbol marks a tongue you recognized in conversation. Search by its name to find speakers. A portrait records how a resident looked when you met. Older entries show a silhouette until your next conversation. Read the latest day first, then each exchange in order. The quill marks your words and the speech bubble marks the reply.

The drawings change with the entry. On the left, look for a detail from the latest story you recognized or a tool of the person’s trade. On the right, a sketch can recall the task. If either page is full, a drawing can move to the other margin. The writing always gets the space it needs.

Conversations belong to your character. The Diary keeps your chosen words and what you could understand at the time. Hearing the same exchange again moves it up. Earlier saves retain their existing quests, favour receipts, hints and notes. The Diary starts recording speech when you next talk.

## A longer chat

Ask **How are you keeping?** or choose **Stories & favours** with a willing adult. Try **Have a minute to talk?**, ask about supper or visit etiquette, then respond to a detail in the story. The answers can change after a favour, with the weather or after dark. Asking about childhood food or a custom makes no promise and costs nothing.

Use **↑ / ↓** or **Tab** to move through replies and **← / →** to cross columns. Focusing a short row shows its full text. **Enter** or **Space** chooses it. Number keys still select the first nine directly.

## Entering the conversation

* Choose [Stories & favours](favours.md) with a willing adult for local customs, advice for your people and tracked work that builds regard and settlement renown.
* In the Wake Hall choose **Where do I start?**. The Caretaker checks this character’s first missing Landfall mark, including alternate credit. Its home answer uses the character’s own recorded home. It gives coordinates only for the same dimension. The existing spares page owns every transfer.
* Ask a willing adult **How’s the town?** in the ordinary talk box. Follow the trade, the current act, the next tier, language practice or a local job. The speaker’s everyday services return in one choice. A held conversation, such as a witness stopping the player, keeps precedence.
* The 28 professions, guard, lamplighter and a fallback resident each have a first greeting, a return greeting and a friendly return, then three questions with one follow-up each. Familiarity is recorded per character and trade. Friendly standing is checked against this individual. The act branch is personal and can only name the current act through First Spark. Neither branch awards a mark.
* All new scripts use the existing translation keys, dialogue reader and talk stages. There are 465 distinct written replies across 31 role trees, four route trees and the new Caretaker branch. That count excludes labels, random frames, live reports, the 36 practice sentences, tips and all language variants.

## Personal stories · source expansion after the private alpha

Choose **How's the town? → Can we talk about you?** with a willing adult. The same question is available under their trade. When a story is ready, the town shortcut changes to **Pick up our conversation**.

* Each of the 31 roles has four everyday topics and a fifth confidence. Friendly standing or finishing two stories with this individual opens the confidence. Once shared, it remains available if standing drifts. Ordinary refusal and child exclusions still apply.
* The opening question is reversible until you offer one of two responses. That answer earns one Rapport event and the resident remembers it. Come back on a later world day and choose **Follow up** to hear what came of your suggestion. Each outcome offers two different replies. A supportive one earns another Rapport event. The other finishes the story without a penalty. Rapport uses the usual +3 base and Trade warmth. **Recall** repeats the ending without changing standing.
* For example, the smith's customer misses the squeak in an old hinge. Restore it and the smith learns about a childhood sound. Ask why first and the customer explains how the squeak alerts them when their dog gets out.
* The 155 stories add 1,085 distinct player lines (155 questions, 310 suggestions, 620 closing replies). The 1,426 resident lines include 31 introductions, 155 openings, 310 immediate reactions, 310 later reports and 620 endings. Menu labels and existing greetings are excluded. A character sees one path through each story per resident.
* This is personal dialogue. A conversation about sharing a meal, posting a notice or offering help does not move items, settle a quest or create a historical event. Those actions still use their own gameplay systems.

### Editing and verifying personal stories

Edit `tools/dialogue/neighbours/personal.txt` and run the generator below. A role starts with `#trade|introduction`. Separate each topic with a blank line. Give it a stable name, question and reply separated by pipes. A leading star gates a confidence. Each of the two indented approaches contains player text, immediate reaction and later reaction. Under each, write two player and resident pairs, marking the supportive player line with `+`. Preserve topic IDs, approach order and supportive markers when rewording shipped stories. They determine the saved path. The generator emits the same native nodes and translation keys as the trade questions.

The resident's Folk record stores character, role, topic, branch and day. Older saves with no stories start empty. A job change hides the old role's stories until the resident resumes that job. The usual one-use offers and rechecks apply. Only resolving a valid node can commit a new path.

Run `PersonalStoriesTest` for persistence and replay and the Python tests below for each topic and choice. On the next #3702 game pass run `NeighbourTalkGameTest.personalStories` in `legends_neighbours`. With two Survival characters ask the same farmer about the blue seed bag and give opposite advice. Save and restart. Check that each character hears a different result the following day, that an ending cannot pay twice and that a second farmer has independent memories.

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


## Diary and dialogue checks

Run `python3 -B tools/dialogue/test_diary.py`, `DiaryTest`, `DiaryIndexTest` and `TalkFocusTest`. The per-character archive lives in `exile_core_diary` on the overworld. `Diary.source` lets a provider supply a more precise description of a held ask or a receipt from its own saved data. Send only the information the character has earned.

For [#3702](https://github.com/cybersicilian/exilecraft/issues/3702) and [#3798](https://github.com/cybersicilian/exilecraft/issues/3798), try two characters with two same-name residents. Compare partial speech before and after hiring an interpreter. Check the Chalk witness, return, payment and donation paths, restart and check the links again. Abandon a job and check that it leaves no completion. At a narrow GUI scale reach the final answer by keyboard, check the full label and hold Enter through a page change. Verify one action only. Check the four Diary lists and portraits after a resource reload. Compare a named and an unidentified tongue, two same-day questions and a follow-up the next day. Check the objective and the original words for the same giver, then check that no art overlaps the last line. Run `python3 -B tools/gui/diary_ink.py` for general symbols and `python3 -B tools/gui/diary_sketches.py` for personal sketches. Check the packaged artwork and its dialogue keys with `python3 -B tools/dialogue/test_sketches.py`.
