package com.zsim.core.components;

public record HumanComponent(
        String firstName,
        String lastName,
        int age
) implements Component {

    public String getFullName() {
        return firstName + " " + lastName;
    }
}
