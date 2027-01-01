# Lab Bench

Nightly .11 uses the existing Chemist’s Bench. Start the client and server with `-Dexile.materials11=true` on a disposable .11 world. Leave both switches off on .10. Back up the whole save before opting in. The new specimen registry needs the same configuration on both sides and on future loads of that world.

## First Experiment

1. Put an iron ingot in your main hand and two bricks in your other hand. Use the small retort on top of the bench. Open chat to use the buttons. The flat tabletop still opens the normal rack. An empty main hand on the retort repeats the last workshop batch.
2. Choose **Examine** for a dry reading. Reopen the retort, set the second quantity to two and choose **Mix**. **Run Mix** starts the exposure. Stay facing the bench with both hands unchanged. Changing either hand cancels the trial. Swap hands before opening the controls to reverse the addition order.
3. Repeat at the same temperature, humidity and atmosphere. The first exposure records a point. The second can request a typed Jev ruling. An unavailable judge leaves the result open. Repeat deliberately after service returns. An approved stable result consumes stock only on a fresh, matching run. A late ruling never changes an inventory. An unstable or inert response remains useful evidence.
4. Place a spare brick on the lower shelf, light a fire against the bench and choose **Fire**. Compare the fired charge with the unheated mixture. A refractory composite is a candidate. No specific response is promised. Use **Examine** on a specimen, or lay a solid as masonry. Measure against plain brick using `/exile materials inspect`.
5. Find the latest 16 observations in **Ledger → Diary → History** or `/exile materials notes`. Use the retort with plain paper and select one page to seal. Trade the report through Party Trade or hand it to an apprentice. Anyone who gains possession can use **Read Sealed Copy** at a bench. The paper supplies knowledge only. The existing `/exile materials copy 1` makes an openly readable page.

## Apparatus and Controls

| Action | What to Supply | Check |
| --- | --- | --- |
| Observe | A spyglass on the shelf or existing goggle sight | Compare with unaided readings. Chemistry 20 or Hands On guidance adds the leading line. |
| Adjust | One to four units per hand, one, five or fifteen seconds | Compare two orders, a changed ratio and an interrupted exposure. A measurement at one point never approves a neighbour. |
| Press | A piston on the shelf and one calorie per exposure | A discharged or swapped tool stays protected. |
| Fire | A ceramic vessel represented by a brick, or a solid refractory sample, plus adjoining heat | The heat ladder supplies the nominal temperature. Ceramic tops out at 1,400 °C. Refractory reaches 2,200 °C. |
| Seal | A glass bottle, brick or refractory vessel plus honeycomb at tier 2 or above | Ambient, sealed and reinforced pressure bands. Hold a known gas bucket in one hand. Test unsealed refusal and bucket return. |
| Pulse | Lightning rod on the shelf, tier 3 and an idle powered adjacent electrolysis cell | Each exposure draws one native cell tick. No borrowing during a batch. |
| Pulse Contact | One plain redstone, a touching conductor and an aligned quartz pillar | This uses the exact contact path shared with natural spell hits. Try wax and a rotated pillar. |
| Infuse | Tier 2, a school-tuned shard on the shelf and five Resonance | Compare schools and insufficient power. No spell or exclusive job comes from a prediction. |
| Separate | Tier 3, Chemistry 45, sealed vessel, lens and electrical apparatus | In the End, one ender pearl followed by one prismium dust tests an unidentified line. A successful isolation adds Veil Trace to the observer’s Chart. Material outside the trace stays spent. |
| Process | Piston for grinding, a sealed heated vessel for melting, cooling for casting, water for dissolving | The same reference survives each supported phase change. Try a hot standalone idle retort with a solution and a cold one with a gas. |
| Bond | A bare eligible Tinkers head on a tool in hand and a solid glass, brick or fired specimen offhand | A separate validated bond uses one facing. Check actual cutting, swap, eligible salvage and reassembly. |

A catalytic shelf item participates through its existing makeup. Ambient gases use the local pollution mixture. The lens changes the reading. Neither owner nor instrument precision is a physical input. Native laboratory bills stay with the workshop rack and its progression, time, byproducts and privileges.

## Verification and Recovery

- Run `python3 -B tools/materials/test_lab.py` and `python3 -B tools/materials/test_lab.py --json` from the root. The inventory includes every declared lab recipe, the Chart, compounds, hydroactive metals and the modeled families. Cross-check `python3 -B tools/materials/audit.py --json` for the broader pack. A declaration can be inactive when a mod is absent.
- Run the pure matter and chemistry tests. On an authorized combined build run the `material_interactions` GameTest batch with the switch on, including `specimenReplicationAndDisclosure`. Run the existing workshop and chemistry tests with the switch off. Test the walkthrough with two characters, another world, a relog and a damaged archive. Only use a live judge with a separately approved service budget.
- Each world keeps the detector, typed finding, measured conditions, first manufacturer and specimen identities on the server. The item carries a reference and phase. Roll back the newest ruling with the existing operator command on a copy. Manufacture must stop while old goods survive. Restore the complete matching backup with the server stopped to return to an older mod or registry configuration.
- The model has 1,024 detector slots and up to 128 outstanding trials. The separate ceilings are 1,024 specimen definitions and 2,048 unique sealed editions. These limits need testing on long-lived servers.

## Scope of the Model

[Issue #3859](https://github.com/cybersicilian/exilecraft/issues/3859) tracks combined acceptance and remaining coverage. Family bands and pressure are game scales. The chemistry inventory describes symbols and rough stock parts. Phase changes track a closed sample, without simulating individual atoms or emitting free gas into a room. One proposed extradimensional line and two isotope tendencies exercise the model. The 127 family entries do not each grant an obtainable element. Only the established Chart and personally identified trace are displayed.

The current consumers are the laboratory, retort, solid block responses, Tinkers wear faces and personal records. Other machines, automated processing, arbitrarily generated element families, scientific society and contract mechanics beyond physical reports, guidance and Party Trade still need integration. Check each third-party recipient before claiming pack-wide coverage. A successful offline fixture validates the protocol and replay. It cannot establish live Jev quality, playability, or generalization to unseen materials.
