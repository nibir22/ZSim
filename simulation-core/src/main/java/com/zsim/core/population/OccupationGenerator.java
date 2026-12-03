package com.zsim.core.population;

import com.zsim.core.components.*;
import com.zsim.core.entities.Entity;
import com.zsim.core.generation.SeedManager;
import com.zsim.core.occupation.OccupationType;
import com.zsim.core.navigation.GridPoint;
import com.zsim.core.skills.SkillType;
import com.zsim.core.world.WorldState;
import com.zsim.core.world.terrain.TileMap;
import com.zsim.core.world.buildings.BuildingType;
import com.zsim.core.world.buildings.BuildingTemplateRegistry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class OccupationGenerator {

    private static final double MAX_WALKING_COMMUTE = 2_500;
    private final BuildingTemplateRegistry registry;

    private record Workplace(
            Entity entity,
            BuildingType type,
            WorkplaceComponent component,
            PositionComponent position
    ) {
    }

    public OccupationGenerator(
            BuildingTemplateRegistry registry
    ) {
        this.registry = registry;
    }

    public void generate(WorldState world) {

        SeedManager seeds =
                new SeedManager(world.getSeed());

        List<Workplace> workplaces = new ArrayList<>();
        List<Entity> humans = new ArrayList<>();

        for (Entity entity : world.getEntities()) {

            if (entity.hasComponent(HumanComponent.class)) {
                humans.add(entity);
                continue;
            }

            BuildingComponent building = entity
                    .getComponent(BuildingComponent.class)
                    .orElse(null);

            if (building == null) {
                continue;
            }

            var template = registry.get(
                    building.templateId()
            );

            WorkplaceComponent component = entity
                    .getComponent(WorkplaceComponent.class)
                    .orElseGet(() -> {

                        var created = new WorkplaceComponent(
                                template.workplaceCapacity()
                        );

                        entity.addComponent(created);

                        return created;
                    });

            boolean usable = entity
                    .getComponent(StructuralIntegrityComponent.class)
                    .map(integrity ->
                            integrity.getIntegrity() >= 40)
                    .orElse(false);

            PositionComponent position = entity.getComponent(PositionComponent.class).orElse(null);
            if (component.getCapacity() > 0 && usable && position != null) {

                workplaces.add(new Workplace(
                        entity,
                        template.type(),
                        component,
                        position
                ));
            }
        }

        Collections.shuffle(
                humans,
                seeds.createRandom("occupation/assignment-order")
        );

        for (Entity human : humans) {

            if (human.hasComponent(OccupationComponent.class)) {
                continue;
            }

            int age = human
                    .getComponent(HumanComponent.class)
                    .orElseThrow()
                    .age();

            Random random = seeds.createRandom(
                    "occupation/" + human.getId()
            );

            if (age < 18) {

                assign(
                        human,
                        OccupationType.CHILD,
                        null,
                        random
                );

                continue;
            }

            if (age >= 67) {

                assign(
                        human,
                        OccupationType.RETIRED,
                        null,
                        random
                );

                continue;
            }

            // Some working-age adults remain unemployed.
            if (random.nextDouble() < 0.06) {

                assign(
                        human,
                        OccupationType.UNEMPLOYED,
                        null,
                        random
                );

                continue;
            }

            PositionComponent home = human.getComponent(PositionComponent.class).orElse(null);
            List<Workplace> reachable = workplaces.stream()
                    .filter(workplace -> workplace.component().getAvailablePositions() > 0)
                    .filter(workplace -> home == null || reachableCommute(world, home, workplace.position()))
                    .toList();

            int available = reachable.stream()
                    .mapToInt(w ->
                            w.component().getAvailablePositions())
                    .sum();

            if (available == 0) {

                assign(
                        human,
                        OccupationType.UNEMPLOYED,
                        null,
                        random
                );

                continue;
            }

            // Select a workplace weighted by available jobs.
            int choice = random.nextInt(available);

            for (Workplace workplace : reachable) {

                int positions = workplace.component()
                        .getAvailablePositions();

                if (choice >= positions) {
                    choice -= positions;
                    continue;
                }

                OccupationType occupation = chooseOccupation(
                        workplace.type(),
                        age,
                        random
                );

                if (workplace.component()
                        .addEmployee(human.getId())) {

                    assign(
                            human,
                            occupation,
                            workplace.entity().getId(),
                            random
                    );
                }

                break;
            }
        }
    }

    private boolean reachableCommute(WorldState world, PositionComponent from, PositionComponent to) {
        TileMap map = world.getTileMap();
        double dx = from.x() - to.x();
        double dy = from.y() - to.y();
        if (dx * dx + dy * dy > MAX_WALKING_COMMUTE * MAX_WALKING_COMMUTE) {
            return false;
        }

        double size = map.getTileSize();
        int fromX = (int) Math.floor(from.x() / size);
        int fromY = (int) Math.floor(from.y() / size);
        int toX = (int) Math.floor(to.x() / size);
        int toY = (int) Math.floor(to.y() / size);
        return map.isInside(fromX, fromY) && map.isInside(toX, toY)
                && (map.areConnected(fromX, fromY, toX, toY)
                        || world.hasFerryConnection(new GridPoint(fromX, fromY), new GridPoint(toX, toY)));
    }

    private OccupationType chooseOccupation(
            BuildingType type,
            int age,
            Random random
    ) {

        return switch (type) {

            case HOSPITAL -> {

                double roll = random.nextDouble();

                if (age >= 26 && roll < 0.20) {
                    yield OccupationType.DOCTOR;
                }

                if (age >= 22 && roll < 0.75) {
                    yield OccupationType.NURSE;
                }

                yield OccupationType.SERVICE_WORKER;
            }

            case PHARMACY ->
                    age >= 24
                            ? OccupationType.PHARMACIST
                            : OccupationType.SHOP_WORKER;

            case POLICE_STATION ->
                    age >= 21
                            ? OccupationType.POLICE_OFFICER
                            : OccupationType.OFFICE_WORKER;

            case FIRE_STATION ->
                    OccupationType.FIREFIGHTER;

            case FARM ->
                    OccupationType.FARMER;

            case WORKSHOP ->
                    random.nextBoolean()
                            ? OccupationType.MECHANIC
                            : OccupationType.CONSTRUCTION_WORKER;

            case WAREHOUSE ->
                    OccupationType.WAREHOUSE_WORKER;

            case SUPERMARKET, GAS_STATION ->
                    OccupationType.SHOP_WORKER;

            case SCHOOL ->
                    age >= 23
                            ? OccupationType.TEACHER
                            : OccupationType.SERVICE_WORKER;

            case OFFICE, GOVERNMENT ->
                    OccupationType.OFFICE_WORKER;

            default ->
                    OccupationType.SERVICE_WORKER;
        };
    }

    private void assign(
            Entity human,
            OccupationType occupation,
            Long workplaceId,
            Random random
    ) {

        human.addComponent(
                new OccupationComponent(
                        occupation,
                        workplaceId
                )
        );

        SkillComponent skills = human
                .getComponent(SkillComponent.class)
                .orElseThrow();

        switch (occupation) {

            case DOCTOR -> {
                train(skills, SkillType.MEDICINE, 75, 95, random);
                train(skills, SkillType.FIRST_AID, 65, 90, random);
            }

            case NURSE -> {
                train(skills, SkillType.MEDICINE, 50, 80, random);
                train(skills, SkillType.FIRST_AID, 70, 95, random);
            }

            case PHARMACIST -> {
                train(skills, SkillType.MEDICINE, 55, 80, random);
            }

            case POLICE_OFFICER -> {
                train(skills, SkillType.FITNESS, 45, 80, random);
                train(skills, SkillType.COMBAT, 35, 75, random);
                train(skills, SkillType.NEGOTIATION, 40, 75, random);
                train(skills, SkillType.FIRST_AID, 25, 55, random);
            }

            case FIREFIGHTER -> {
                train(skills, SkillType.FITNESS, 55, 85, random);
                train(skills, SkillType.FIRST_AID, 45, 80, random);
            }

            case FARMER -> {
                train(skills, SkillType.AGRICULTURE, 65, 95, random);
                train(skills, SkillType.MECHANICS, 30, 65, random);
            }

            case MECHANIC -> {
                train(skills, SkillType.MECHANICS, 65, 95, random);
                train(skills, SkillType.ELECTRONICS, 25, 60, random);
            }

            case CONSTRUCTION_WORKER -> {
                train(skills, SkillType.CONSTRUCTION, 65, 90, random);
                train(skills, SkillType.CARPENTRY, 45, 85, random);
            }

            case WAREHOUSE_WORKER -> {
                train(skills, SkillType.LOGISTICS, 40, 75, random);
            }

            case SHOP_WORKER -> {
                train(skills, SkillType.NEGOTIATION, 25, 55, random);
                train(skills, SkillType.LOGISTICS, 20, 50, random);
            }

            case TEACHER -> {
                train(skills, SkillType.TEACHING, 60, 90, random);
            }

            case OFFICE_WORKER -> {
                train(skills, SkillType.LOGISTICS, 25, 55, random);
            }

            case RETIRED -> {

                SkillType[] previousSkills = {
                        SkillType.MECHANICS,
                        SkillType.AGRICULTURE,
                        SkillType.COOKING,
                        SkillType.CARPENTRY,
                        SkillType.TEACHING,
                        SkillType.CONSTRUCTION
                };

                SkillType previous = previousSkills[
                        random.nextInt(previousSkills.length)
                ];

                train(skills, previous, 40, 80, random);
            }

            default -> {
                // Keep the character's existing skills.
            }
        }
    }

    private void train(
            SkillComponent skills,
            SkillType skill,
            double minimum,
            double maximum,
            Random random
    ) {

        double level = minimum
                + random.nextDouble() * (maximum - minimum);

        skills.setLevel(
                skill,
                Math.max(skills.getLevel(skill), level)
        );
    }
}
