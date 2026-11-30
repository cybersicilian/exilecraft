package com.cybersicilian.exile_legends.folk;

/**
 * What one townsperson likes: a material (an item tag), a food (an item, and the Commons commodity it counts as)
 * and a room type. Names are what they call them out loud.
 */
public record Likes(String material, String materialName, String food, String foodName, String foodCommodity,
                    String room) {
    public Likes {
        material = material == null ? "" : material;
        materialName = materialName == null ? "" : materialName;
        food = food == null ? "" : food;
        foodName = foodName == null ? "" : foodName;
        foodCommodity = foodCommodity == null ? "" : foodCommodity;
        room = room == null ? "" : room;
    }

    public static final Likes NONE = new Likes("", "", "", "", "", "");

    /** One entry of the material pool in traits.json. */
    public record Material(String tag, String name) {
    }

    /** One entry of the food pool in traits.json. */
    public record Food(String item, String name, String commodity) {
    }
}
