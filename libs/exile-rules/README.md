# exile-rules

The Friendsgiving 2027 pack's game rules as plain Java, with no Minecraft classes: the skill XP curve, calories and the
stomach, the meals x home multiplier, food tiers, shelf lives and preservation, Cooking quality and table effects
(`Cuisine`, numbers in `FoodConfig`), skills, perks and feats (`Progress`, `Perks`, `Feats`), the kitchen flood fill
(`Kitchen`), room scoring and the room flood fill, level
scaling, rarity gates, coins, inventory rows and stockpile sizes (`Inventory`, `Stockpiles`), and the knapping fit rule (`knapping.KnapGrid`, run by Exile Tinkers' knapping surface), the heat ladder (`HeatLevel`) and forging (`forging.DrawGrid`, `ForgeQuality`, `ForgeHeat`, `Temper`, run by Exile Tinkers' workpiece, #141).
The numbers come from the design document's "Content design spec" (Design tab) and are the defaults of `RulesConfig`.

Recipe rules (`recipes.RecipeRules`, `recipes.IdPatterns`): which recipes the pack's rule files remove, by id glob,
type or output, with `keep` exemptions; `tools/progression/recipe_rules.py` mirrors it and both run
`src/test/resources/recipe_rules_cases.txt`.

Exile Core compiles these sources into its jar, so the mod and these tests run the same code.

Test (needs only Maven Central): `cd libs/exile-rules && ../../gradlew test`
