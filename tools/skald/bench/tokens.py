#!/usr/bin/env python3
"""Token counts of the sample quest in each candidate surface, with a local LLM tokenizer.

    python3 tools/skald/bench/tokens.py [--tokenizer path/to/tokenizer.json]

Needs the `tokenizers` package and a Hugging Face `tokenizer.json`; by default it takes Gemma 4's from the local
Hugging Face cache (no network). Regenerate the other spellings first with `bun bench/syntax.ts --write`.
"""
import argparse
import sys
from pathlib import Path

SAMPLES = Path(__file__).resolve().parent.parent / "samples"
FORMS = [
    ("indented keywords (.skald)", "heirlooms.skald"),
    ("S-expressions", "heirlooms.sexp"),
    ("JSON, minified", "heirlooms.min.json"),
    ("JSON, indented", "heirlooms.json"),
]


def default_tokenizer() -> Path | None:
    hub = Path.home() / ".cache" / "huggingface" / "hub"
    found = sorted(hub.glob("models--google--gemma-*/snapshots/*/tokenizer.json"))
    return found[-1] if found else None


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--tokenizer", type=Path, default=default_tokenizer())
    args = ap.parse_args()
    if args.tokenizer is None or not args.tokenizer.is_file():
        print("no tokenizer.json found; pass --tokenizer", file=sys.stderr)
        return 1
    from tokenizers import Tokenizer  # imported late so --help works without it

    tok = Tokenizer.from_file(str(args.tokenizer))
    print(f"tokenizer: {args.tokenizer.parts[-4] if len(args.tokenizer.parts) > 4 else args.tokenizer}")
    base = None
    print("| Form | Tokens | vs .skald |")
    print("| --- | ---: | ---: |")
    for name, file in FORMS:
        n = len(tok.encode((SAMPLES / file).read_text(), add_special_tokens=False).ids)
        base = base or n
        print(f"| {name} | {n} | {n / base:.2f}x |")
    return 0


if __name__ == "__main__":
    sys.exit(main())
