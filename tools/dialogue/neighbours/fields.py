"""Farm, kitchens and tavern. Each trade has a first, returning and friendly line, then three exchanges."""
from typing import NamedTuple

# Each exchange is a question, a reply, the player's follow-up, and its reply.
Exchange = tuple[str, str, str, str]


class Conversation(NamedTuple):
    first: str
    again: str
    friend: str
    exchanges: tuple[Exchange, ...]


FIELDS = {
    "farmer": Conversation(
        "Hold out your hand. See how little seed it takes to start a field? Pick a bank close to home.",
        "Back for the harvest? Put by seed first. The mill takes the wheat.",
        "I trust you with the seed bag. Leave enough near the water for the next sleeper to plant a row.",
        (
            ("I have no seed.", "Run your hands through the grass. Bring back the fibre too.",
             "What’s the fibre for?", "Three twists of it together on a stump make cordage. You’ll need plenty for a stockpile."),
            ("How big a field?", "Four plantings will get you started. A carrot from the Hall takes as well as wheat seed.",
             "How do I till?", "Knap a hoe blade and fit a handle. That short crooked tool is a kama."),
            ("Why carry an axe?", "When the grain goes out of season I can bring timber in. Hunger costs wood as well as wheat.",
             "Who needs the grain?", "The kitchen, the brewery, the shepherd and the butcher. Ask about stores before you trade the last sack."),
        )),
    "fisher": Conversation(
        "Look at my boots. Dry. Give me a bank I can stand on beside open water and I can fish it.",
        "Brought a rod this time? Leave one in the stores if you want the bank worked while you’re away.",
        "Come here at first light. I’ll show you the bank I’d mark for a fishery.",
        (
            ("Will a pond do?", "Count four open water spaces together at least. Give me a dry step right beside them.",
             "How many rods?", "One per fisher. Three of us can share a fishery before we start crossing lines."),
            ("Why are you waiting?", "A cast takes time. If I never cast, look for a rod in the stores and a way down to the bank.",
             "Where does the catch go?", "Look in the fishery’s out crate. If the haul sits there, check the path back to storage."),
            ("Can I live off fish?", "Catch one yourself. It counts for finding food, and nobody’s had to kill a sheep.",
             "What about leather?", "Ask the hunter how to dress a hide. A meal of fish leaves the flock for wool."),
        )),
    "gardener": Conversation(
        "Leave the roots in my care. You choose where the first plants go.",
        "See the new leaves? Harvest the top of a cane and you’ll be back to cut it again.",
        "I’ll keep the garden you plant. Put the garden tools where the rest of us can reach them.",
        (
            ("Which tools?", "Shears or a knife in the stores. A garden full of ripe fruit won’t pick itself.",
             "What about berries?", "We pick the ripe bush and leave it standing. It can fruit again in that very spot."),
            ("What should I plant?", "Try a bed of crops by water. Set aside a strip for melons and pumpkins.",
             "Can you replant?", "If the season’s right, I take seed from the harvest and put it back. Start the first row yourself."),
            ("Who wants produce?", "Take some to the dyer and some to the brewer. Both can put colour in a cup.",
             "And out of season?", "I can turn to fuel. Check what the town has put away before the fruit runs out."),
        )),
    "shepherd": Conversation(
        "If it’s wool you need, come with a kama. A dead sheep gives me no second fleece.",
        "Count your wool twice. A roof and a way off that roof each take three.",
        "You can have the high pasture if you can get the hands and shears up there.",
        (
            ("A roof takes wool?", "The bed under it does. Three wool above three planks. Use the bed when the room is closed in.",
             "My stump is too small.", "Three garnet beads in each bare outer cell. Start with enough cells for two rows of three."),
            ("A way off the roof?", "A paraglider. Wool across the top, string between sticks, leather below.",
             "What if I have road gear?", "Keep it. The glider can lift you on the warm air above a fire."),
            ("What feeds your flock?", "I buy grain. A shepherd and a hungry kitchen can pull on the same sack.",
             "Where do I put shears?", "In the town stores. Mark the pasture where the flock lives and keep a way in."),
        )),
    "hunter": Conversation(
        "Count the adults before you draw. The last two of a kind are tomorrow’s herd.",
        "I hunt the wild ones. A name, a lead or a tame beast tells me to lower the bow.",
        "You’ve seen me miss. Leave room for a startled animal to run without crossing the road.",
        (
            ("I only have a blade.", "Fit a handle for a dagger. Start with two grazing animals and keep the strips.",
             "What goes in the sack?", "First make the sack. Three hides and a cordage. Keep two rawhide strips until you’ve counted your hunt."),
            ("How do I tan a hide?", "Peel two strips of bark and work them into raw hide. Hang the barked hide on a drying rack.",
             "How long?", "Give it about eight minutes. Sun and wind help, and so does a fire underneath."),
            ("Can the town hunt?", "Mark open land as a hunting ground and leave bows or crossbows in stores. Two hunters can share one ground.",
             "Why pass a whole herd?", "We spare the young. Even a crowd of calves doesn’t give me a third grown animal to shoot."),
        )),
    "cook": Conversation(
        "Eat while it’s hot. Three meals tell me you’ve learnt to feed yourself.",
        "If you’re taking grain, count what the kitchen needs. I buy meat with it.",
        "I’ll tell you where to save your last bite. Eat the fresh food here and take dried meat on the road.",
        (
            ("What if the fire dies?", "Hold the bow drill to the campfire until it catches. Don’t just lay your supper on cold ash.",
             "No bow drill yet.", "Bind one with cordage. Grass for fibre, three fibre for a length of cord."),
            ("How do I stretch a meal?", "Dry meat on a rack for the road. Variety in the pantry matters as much as another stack of the same thing.",
             "What about a board?", "Put down a cutting board if you have one. I’d eat three meals before working a hot charcoal pit."),
            ("Where can you work?", "I want a kitchen. A stove with the right room round it gives me a place to cook.",
             "What’s keeping you idle?", "Check for grain and meat first. Then check the kitchen station and whether cooking is paused."),
        )),
    "butcher": Conversation(
        "I pay for grain. Feed a pig now and you can feed a table later.",
        "Need leather as well as supper? Keep the hides apart from the meat when you come in.",
        "I’ll take the grain nobody needs for planting. Put the rest with the seed before we start.",
        (
            ("Where do I bring meat?", "A cook can turn it into meals. The preserver will want salt to go with it.",
             "What do you take?", "Grain for the stock. If you’ve only a handful left, get it growing before you sell."),
            ("I need a hide sack.", "Bring three hides and a length of cordage to the stump. Look in the Hall for spare fibre if you’re short.",
             "I only have strips.", "Keep two for the hunt tally. Ask the hunter about bark and drying before you cut up the rest."),
            ("Where does a butcher fit?", "A kitchen. Stand a smoking station there so anyone looking for my trade can find it.",
             "What if the kitchen is full?", "Two workers to a work room. Another kitchen can free a place without putting your cook out."),
        )),
    "preserver": Conversation(
        "I salt what the town can spare. If the shelves look full and my hooks are bare, ask what’s promised for supper.",
        "Smell that? Salt. Bring meat as well if you want a full larder.",
        "You remember the lean week. Count what we need to eat before you count what I can put away.",
        (
            ("Why leave meat alone?", "I work from the surplus above what the town needs. That can be less than you see on the shelf.",
             "What else must be spare?", "Salt too. Bring both above the town’s target or my work will wait."),
            ("Where should I build?", "A larder wants hooks in a working kitchen. Keep the way to stores clear.",
             "Who brings the inputs?", "The butcher for meat and the salter for salt. Both of them need a place in a kitchen too."),
            ("What can I do on foot?", "Hang meat on a drying rack. You can take jerky to a work site without waiting for us.",
             "And for the town?", "Look for the food it actually ran short of. A board ask can tell you exactly what to bring."),
        )),
    "salter": Conversation(
        "I can give the kitchen salt if you keep the fire fed. Start at the fuel bin.",
        "The preserver came by again. Before you promise our salt away, ask about the meat.",
        "Keep a little fuel for me when the furnaces start. Even a cold supper costs somebody a fire.",
        (
            ("Where does the pan go?", "Find room in a kitchen. A salt pan is my sign to anyone looking for this work.",
             "Is the pan enough?", "Check the room itself. Two workers can fill a kitchen before I even reach the door."),
            ("What do you buy?", "Fuel. If the collier can’t get timber, my fire goes out soon after.",
             "Can I protect a load?", "In your own charter town, ask about stores. You can hold goods back from road trade."),
            ("Who takes the salt?", "The preserver. Salt and meat together make stores that see us through a bad season.",
             "The hooks are empty.", "Look at what the town needs today. The preserver uses only the extra meat and extra salt."),
        )),
    "brewer": Conversation(
        "Mind the second barrel. Grain in one, produce in the other. I need both before I can sell a drink.",
        "Another round? Give the kitchen a chance at today’s grain before you sell me the lot.",
        "You know what a dry tavern sounds like. Leave fruit in the stores if you want the kegs busy.",
        (
            ("Can I set up a tavern?", "Put a keg where the room will count as a tavern. An empty corner of the field won’t do.",
             "How do I check it?", "Read the town’s rooms from the post. A missing room can leave a fine brewer out of work."),
            ("What about medicine?", "Take a fired clay cauldron to a campfire for that. Start with water.",
             "Then what?", "Add herbs and bottle the brew. Try an effect you’ve never brewed before."),
            ("Is there enough grain?", "Ask about stores. The town can want grain for supper, drink and two different herds.",
             "Who brings the fruit?", "Find the gardener. Ripe berries and cut melon both count as produce."),
        )),
}
