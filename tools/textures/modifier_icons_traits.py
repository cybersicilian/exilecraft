"""The icons of Tinkers' own material traits, which Tinkers draws as one plain book: drawn here by trait id (tconstruct).
SAME holds the ids that are another modifier over again, with the icon that modifier has."""
from modifier_icons_traits_arms import ARMS
from modifier_icons_traits_more import MORE
from modifier_icons_traits_worn import FACES, WORN

TRAITS = ARMS | WORN | FACES | MORE

_OURS = "exile_tinkers:gui/modifiers/trait/"
_TINKERS = "tconstruct:gui/modifiers/"
SAME: dict[str, "str | list[str]"] = {
    "consecrated_skull": _OURS + "consecrated",
    "vital_protection_skull": _OURS + "vital_protection",
    "smashing_ammo": _OURS + "smashing",
    "respiration_skull": _TINKERS + "armor/respiration",
    "thorns_shell": _TINKERS + "armor/thorns",
    "fortunate": _TINKERS + "fortune",
    "looter": _TINKERS + "looting",
    "lure_rod": _TINKERS + "ranged/lure",
    "spilling_rod": _TINKERS + "melee/spilling",
    "fins_ammo": ["minecraft:item/tropical_fish", "tconstruct:gui/modifiers/book"],
}
