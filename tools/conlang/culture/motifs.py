"""The generator's tables: what each seed value puts in a people's mouth (motifs, by slot), and the meanings every
people has a saying for (English templates over those slots). Plain English words only: the language's network
translates the filled template, coining what its lexicon lacks."""
from __future__ import annotations

# slot -> word, per seed value. Slots: beast place food danger prize elder growth small tool.
MOTIFS: dict[str, dict[str, dict[str, str]]] = {
    "environment": {
        "steppe": {"beast": "horse", "place": "plain", "danger": "wind", "growth": "grass", "small": "dust"},
        "forest": {"beast": "deer", "place": "wood", "danger": "wolf", "growth": "oak", "small": "leaf"},
        "mountain": {"beast": "goat", "place": "peak", "danger": "avalanche", "growth": "pine", "small": "pebble"},
        "coast": {"beast": "gull", "place": "shore", "danger": "storm", "growth": "reed", "small": "shell"},
        "desert": {"beast": "camel", "place": "dune", "danger": "thirst", "growth": "thorn", "small": "drop"},
        "marsh": {"beast": "frog", "place": "bog", "danger": "fever", "growth": "reed", "small": "drop"},
        "underground": {"beast": "mole", "place": "tunnel", "danger": "dark", "growth": "moss", "small": "pebble"},
        "river": {"beast": "fish", "place": "ford", "danger": "flood", "growth": "willow", "small": "drop"},
        "tundra": {"beast": "elk", "place": "ice", "danger": "frost", "growth": "lichen", "small": "flake"},
    },
    "livelihood": {
        "farming": {"beast": "ox", "food": "bread", "tool": "plough", "prize": "harvest", "small": "grain"},
        "herding": {"beast": "sheep", "food": "milk", "tool": "crook", "prize": "flock", "danger": "wolf"},
        "fishing": {"beast": "fish", "food": "fish", "tool": "net", "prize": "catch", "danger": "storm"},
        "mining": {"tool": "pick", "prize": "ore", "food": "bread", "small": "stone", "danger": "collapse"},
        "smithing": {"tool": "hammer", "prize": "blade", "food": "bread", "small": "spark", "danger": "fire"},
        "trade": {"beast": "mule", "tool": "scale", "prize": "coin", "food": "salt", "small": "coin"},
        "raiding": {"beast": "horse", "tool": "axe", "prize": "loot", "food": "meat", "danger": "blade"},
        "hunting": {"beast": "deer", "tool": "spear", "prize": "hide", "food": "meat", "danger": "bear"},
        "scholarship": {"tool": "pen", "prize": "book", "food": "bread", "small": "word", "elder": "master"},
    },
    "values": {
        "honour": {"prize": "name", "elder": "father", "tool": "sword"},
        "kin": {"elder": "mother", "prize": "hearth", "place": "home"},
        "thrift": {"prize": "coin", "food": "salt", "small": "crumb"},
        "learning": {"elder": "teacher", "prize": "book", "tool": "pen"},
        "cunning": {"beast": "fox", "prize": "secret", "tool": "knife"},
        "strength": {"beast": "bull", "tool": "axe", "prize": "shield"},
        "hospitality": {"food": "bread", "place": "hearth", "prize": "guest"},
        "silence": {"beast": "owl", "prize": "secret", "elder": "elder"},
        "order": {"prize": "law", "elder": "judge", "tool": "seal"},
    },
    "faith": {
        "ancestors": {"elder": "ancestor", "place": "grave", "prize": "bone"},
        "sky": {"elder": "sky", "danger": "thunder", "place": "mountain"},
        "stars": {"elder": "star", "place": "night", "prize": "light"},
        "sea": {"elder": "sea", "danger": "wave", "place": "deep"},
        "fire": {"elder": "flame", "prize": "ember", "danger": "ash"},
        "none": {"elder": "elder"},
    },
}
# Every slot has a fallback, so a template always fills.
FALLBACK = {"beast": "dog", "place": "field", "food": "bread", "danger": "storm", "prize": "gold", "elder": "elder",
            "growth": "tree", "small": "stone", "tool": "knife"}

