"""Witnesses use the listener's personal tab, even on an older server. Never consume or grant an advancement."""
from typing import NamedTuple
from fields import Exchange
from landmarks import LANDFALL, RING, STEAM, SPARK


class Road(NamedTuple):
    tab: str
    hints: dict[str, str]
    complete: str
    exchanges: tuple[Exchange, ...]


ROADS = (
    Road("exile_core:landfall", LANDFALL,
         "Camp, copper and turning power. You’ve earned the lot. Check your Ledger for the next page.", (
        ("How do we share a start?", "Give the Caretaker a spare bare blade or fibre. Someone coming round can take it with an empty hand.",
         "Can two people take it?", "There’s only one of each in its care. Leave another when you have enough."),
        ("Who feeds the camp?", "One of you can fish or forage while another hunts for hides. Give everybody a chance to eat.",
         "How much do I plant?", "Start four crops by water. Plant wheat if you want the first sack of flour close to home."),
        ("How do we become a town?", "Five sheets round a book and planks beneath. Set the charter well clear of any other town.",
         "What brings a neighbour?", "A spare bedroom and a work site. Try a composter for a farmer or a lectern for a scribe."),
        ("How do we earn beads?", "Take on a night monster. Save the first garnets for your stump before you spend them at a stall.",
         "How many for the stump?", "Three beads for each of the five bare cells. Sneak at the one you want to open."),
        ("Can we share a mill?", "Of course. Let each pair of hands set a wheel and millstone. Then see whose Ledger still wants flour.",
         "And if the water’s still?", "Find a current, or lead water down past the paddles. Watch the shaft turn before you spend the wheat."),
    )),
    Road("exile_frontier:tolling_ring", RING,
         "The Ring has fallen. Look for your Tuned Core before you leave the field.", (
        ("Show me the presses.", "Nine in the basin. Try coal cold, cinnabar with water and copper over a lit burner.",
         "How do I heat brass?", "Feed a blaze burner beneath the basin. Run the mixer above it while the heat is up."),
        ("How do I help the smith?", "Bring ore and fuel. For cast iron, pour molten iron onto coal or charcoal on a casting table.",
         "How much iron?", "One ingot’s worth. Ninety millibuckets will do it."),
        ("What about the town?", "Take a supply cart to market and trade with a shopkeeper. If the shelves are bare, ask what ran out.",
         "Can I help build?", "Ask about builders’ orders here in town. Check your price before you pass over the goods."),
        ("How do I make the fork?", "Copper in both top corners and both middle sides. Brass in the centre, amethyst just beneath.",
         "How do we survive a toll?", "Jump at the toll. Stay down for the Hush. If the bells break loose, take them out first."),
        ("Who gets a Tuned Core?", "Stay within 48 blocks when the Ring falls. Each of you gets a Core once. Pick your own up before you leave.",
         "What if I leave it there?", "Go straight back. It counts as yours when it falls, even if you never touched it. Another Ring won’t pay you twice."),
    )),
    Road("exile_frontier:shards_and_steam", STEAM,
         "You made it out of the hollow. Carry the Splinter Core home and put a roof over your engines.", (
        ("The boiler keeps starving.", "Read the weakest gauge. More heat won’t help a dry tank. Try pumps and a second burner.",
         "What goes on the shaft?", "Set a kinetic battery, a mechanical arm and a weighted ejector. Leave room for mechanical crafting."),
        ("What can we do in town?", "Lay out a feast, and stay for the whole fight if a Hollowed Muster comes. It runs four waves.",
         "What if we find a raid?", "Win the village raid. It counts for holding the line too."),
        ("What goes in the ring?", "Set silver with a spore blossom or flowering azalea at an Arcana Bench for a Poisonward Ring.",
         "Where can I get the ink?", "Mix common ink and a silver ingot over heat for uncommon ink. Keep some for the ironbound tome."),
        ("What if another camp mines?", "Every natural Discord Heart goes on the same count. The third calls the Matriarch where it breaks.",
         "Can I place one and try?", "A planted Heart stays quiet. When she comes, break the pegs under her line and strike as she falls."),
        ("There aren’t enough Hearts.", "Stay close for the kill. It can earn the Heart mark for everyone there. Leave room in your pack for the Splinter Core.",
         "Do we have to divide it?", "One apiece, once. Stay within 48 blocks and collect yours where she falls. Make sure the others have theirs too."),
    )),
    Road("exile_frontier:first_spark", SPARK,
         "The boulder lies quiet again. Check your Ledger before you spend the last of that bronze.", (
        ("How do we move power?", "Keep eight LV coils ready. Set the alternator and treated post, then string the line across the yard.",
         "What else can we burn?", "Try plant oil. Put down the burner and have a bucket of oil ready."),
        ("How do we clear the floor?", "Try drawers with a controller, then an item vault. Put the computer and its monitor where you can reach them.",
         "What about the cart?", "Clear a space for a physics assembler. Set the steering wheel where you can reach it."),
        ("Where do the books go?", "Put an Arcana Bench with eight bookshelves. Keep a separate place for a mana spreader and pool.",
         "What about the sea?", "Go prepared for an Elder Guardian at an ocean monument. Check the ocean mark before you leave."),
        ("How far to the shrine?", "Try the jungle 3,000 to 5,400 blocks from the Foundry. Carry a shaft, two cogwheels and a bronze ingot.",
         "How do we bring it down?", "When it burrows, lead it through the roots of the cogvines. Get clear of its path."),
        ("The plinth won’t turn.", "Fit the pieces one by one. Have you got a hand crank? Hold it to the frame for three seconds.",
         "What if we have to run?", "Bring the crank back with you. The pieces stay fitted. Give the mound time to settle before you try again."),
    )),
)
