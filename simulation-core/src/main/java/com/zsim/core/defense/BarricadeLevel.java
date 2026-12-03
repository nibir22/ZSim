package com.zsim.core.defense;

public enum BarricadeLevel {

    NONE(0, 0, 0, 0, 0, 0),
    IMPROVISED(60, 120, 0, 0, 0, 0),
    REINFORCED(180, 600, 4, 0, 1, 15),
    FORTIFIED(400, 1800, 8, 4, 1, 40),
    HEAVY(800, 3600, 16, 10, 2, 70);

    private final double durability;
    private final long constructionSeconds;
    private final int wood;
    private final int metal;
    private final int tools;
    private final double requiredSkill;

    BarricadeLevel(
            double durability,
            long constructionSeconds,
            int wood,
            int metal,
            int tools,
            double requiredSkill
    ) {

        this.durability = durability;
        this.constructionSeconds = constructionSeconds;
        this.wood = wood;
        this.metal = metal;
        this.tools = tools;
        this.requiredSkill = requiredSkill;
    }

    public double getDurability() {
        return durability;
    }

    public long getConstructionSeconds() {
        return constructionSeconds;
    }

    public int getWood() {
        return wood;
    }

    public int getMetal() {
        return metal;
    }

    public int getTools() {
        return tools;
    }

    public double getRequiredSkill() {
        return requiredSkill;
    }

    public BarricadeLevel next() {

        int next = Math.min(
                ordinal() + 1,
                values().length - 1
        );

        return values()[next];
    }
}
