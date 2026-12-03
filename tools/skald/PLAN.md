# #1723 plan

Done: the proof verdict passes only implemented laws; a strict Bun compiler parses the representative quest and its IR reaches the emitted Curve checks; the receipt check detects source or artifact drift; measured syntax comparison is documented.

1. Port and verify condition and patch spike; draft Ian's laws with proof status (Curve verdict).
2. Define a bounded P0 IR and compile one quest and trigger through the generated checker (strict typecheck and Bun tests).
3. Emit guarded module and receipt; check source and output digests without Curve (including a mutation check).
4. Measure equivalent syntax candidates with a local tokenizer and parsers, document scope and results; update handoff.