# Meanings every people has a saying for: (id, kind, template, meaning, domains that say it, English idioms).
MEANINGS: tuple[tuple[str, str, str, str, tuple[str, ...], tuple[str, ...]], ...] = (
    ("patience", "aphorism", "The slow {beast} reaches the {place}.", "patience gets there in the end",
     ("work", "land", "faith"), ("slow and steady wins the race",)),
    ("many_hands", "aphorism", "Many hands lift the {prize}.", "work shared is easier",
     ("work", "kin", "craft"), ("many hands make light work",)),
    ("pride", "aphorism", "The tall {growth} falls first.", "the proud are brought down first",
     ("faith", "low", "land"), ("pride comes before a fall",)),
    ("deeds", "aphorism", "The {elder} knows a man by his {tool}.", "what you do counts more than what you say",
     ("rule", "war", "craft"), ("actions speak louder than words",)),
    ("small_adds", "aphorism", "Many a {small} makes a {place}.", "small amounts add up",
     ("trade", "work", "kin"), ("every little helps", "many a mickle makes a muckle")),
    ("station", "aphorism", "The {beast} does not sit with the {elder}.", "keep to your station",
     ("rule", "faith"), ("know your place",)),
    ("passes", "aphorism", "Every {danger} ends.", "hard times end",
     ("faith", "low", "kin"), ("this too shall pass",)),
    ("greed", "aphorism", "The greedy {beast} loses the {food}.", "wanting too much loses everything",
     ("faith", "low", "trade"), ("grasp all, lose all",)),
    ("both", "aphorism", "Nobody keeps the {food} and eats the {food}.", "you cannot have it both ways",
     ("trade", "rule"), ("you can't have your cake and eat it", "you cannot have your cake and eat it")),
    ("tomorrow", "aphorism", "The wise man does not eat the {food} of tomorrow.",
     "do not count on what you do not have yet", ("trade", "work", "rule"),
     ("don't count your chickens before they hatch", "do not count your chickens before they hatch")),
    ("two_birds", "idiom", "He fed two {beast}s with one {food}.", "to solve two problems with one act",
     ("trade", "craft", "work"), ("kill two birds with one stone", "killed two birds with one stone")),
    ("lost_cause", "idiom", "He feeds a dead {beast}.", "to waste effort on a lost cause",
     ("work", "low", "war"), ("flogging a dead horse", "beating a dead horse")),
    ("secret_out", "idiom", "The {beast} left the {place}.", "a secret is out",
     ("low", "trade", "kin"), ("the cat is out of the bag", "let the cat out of the bag")),
    ("mend_early", "idiom", "He mends the {tool} before the {danger}.", "fix a small fault before it grows",
     ("craft", "work", "rule"), ("a stitch in time saves nine",)),
    ("blade_edge", "idiom", "He stands at the edge of the {danger}.", "to be in great danger",
     ("war", "rule", "land"), ("on a knife's edge", "on thin ice")),
)
# One of each for the whole people.
OATHS: tuple[tuple[str, str, str, tuple[str, ...]], ...] = (
    ("oath", "The {elder} sees my word.", "I swear it", ("I swear", "I swear it")),
    ("curse", "The {danger} will take you.", "a curse on you", ("damn you", "curse you")),
    ("insult", "You are a {beast} of the {place}.", "you are worthless", ()),
    ("euphemism", "He sleeps under the {place}.", "he died", ("he died", "he passed away")),
)
# Default levels by hierarchy (when the list gives none): name, condition, which rules to coin.
LEVELS = {
    "flat": (("plain", "above", ()), ("familiar", "any", ("pronoun",))),
    "steep": (("deferent", "above", ("pronoun", "verb", "particle", "vocative")), ("plain", "equal", ()),
              ("familiar", "below", ("pronoun",))),
    "caste": (("exalted", "above 2", ("pronoun", "verb", "humble", "particle", "vocative")),
              ("deferent", "above", ("pronoun", "verb", "particle")), ("plain", "equal", ()),
              ("familiar", "below", ("pronoun",))),
}
# English names for the default classes' titles, coined into the language when generated.
TITLES = {"ruler": "lord", "priest": "seer", "artisan": "master", "commoner": "friend", "outcast": "wretch"}
