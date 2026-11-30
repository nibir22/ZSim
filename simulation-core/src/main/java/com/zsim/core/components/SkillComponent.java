package com.zsim.core.components;

import com.zsim.core.skills.SkillType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public final class SkillComponent implements Component {

    private final Map<SkillType, Double> skills =
            new EnumMap<>(SkillType.class);

    public double getLevel(SkillType skill) {

        return skills.getOrDefault(
                Objects.requireNonNull(skill),
                0.0
        );
    }

    public void setLevel(
            SkillType skill,
            double level
    ) {

        if (!Double.isFinite(level)
                || level < 0
                || level > 100) {

            throw new IllegalArgumentException(
                    "Skill level must be between 0 and 100."
            );
        }

        skills.put(
                Objects.requireNonNull(skill),
                level
        );
    }

    public void improve(
            SkillType skill,
            double amount
    ) {

        if (!Double.isFinite(amount) || amount < 0) {
            throw new IllegalArgumentException(
                    "Invalid skill improvement."
            );
        }

        setLevel(skill, Math.min(
                100, getLevel(skill) + amount
        ));
    }

    public Map<SkillType, Double> getSkills() {
        return Map.copyOf(skills);
    }
}
