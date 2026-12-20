# Current state detail

**Act 10 Reaches (12/19):** The ladder matches the lean Reach spec; lingering cut mid-boss and citadel references were removed from boss plans. The stabilizer GameTest now fails on missing prerequisites, but is uncompiled and unrun. Remaining work: sprite provenance and visual review [#3639](https://github.com/cybersicilian/exilecraft/issues/3639), focus recipe and material validation [#3640](https://github.com/cybersicilian/exilecraft/issues/3640), and the round-trip GameTest [#3641](https://github.com/cybersicilian/exilecraft/issues/3641).

**Sand-swimmer #2183 (12/20):** Existing implementation has the spawn, lures and bestiary, with the Mare Lurker as a stand-in. A surfaced swimmer now resumes its surface phase on reload; a GameTest covers surfaced and buried reloads. 997cb666e built. The reload test passed on both dedicated seeds. #2183 remains open for cue/spawn runtime verification, its own shared model and the unbuilt boss reuse.
