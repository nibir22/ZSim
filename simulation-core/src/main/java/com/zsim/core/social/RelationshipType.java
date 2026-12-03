package com.zsim.core.social;

public enum RelationshipType {

    PARENT,
    CHILD,
    PARTNER,
    SIBLING,
    GRANDPARENT,
    GRANDCHILD,
    ROOMMATE,
    FRIEND,
    ACQUAINTANCE,
    COLLEAGUE;

    public RelationshipType reciprocal() {

        return switch (this) {

            case PARENT -> CHILD;
            case CHILD -> PARENT;

            case GRANDPARENT -> GRANDCHILD;
            case GRANDCHILD -> GRANDPARENT;

            default -> this;
        };
    }
}
