package com.zsim.core.components;

import com.zsim.core.social.Relationship;
import com.zsim.core.social.RelationshipType;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class RelationshipComponent implements Component {

    private final Map<Long, Relationship> relationships =
            new LinkedHashMap<>();

    public void addRelationship(
            long targetId,
            RelationshipType type,
            double affinity
    ) {

        Relationship relationship = new Relationship(
                targetId,
                type,
                affinity
        );

        relationships.put(targetId, relationship);
    }

    public Optional<Relationship> getRelationship(long targetId) {

        return Optional.ofNullable(
                relationships.get(targetId)
        );
    }

    public boolean knows(long targetId) {
        return relationships.containsKey(targetId);
    }

    public void removeRelationship(long targetId) {
        relationships.remove(targetId);
    }

    public Collection<Relationship> getRelationships() {
        return List.copyOf(relationships.values());
    }

    public List<Relationship> getRelationships(
            RelationshipType type
    ) {

        return relationships.values()
                .stream()
                .filter(r -> r.getType() == type)
                .toList();
    }

    public int size() {
        return relationships.size();
    }
}
