import json
import random
from pathlib import Path
from collections import Counter

root = Path("content")
rng = random.Random(482910)

WIDTH = 160
HEIGHT = 200
TILE = 10

regions = []
buildings = []

templates = {
    t["id"]: t
    for t in json.loads(
        (root / "buildings/default.json").read_text()
    )
}

loot = json.loads(
    (root / "loot-tables/default.json").read_text()
)

terrain = [
    ["GRASS"] * WIDTH
    for _ in range(HEIGHT)
]


def region(x, y, w, h, kind):

    assert 0 <= x < x + w <= WIDTH
    assert 0 <= y < y + h <= HEIGHT

    regions.append({
        "x": x,
        "y": y,
        "width": w,
        "height": h,
        "terrain": kind
    })

    for ty in range(y, y + h):
        for tx in range(x, x + w):
            terrain[ty][tx] = kind


def item(resource, chance, low, high):

    return {
        "resourceType": resource,
        "probability": chance,
        "minAmount": low,
        "maxAmount": high
    }


def template(
    id, name, kind, w, h,
    residents, workers, supplies
):

    templates[id] = {
        "id": id,
        "name": name,
        "type": kind,
        "width": w,
        "height": h,
        "residentialCapacity": residents,
        "workplaceCapacity": workers,
        "lootTableId": id
    }

    loot[id] = supplies


template(
    "house_medium", "Family House",
    "RESIDENTIAL", 16, 14, 5, 0,
    [
        item("FOOD", 1, 15, 35),
        item("WATER", 1, 8, 24),
        item("WOOD", .45, 1, 5),
        item("TOOLS", .30, 1, 1),
        item("BANDAGES", .60, 1, 4)
    ]
)

template(
    "house_trailer", "Mobile Home",
    "RESIDENTIAL", 15, 8, 3, 0,
    [
        item("FOOD", 1, 8, 18),
        item("WATER", .95, 4, 12),
        item("TOOLS", .25, 1, 1)
    ]
)

template(
    "supermarket_large", "Supermarket",
    "SUPERMARKET", 55, 40, 0, 25,
    [
        item("FOOD", 1, 600, 1100),
        item("WATER", 1, 300, 600),
        item("BATTERIES", .9, 15, 50)
    ]
)

template(
    "hardware_store", "Hardware Store",
    "WORKSHOP", 35, 25, 0, 10,
    [
        item("WOOD", 1, 100, 250),
        item("METAL", 1, 50, 120),
        item("TOOLS", 1, 15, 35)
    ]
)

template(
    "mechanic_workshop", "Auto Repair",
    "WORKSHOP", 35, 25, 0, 8,
    [
        item("TOOLS", 1, 8, 20),
        item("METAL", 1, 30, 100),
        item("SPARE_PARTS", 1, 20, 50),
        item("GASOLINE", .8, 20, 60)
    ]
)

template(
    "gas_station", "Gas Station",
    "GAS_STATION", 25, 20, 0, 5,
    [
        item("GASOLINE", 1, 300, 800),
        item("DIESEL", 1, 100, 350),
        item("FOOD", 1, 30, 80),
        item("WATER", 1, 20, 60)
    ]
)

template(
    "restaurant_small", "Diner",
    "RESTAURANT", 25, 20, 0, 8,
    [
        item("FOOD", 1, 100, 250),
        item("WATER", 1, 50, 120)
    ]
)

template(
    "school_medium", "School",
    "SCHOOL", 65, 45, 0, 30,
    [
        item("FOOD", 1, 80, 200),
        item("WATER", 1, 80, 200),
        item("MEDICAL_SUPPLIES", .7, 5, 15)
    ]
)

template(
    "fire_station", "Fire Station",
    "FIRE_STATION", 40, 30, 0, 15,
    [
        item("TOOLS", 1, 8, 20),
        item("MEDICAL_SUPPLIES", 1, 15, 40),
        item("WATER", 1, 30, 80)
    ]
)

template(
    "gun_shop", "Sporting Goods Store",
    "OTHER", 25, 20, 0, 4,
    [
        item("WEAPONS", 1, 5, 12),
        item("AMMUNITION", 1, 100, 300)
    ]
)

template(
    "office_small", "Office Building",
    "OFFICE", 30, 24, 0, 20,
    [
        item("FOOD", .8, 10, 30),
        item("WATER", .9, 10, 40),
        item("ELECTRONICS", 1, 5, 20)
    ]
)

# Wilderness and farmland.

region(0, 0, 30, 110, "FOREST")
region(130, 0, 30, 200, "FOREST")
region(0, 155, 30, 45, "FOREST")

region(0, 115, 25, 35, "WATER")
region(25, 119, 3, 27, "SAND")

region(90, 8, 36, 24, "FARMLAND")
region(35, 8, 30, 22, "FARMLAND")
region(90, 190, 36, 10, "FARMLAND")

# Main highway.

region(76, 0, 4, HEIGHT, "ROAD")

# Residential streets.

for y in [40, 65, 90, 115, 140, 165]:

    region(30, y, 100, 2, "ROAD")

