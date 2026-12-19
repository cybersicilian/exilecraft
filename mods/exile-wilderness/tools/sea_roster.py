"""The sea creatures of our own (#3624; Ian, 2026-12-18: "build everything"): one row a creature.

Read by gen_sea_creatures.py (spawns, bestiary pages, names, ledger rows) and tools/textures/sea_creatures.py (models
and skins). The Java side is entity/sea/SeaCreature.Kind, one constant a row, in this order.

A row: id, name, Latin name, (genus, class, order, family), bestiary kind, act, level, spawns, behaviour (the
bestiary's plain line: what it does), account (the bestiary's scholarly account; never its drops).
spawns: [(biomes, weight, min, max)], biomes from the water lists of gen_sea_creatures.py by name.
"""

ROSTER = [
    ("narwhal", "Narwhal", "Monodon monoceros", ("Monodon", "Mammalia", "Artiodactyla", "Monodontidae"), "creature", 1, 20,
     [("ice_shelf", 3, 2, 4)],
     "Swims in pods under the ice and breaks a breathing hole with its tusk. The hole stays open: fish at it.",
     "A small whale of the ice whose left tooth has grown through its lip and kept going. The tusk is a sense organ of "
     "some ten million nerve endings, which the animal nonetheless uses to knock holes in the ceiling. Pods keep their "
     "holes open all winter, and everything else that breathes comes to borrow them."),
    ("beluga", "Beluga", "Delphinapterus leucas", ("Delphinapterus", "Mammalia", "Artiodactyla", "Monodontidae"), "creature", 1, 20,
     [("ice_shelf", 3, 1, 3), ("kelp_forest", 1, 1, 2)],
     "Follows boats. Sings when something built lies on the sea floor near it: a wreck, a ruin.",
     "The white whale, called the sea canary by sailors who had to sleep above one. It has no dorsal fin, a neck that "
     "turns, and a forehead it can change the shape of at will. It follows hulls out of plain curiosity and sings at "
     "anything on the sea floor that the sea did not put there."),
    ("walrus", "Walrus", "Odobenus rosmarus", ("Odobenus", "Mammalia", "Carnivora", "Odobenidae"), "creature", 1, 25,
     [("ice_shelf", 4, 3, 6), ("black_sand_coast", 3, 3, 5)],
     "Hauls out in herds and warns off anyone who walks onto its beach. Strike one and the whole herd answers.",
     "A ton of seal with two tusks it uses chiefly as ice axes and as arguments. The whiskers, some four hundred, find "
     "clams in the dark, which it then sucks from the shell with enough force to be heard across the bay. Herds lie in "
     "heaps and resent a visitor as one animal."),
    ("leafy_sea_dragon", "Leafy Sea Dragon", "Phycodurus eques", ("Phycodurus", "Actinopterygii", "Syngnathiformes", "Syngnathidae"), "critter", 1, 20,
     [("kelp_forest", 4, 1, 1)],
     "Holds still beside kelp and passes for a frond. A collector's catch: look for the frond with an eye.",
     "A seahorse's cousin that has grown leaves on every part where a leaf could be hung. None of them is used for "
     "swimming; that is done by two fins so thin they cannot be seen working. It drifts with the kelp and is safe as "
     "long as nothing looks at it twice."),
    ("wolf_eel", "Wolf Eel", "Anarrhichthys ocellatus", ("Anarrhichthys", "Actinopterygii", "Perciformes", "Anarhichadidae"), "monster", 1, 25,
     [("kelp_forest", 3, 1, 2)],
     "Keeps to a den in the rocks and never leaves it. Bites a hand that comes within reach of the den.",
     "Not an eel, and of the wolf it has only the face. It lives its whole life in one hole with one mate and a jaw "
     "built for cracking urchins, which closes on fingers with the same conviction. It does not pursue. It has never "
     "needed to."),
    ("basking_shark", "Basking Shark", "Cetorhinus maximus", ("Cetorhinus", "Chondrichthyes", "Lamniformes", "Cetorhinidae"), "creature", 1, 20,
     [("shoals", 2, 1, 1), ("boundary_sea", 1, 1, 1)],
     "Harmless. Swims open-mouthed after krill, and small fish school in its wake.",
     "The second largest fish alive, and a mouth a man could stand in which has never been closed on anything bigger "
     "than a shrimp. It strains the sea through gill rakers at walking pace. Lesser fish have learned that nothing "
     "bothers them behind it, and follow."),
    ("humpback_whale", "Humpback Whale", "Megaptera novaeangliae", ("Megaptera", "Mammalia", "Artiodactyla", "Balaenopteridae"), "creature", 1, 30,
     [("kelp_forest", 1, 1, 2), ("shoals", 1, 1, 2), ("boundary_sea", 1, 1, 2)],
     "Breaches. Keeps to cold water in summer and passes through the open sea the rest of the year. Eats krill swarms.",
     "A whale with flippers a third its length, each knobbed along the leading edge, a detail later copied for turbine "
     "blades. It throws its forty tons clear of the water for reasons that remain its own. The song changes every "
     "year and is sung by every male in an ocean at once."),
    ("krill_swarm", "Krill Swarm", "Euphausia superba", ("Euphausia", "Malacostraca", "Euphausiacea", "Euphausiidae"), "critter", 1, 10,
     [("shoals", 8, 1, 2), ("boundary_sea", 6, 1, 2), ("kelp_forest", 6, 1, 2), ("ice_shelf", 6, 1, 2)],
     "A drifting pink cloud. Whales and the great sharks come to eat it. A critter net takes a swarm for bait.",
     "A shrimp the length of a finger joint, of which the sea holds more by weight than it holds of any other animal. "
     "A swarm moves as one cloud and is the reason for most of what is large in cold water. Each carries lights along "
     "its belly, for the benefit of the others."),
    ("man_o_war", "Man o' War", "Physalia physalis", ("Physalia", "Hydrozoa", "Siphonophorae", "Physaliidae"), "monster", 1, 25,
     [("sargasso", 5, 1, 3)],
     "Drifts on the weed line under a blue sail. The threads trailing five blocks below it sting whatever swims through.",
     "Not a jellyfish but a colony: one animal is the sail, others the stomachs, others the threads, and none can "
     "live apart. It cannot swim and goes where the wind sends the sail. The threads keep their sting for days after "
     "the colony has died on a beach, as bathers learn."),
    ("sargassum_frogfish", "Sargassum Frogfish", "Histrio histrio", ("Histrio", "Actinopterygii", "Lophiiformes", "Antennariidae"), "critter", 1, 20,
     [("sargasso", 5, 1, 1)],
     "Sits in the weed mats and does not move until a small fish passes, which it swallows in one lunge.",
     "A fish that has made itself a piece of weed and climbs about in the mats on fins that work as hands. It can "
     "swallow a fish its own length and strikes faster than the eye follows. When threatened from below it has been "
     "seen to climb out onto the weed and wait."),
    ("lionfish", "Lionfish", "Pterois volitans", ("Pterois", "Actinopterygii", "Scorpaeniformes", "Scorpaenidae"), "monster", 1, 25,
     [("barrier_reef", 5, 1, 2)],
     "Does not attack. Its spines poison whoever touches it or strikes it by hand.",
     "A slow, striped fish that swims as though it has nothing to fear, which is true. Eighteen spines carry venom, "
     "and it herds smaller fish into corners with its fins spread like a cloak. It has no interest in the diver; the "
     "diver's hand finds the spines unaided."),
    ("moray", "Moray", "Gymnothorax javanicus", ("Gymnothorax", "Actinopterygii", "Anguilliformes", "Muraenidae"), "monster", 1, 30,
     [("barrier_reef", 4, 1, 1)],
     "Dens in the reef. Lunges at a swimmer who passes its hole, bites once and draws back.",
     "An eel with a second set of jaws in its throat, which come forward to take hold of what the first set has "
     "caught. It gapes continually, which looks like a threat and is only breathing. The threat, when it comes, has "
     "no warning attached."),
    ("cuttlefish", "Cuttlefish", "Sepia officinalis", ("Sepia", "Cephalopoda", "Sepiida", "Sepiidae"), "critter", 1, 20,
     [("barrier_reef", 5, 1, 2), ("shoals", 3, 1, 2)],
     "Turns the colour of whatever lies under it.",
     "A mollusc with eight arms, two tentacles, three hearts and skin that can be any colour it has seen. It is "
     "itself colour-blind. It hovers on a skirt of fin, changes its mind and its pattern several times a second, and "
     "keeps a bone inside for no purpose but floating."),
    ("cleaner_shrimp", "Cleaner Shrimp", "Lysmata amboinensis", ("Lysmata", "Malacostraca", "Decapoda", "Lysmatidae"), "critter", 1, 15,
     [("barrier_reef", 6, 1, 2)],
     "Keeps a station on the reef. Large fish come to it and wait their turn to be cleaned, and leave healed.",
     "A striped shrimp that sets up shop on a coral head and waves its white feelers to advertise. Fish that would eat "
     "any other shrimp open their mouths and gills to it and hold still. The arrangement is old enough that the "
     "customers queue."),
    ("whale_shark", "Whale Shark", "Rhincodon typus", ("Rhincodon", "Chondrichthyes", "Orectolobiformes", "Rhincodontidae"), "creature", 1, 30,
     [("barrier_reef", 1, 1, 1), ("shoals", 1, 1, 1), ("sargasso", 1, 1, 1)],
     "Harmless. Take hold of its fin with an empty hand and it carries you. Eats krill swarms.",
     "The largest fish there is, spotted like a night sky and no more dangerous. Each animal's spots are its own and "
     "can be told apart by the method used for stars. It feeds on the smallest things in the sea and will tow a "
     "swimmer for miles without appearing to notice."),
    ("horseshoe_crab", "Horseshoe Crab", "Limulus polyphemus", ("Limulus", "Merostomata", "Xiphosura", "Limulidae"), "critter", 0, 15,
     [("tidal_flats", 6, 2, 4), ("salt_marsh", 4, 2, 3)],
     "Walks the shallows. On the nights of the full and the new moon it comes ashore in numbers to spawn.",
     "Older than the fishes and nearer kin to spiders than to any crab. It has ten eyes, among them one on the tail, "
     "and blood that is blue with copper. Twice a month the highest tides bring it up the beach, as they have done "
     "since before there were beaches of this shape."),
    ("hermit_crab", "Hermit Crab", "Pagurus bernhardus", ("Pagurus", "Malacostraca", "Decapoda", "Paguridae"), "critter", 0, 10,
     [("tidal_flats", 8, 1, 3), ("black_sand_coast", 5, 1, 2), ("salt_marsh", 4, 1, 2)],
     "Wears a borrowed shell. Offer it a nautilus shell and it moves in, leaving behind what it had gathered.",
     "A crab with a soft, coiled hind part that it keeps in a snail's shell, and a lifelong wish for a better one. "
     "Several will line up by size beside an empty shell and exchange houses down the row. It hoards small bright "
     "things in the spire where its tail does not reach."),
    ("yeti_crab", "Yeti Crab", "Kiwa hirsuta", ("Kiwa", "Malacostraca", "Decapoda", "Kiwaidae"), "critter", 3, 40,
     [("vent_field", 8, 2, 4), ("trench", 3, 1, 2), ("hadal_trench", 5, 1, 3)],
     "Lives only beside a live vent and waves its arms in the warm water. Where it stands, the smoker still burns.",
     "A blind white crab with arms furred like a sleeve. The fur is a garden: it grows bacteria there, waves them "
     "through the vent water to feed them, and combs them off to eat. It stands as close to the vent as it can bear, "
     "between water that would boil it and water that would starve it."),
    ("siphonophore", "Siphonophore", "Praya dubia", ("Praya", "Hydrozoa", "Siphonophorae", "Prayidae"), "creature", 5, 60,
     [("fathom", 2, 1, 1)],
     "A lit rope forty blocks long, hanging in the midnight water. Seen from far off; it does nothing but drift.",
     "The longest animal known, and not one animal: a rope of thousands, each budded from the last, some to swim, some "
     "to sting, some to digest, none able to do another's work. It is as thin as a broom handle. In the dark it lights "
     "along its whole length, which is the only way to learn how long that is."),
    ("vampire_squid", "Vampire Squid", "Vampyroteuthis infernalis", ("Vampyroteuthis", "Cephalopoda", "Vampyromorphida", "Vampyroteuthidae"), "critter", 5, 60,
     [("fathom", 6, 1, 1)],
     "When approached or struck it throws out a cloud of light, turns its cloak over itself and is gone.",
     "Neither a vampire nor a squid. It has no ink, since ink is wasted in the dark, and throws glowing mucus "
     "instead. Alarmed, it pulls its webbed arms up over its head and shows the hunter a ball of soft spines, behind "
     "which there is, a moment later, nothing."),
    ("oarfish", "Oarfish", "Regalecus glesne", ("Regalecus", "Actinopterygii", "Lampriformes", "Regalecidae"), "creature", 3, 40,
     [("fathom", 3, 1, 1), ("trench", 2, 1, 1), ("boundary_sea", 1, 1, 1)],
     "Keeps to the deep. Rises towards the top of the water when a storm is coming above.",
     "A silver ribbon eight times a man's length with a red crest, which hangs upright in the water and rows itself "
     "with one fin. It is the longest of the bony fishes and was every sea serpent ever sworn to. Sailors hold that "
     "it comes up before bad weather; nobody has asked it why."),
    ("sea_cucumber", "Sea Cucumber", "Scotoplanes globosa", ("Scotoplanes", "Holothuroidea", "Elasipodida", "Elpidiidae"), "creature", 5, 55,
     [("abyssal_plain", 10, 3, 6)],
     "Walks the ooze in herds, all facing the current, eating mud. Now and then one leaves a pellet of clean clay.",
     "A soft animal on a dozen tube feet that eats the top layer of the sea floor and returns it improved. Herds of "
     "hundreds face into the current together. Under threat it can turn its own body to slurry, and some throw up "
     "their insides as a distraction and grow new ones."),
    ("pack_crab", "Pack Crab", "Macrocheira kaempferi", ("Macrocheira", "Malacostraca", "Decapoda", "Inachidae"), "creature", 5, 55,
     [("abyssal_plain", 4, 1, 2)],
     "A long-legged crab of the plain that takes a lead and carries a load on its back. Loaded, it walks slower.",
     "The largest crab alive, twelve feet from claw to claw and most of that leg. It walks the plain without hurry and "
     "eats what has fallen there. The people of the floor found long ago that it will carry whatever is strapped on, "
     "and that it bears no grudge."),
    ("gulper_eel", "Gulper Eel", "Eurypharynx pelecanoides", ("Eurypharynx", "Actinopterygii", "Saccopharyngiformes", "Eurypharyngidae"), "monster", 5, 65,
     [("hadal_trench", 6, 1, 1), ("fathom", 2, 1, 1)],
     "Comes to a fishing line and swallows the whole lure, hook and float. What it swallowed is in it when it dies.",
     "A mouth with a tail. The jaw is a quarter of the animal and opens like an umbrella, and the stomach stretches "
     "to hold what the jaw has agreed to. Its teeth are too small to matter. It swallows first and learns afterwards "
     "what it was."),
    ("snailfish", "Snailfish", "Pseudoliparis swirei", ("Pseudoliparis", "Actinopterygii", "Scorpaeniformes", "Liparidae"), "critter", 5, 70,
     [("hadal_trench", 8, 1, 2)],
     "The deepest fish there is. It lives only near the very bottom of the trenches: to hold one is to have been there.",
     "A pale, soft fish with no scales and bones like wet paper, which is what the pressure permits. Its body is "
     "clear enough to show the liver. Nothing with a backbone lives deeper, and it is the top predator there, of "
     "creatures the size of a grain of rice."),
]
