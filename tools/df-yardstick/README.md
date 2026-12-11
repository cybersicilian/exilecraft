# DF yardstick (#1665)

Development-only comparison; Dwarf Fortress and exports do not ship in the pack. Requires Python 3 and JDK 21. On a Windows or Linux machine, export a world's Legends XML and optionally its DFHack legends-plus XML; copy the files locally, outside the repository. Downloading DF requires Ian's approval.

```sh
python3 tools/df-yardstick/yardstick.py /path/to/legends.xml --plus /path/to/legends_plus.xml --years 300 --seeds 7 11 42
```

Omit `--plus` when absent. The program compiles the pure realm sources and the existing 40-land test fixture into a temporary directory and runs `History.run` for each seed. No Gradle build or game launch is needed. Output is aggregate counts only.

DF counts every dated and undated historical event with a type; its duration is year zero through the last nonnegative event year inclusive. Figures and sites are export records. Event references are recognized by `hfid`, `*_hfid`, `*_histfig_id`, `site_id`, and `*_site_id`; unfamiliar fields reduce the reported coverage. DFHack events augment matching event IDs, never duplicate them. Realm counts are events actually told by `Annals.line` (including its salience threshold and suppression rules); its figures and sites are those retained in the final state, and only references in told event heads count. Rates pool seeds and denominators, not averages of per-seed ratios. DF's all-event and realm's told-event rates therefore are **not directly equivalent**; use them as a diagnostic, not a quality score.

The mapping is deliberately conservative and lives in `yardstick.py`. Unmapped types are unknown, not proven gaps. A mapped kind is approximate, not evidence that every variant exists. The original design list predates `BeastWoke`, `BeastSlain`, murder and theft plots; inspect semantics and the export before filing or closing individual gap issues. DF and DFHack export schemas vary: validate reference fields, event identities and coverage against a real export before relying on the results. No real export has yet been tested.