for x in [30, 48, 65, 90, 108, 128]:

    region(x, 40, 2, 127, "ROAD")

# Northern industrial access.

region(30, 185, 100, 3, "ROAD")
region(48, 165, 2, 23, "ROAD")
region(108, 165, 2, 23, "ROAD")

# Rural access tracks.

region(52, 18, 24, 1, "DIRT")
region(52, 18, 1, 22, "DIRT")
region(80, 18, 30, 1, "DIRT")
region(109, 18, 1, 22, "DIRT")


def place(id, x, y, strict=True):

    t = templates[id]

    w = t["width"]
    h = t["height"]

    if not (
        0 <= x and 0 <= y
        and x + w <= WIDTH * TILE
        and y + h <= HEIGHT * TILE
    ):
        if strict:
            raise ValueError(f"Outside map: {id}")
        return False

    x0 = int(x // TILE)
    y0 = int(y // TILE)

    x1 = int((x + w - .001) // TILE)
    y1 = int((y + h - .001) // TILE)

    for ty in range(y0, y1 + 1):
        for tx in range(x0, x1 + 1):

            if terrain[ty][tx] in {
                "ROAD", "WATER", "SAND"
            }:
                if strict:
                    raise ValueError(
                        f"{id} overlaps terrain at {x},{y}"
                    )
                return False

    for other in buildings:

        ot = templates[other["templateId"]]

        ox, oy = other["x"], other["y"]

        overlap = (
            x < ox + ot["width"] + 3
            and x + w + 3 > ox
            and y < oy + ot["height"] + 3
            and y + h + 3 > oy
        )

        if overlap:

            if strict:
                raise ValueError(
                    f"Overlapping building: {id} at {x},{y}"
                )

            return False

    buildings.append({
        "id": len(buildings) + 1,
        "templateId": id,
        "x": x,
        "y": y
    })

    return True


# Shops and public services beside the highway.

for id, x, y in [
    ("supermarket_large", 690, 450),
    ("gas_station", 810, 450),
    ("pharmacy_small", 700, 700),
    ("hospital_medium", 810, 700),
    ("restaurant_small", 700, 950),
    ("police_station", 810, 950),
    ("hardware_store", 700, 1200),
    ("fire_station", 810, 1200),
    ("gun_shop", 700, 1450),
    ("office_small", 810, 1450),
    ("school_medium", 330, 950),
    ("supermarket_large", 1120, 1200)
]:
    place(id, x, y)

# Industrial district.

place("warehouse_large", 340, 1710)
place("warehouse_large", 920, 1710)
place("mechanic_workshop", 550, 1720)
place("hardware_store", 1150, 1720)

# Isolated rural homes.

place("farm_small", 430, 220)
place("farm_small", 580, 250)
place("farm_small", 980, 220)
place("farm_small", 1190, 250)
place("farm_small", 1180, 1920)

# Residential plots in connected street blocks.

for bottom in [40, 65, 90, 115, 140]:

    for left, right in [
        (32, 48),
        (50, 65),
        (92, 108),
        (110, 128)
    ]:

        for y in [
            (bottom + 4) * TILE,
            (bottom + 21) * TILE
        ]:

            for x in range(
                left * TILE + 8,
                right * TILE - 20,
                32
            ):

                kind = rng.choices(
                    [
                        "house_small",
                        "house_medium",
                        "house_trailer"
                    ],
                    weights=[55, 35, 10]
                )[0]

                place(
                    kind,
                    x + rng.randint(-2, 2),
                    y + rng.randint(-2, 2),
                    strict=False
                )


def write(path, data):

    path.parent.mkdir(
        parents=True, exist_ok=True
    )

    path.write_text(
        json.dumps(data, indent=2) + "\n"
    )


write(
    root / "maps/harlow_town_v1.json",
    {
        "id": "harlow_town_v1",
        "name": "Harlow Town",
        "width": WIDTH,
        "height": HEIGHT,
        "tileSize": float(TILE),
        "terrainRegions": regions,
        "buildings": buildings
    }
)

write(
    root / "buildings/harlow_town.json",
    list(templates.values())
)

write(
    root / "loot-tables/harlow_town.json",
    loot
)

scenario = {
    "name": "Harlow Town - Before the Outbreak",
    "mapFile": "maps/harlow_town_v1.json",
    "buildingTemplatesFile": "buildings/harlow_town.json",
    "lootTablesFile": "loot-tables/harlow_town.json",
    "seed": 482910,
    "outbreakAge": 0
}

write(
    root / "scenarios/harlow_town.json",
    scenario
)

capacity = sum(
    templates[b["templateId"]]["residentialCapacity"]
    for b in buildings
)

print("Map generated successfully.")
print(f"Map dimensions: {WIDTH*TILE} x {HEIGHT*TILE} m")
print(f"Buildings: {len(buildings)}")
print(f"Residential capacity: {capacity}")

for name, count in sorted(
    Counter(
        b["templateId"] for b in buildings
    ).items()
):
    print(f"  {name}: {count}")
