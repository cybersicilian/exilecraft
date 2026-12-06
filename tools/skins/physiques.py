"""Physiques: the Look page's body options beyond broad and slender (docs/characters.md, The Look page).

A physique is a build (`Build.java`) the species' own is multiplied by: how many times as wide (x), long (y) and deep (z)
each part of the player model is. It changes the figure only: lengths trade between body and legs so the height, and with
it the hitbox and eyes, stay the species' own. "Average" is the slot left empty.
"""
from __future__ import annotations

ONE = (1, 1, 1)


def physique(head=ONE, body=ONE, arms=ONE, legs=ONE) -> dict:
    return {"head": list(head), "body": list(body), "arms": list(arms), "legs": list(legs)}


PHYSIQUES = {
    "slight": physique(body=(0.88, 1, 0.88), arms=(0.82, 1, 0.82), legs=(0.86, 1, 0.86)),
    "wiry": physique(body=(0.92, 1, 0.84), arms=(0.8, 1.04, 0.8), legs=(0.9, 1, 0.9)),
    "lanky": physique(body=(0.9, 0.94, 0.9), arms=(0.84, 1.08, 0.84), legs=(0.88, 1.06, 0.88)),
    "long_legged": physique(body=(1, 0.92, 1), legs=(0.96, 1.08, 0.96)),
    "long_backed": physique(body=(1.04, 1.08, 1.04), legs=(1.04, 0.92, 1.04)),
    "athletic": physique(body=(1.08, 1, 1.04), arms=(1.08, 1, 1.08), legs=(1.04, 1, 1.04)),
    "stocky": physique(body=(1.12, 1.05, 1.14), arms=(1.1, 0.94, 1.1), legs=(1.12, 0.95, 1.12)),
    "burly": physique(body=(1.16, 1, 1.16), arms=(1.22, 1, 1.22), legs=(1.08, 1, 1.08)),
    "heavy": physique(body=(1.2, 1, 1.32), arms=(1.14, 1, 1.14), legs=(1.16, 1, 1.16)),
    "big_headed": physique(head=(1.12, 1.08, 1.12), body=(1, 0.97, 1), legs=(1, 0.97, 1)),
}

# Build.java: the soles at 24, legs and body 12 long, the head 8.
HEIGHT = 32


def height(b: dict) -> float:
    return 12 * b["legs"][1] + 12 * b["body"][1] + 8 * b["head"][1]


def check() -> list[str]:
    """Every physique keeps a human's height to within a pixel."""
    return [f"physique {k}: {height(b):.2f} px tall, not about {HEIGHT}" for k, b in PHYSIQUES.items()
            if abs(height(b) - HEIGHT) > 1]


if __name__ == "__main__":
    for line in check() or ["physiques: every one keeps the height"]:
        print(line)
