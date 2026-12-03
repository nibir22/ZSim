"""Generate the Harlow County maps from the shared building catalog."""
from pathlib import Path
import argparse
import json
import random

CONTENT = Path(__file__).resolve().parents[1] / "content"
WIDTH, HEIGHT, TILE_SIZE = 1000, 660, 20
SEED = 482910


def generate(templates, expanded=False, full=False):
    rng = random.Random(SEED)
    terrain = []
    buildings = []
    footprints = []

    def region(x, y, width, height, kind):
        terrain.append(dict(x=x, y=y, width=width, height=height, terrain=kind))

    def place(kind, x, y, *, staffed_perimeter=None):
        template = templates[kind]
        bounds = (x * TILE_SIZE + 2, y * TILE_SIZE + 2,
                  x * TILE_SIZE + 2 + template["width"], y * TILE_SIZE + 2 + template["height"])
        left, top, right, bottom = bounds
        assert 0 <= left < right <= WIDTH * TILE_SIZE
        assert 0 <= top < bottom <= HEIGHT * TILE_SIZE
        assert not any(left < x2 and right > x1 and top < y2 and bottom > y1
                       for x1, y1, x2, y2 in footprints), (kind, x, y)
        for ty in range(int(top) // TILE_SIZE, (int(bottom) - 1) // TILE_SIZE + 1):
            for tx in range(int(left) // TILE_SIZE, (int(right) - 1) // TILE_SIZE + 1):
                surface = next((r["terrain"] for r in reversed(terrain)
                                if r["x"] <= tx < r["x"] + r["width"]
                                and r["y"] <= ty < r["y"] + r["height"]), "GRASS")
                assert surface not in {"WATER", "ROAD"}, (kind, x, y, surface)
        footprints.append(bounds)
        placement = dict(id=len(buildings) + 1, templateId=kind, x=left, y=top)
        if staffed_perimeter:
            placement["staffedPerimeter"] = staffed_perimeter
        buildings.append(placement)

    region(0, 0, 330, 165, "FOREST")
    region(40, 390, 345, 270, "FOREST")
    region(410, 15, 235, 185, "FOREST")
    region(366, 0, 22, HEIGHT, "WATER")
    region(702, 332, 146, 150, "WATER")
    region(725, 385, 34, 32, "FOREST")
    region(778, 154, 182, 72, "FARMLAND")
    region(829, 511, 109, 80, "FARMLAND")

    # The highway is the only road across the river and the bridge is three lanes wide.
    region(15, 244, 956, 3, "ROAD")
    region(112, 165, 2, 222, "ROAD")
    region(266, 166, 2, 218, "ROAD")
    region(503, 195, 2, 145, "ROAD")
    region(813, 163, 2, 81, "ROAD")
    region(912, 246, 2, 311, "ROAD")
    region(651, 244, 2, 152, "ROAD")
    region(651, 395, 43, 2, "ROAD")

    place("hospital_medium", 120, 236)
    place("pharmacy_small", 132, 237)
    place("police_station", 144, 237)
    place("fire_station", 154, 237)
    place("school_medium", 164, 236)
    place("supermarket_large", 177, 237)
    place("office_small", 188, 237)
    place("warehouse_large", 320, 237)
    place("mechanic_workshop", 333, 237)
    place("hardware_store", 339, 237)
    place("gas_station", 398, 242)
    place("gun_shop", 529, 237)
    place("pharmacy_small", 537, 237)
    place("restaurant_small", 462, 251)

    for y in range(178, 222, 11):
        region(120, y, 142, 1, "ROAD")
    for y in range(263, 350, 12):
        region(120, y, 142, 1, "ROAD")

    def houses(x_positions, y_positions):
        for y in y_positions:
            for x in x_positions:
                place(rng.choices(("house_small", "house_medium", "house_trailer"),
                                  (6, 3, 1))[0], x, y)

    # About 70 percent of housing in the main city, with distinct settlements in the east.
    houses(range(122, 245, 5), (180, 184, 191, 195, 202, 206, 213, 217,
                                265, 270, 277, 282, 289, 294, 301, 306))
    houses(range(465, 561, 6), (218, 223, 229, 254, 260, 266))
    houses(range(656, 696, 5), (377, 382, 387, 400, 406, 412))
    place("gas_station", 656, 392)
    place("restaurant_small", 662, 392)
    place("pharmacy_small", 668, 392)
    region(730, 390, 9, 9, "FARMLAND")
    place("farm_small", 732, 395)
    place("house_small", 735, 395)
    place("house_small", 745, 402)
    for x, y in ((808, 176), (822, 184), (832, 199), (858, 173), (899, 203),
                 (836, 520), (859, 544), (881, 531), (924, 551)):
        place("farm_small", x, y)

    parking = [(x, y) for x in range(125, 245, 20)
               for y in (178, 189, 200, 211, 263, 275, 287, 299)]
    parking += [(x, 245) for x in (121, 165, 215, 284, 319, 398, 463, 503, 548, 651, 813, 912)]
    parking += [(503, y) for y in (218, 228, 254, 260, 266)]
    parking += [(x, 395) for x in (651, 659, 672, 686)]
    if expanded or full:
        def apartment_district(columns, rows, road_start, road_end):
            for y in rows:
                region(road_start, y - 1, road_end - road_start + 1, 1, "ROAD")
                for x in columns:
                    place("apartment_block", x, y)
                if (y - rows.start) // rows.step % 3 == 0:
                    parking.append((road_start + 2, y - 1))

        # Infill west of the existing city and outside the eastern market town.
        region(23, 174, 2, 71, "ROAD")
        apartment_district(range(28, 109, 7), range(176, 236, 5), 23, 113)
        region(643, 204, 2, 42, "ROAD")
        apartment_district(range(568, 640, 8), range(206, 241, 5), 566, 644)

        place("supermarket_large", 27, 238)
        place("school_medium", 52, 237)
        place("pharmacy_small", 80, 238)
        place("pharmacy_small", 104, 238)
        place("supermarket_medium", 586, 240)
        place("school_medium", 616, 240)

    if full:
        # The city spreads north through the foothills and south of the highway.
        # The east-bank towns share the river crossing and the lake's existing ferry.
        for x, y, height in ((22, 65, 110), (112, 55, 111), (266, 61, 106),
                             (346, 55, 191), (24, 245, 240), (112, 384, 101),
                             (266, 383, 103), (395, 79, 167), (503, 78, 118),
                             (518, 404, 149), (651, 396, 161)):
            region(x, y, 2, height, "ROAD")
        region(112, 384, 156, 2, "ROAD")
        region(518, 405, 135, 2, "ROAD")

        apartment_district(range(30, 101, 7), range(67, 158, 5), 22, 113)
        apartment_district(range(125, 261, 8), range(67, 158, 6), 112, 267)
        apartment_district(range(277, 343, 7), range(64, 145, 5), 266, 347)
        apartment_district(range(34, 107, 7), range(371, 481, 5), 24, 113)
        apartment_district(range(129, 260, 8), range(358, 479, 6), 112, 267)
        apartment_district(range(400, 497, 8), range(81, 182, 6), 395, 504)
        apartment_district(range(525, 645, 8), range(430, 540, 6), 518, 652)
        apartment_district(range(864, 902, 7), range(375, 442, 6), 860, 913)
        region(860, 374, 2, 68, "ROAD")

        # Service streets sit along the edges of the residential districts.
        service_streets = (
            (23, 112, 160, 162),
            (112, 345, 51, 53),
            (24, 267, 485, 487),
            (395, 504, 187, 189),
            (518, 652, 542, 544),
            (860, 913, 444, 446),
        )
        for first, last, road_y, building_y in service_streets:
            region(first, road_y, last - first + 1, 1, "ROAD")
            place("supermarket_large", first + 5, building_y)
            place("school_medium", first + 12, building_y)
            place("pharmacy_small", first + 21, building_y)
            place("police_station", first + 26, building_y)
            place("fire_station", first + 32, building_y)
            place("hospital_medium", first + 38, building_y)
            for x in range(first + 46, last - 2, 5):
                place("office_small", x, building_y)
                parking.append((x, road_y))

        # Highway industrial lots and the remote farm roads remain separate from housing.
        region(298, 250, 50, 2, "ROAD")
        region(344, 244, 2, 10, "ROAD")
        place("warehouse_distribution", 302, 253, staffed_perimeter="REINFORCED")
        place("mechanic_workshop", 314, 253)
        place("hardware_store", 324, 253)
        place("warehouse_large", 331, 253)
        region(823, 245, 2, 86, "ROAD")
        region(825, 328, 72, 2, "ROAD")
        for x, y in ((809, 217), (831, 220), (872, 181), (900, 217),
                     (840, 563), (873, 568), (891, 548), (918, 568)):
            place("farm_small", x, y)

    evacuation_exits = []
    if expanded or full:
        region(969, 244, 31, 3, "ROAD")
        evacuation_exits.append(dict(name="Eastern highway exit", tileX=999, tileY=245))
    if full:
        region(346, 0, 2, 55, "ROAD")
        evacuation_exits.append(dict(name="Northern road exit", tileX=346, tileY=0))

    vehicles = [dict(id=len(buildings) + index + 1, tileX=x, tileY=y,
                     range=rng.randint(4000, 10000))
                for index, (x, y) in enumerate(parking)]
    if full:
        condition_rng = random.Random(SEED + 1)
        for vehicle in vehicles:
            worn = condition_rng.random() < 0.12
            vehicle["condition"] = condition_rng.randint(6, 20) if worn else condition_rng.randint(60, 100)

    ferries = [dict(id=len(buildings) + len(vehicles) + 1,
                    mainlandX=701, mainlandY=395, islandX=725, islandY=395)]
    if full:
        map_id, name = "harlow_county_full", "Harlow County Full"
    elif expanded:
        map_id, name = "harlow_county", "Harlow County"
    else:
        map_id, name = "harlow_county_preview", "Harlow County Preview"
    return dict(id=map_id, name=name, width=WIDTH,
                height=HEIGHT, tileSize=float(TILE_SIZE), terrainRegions=terrain, buildings=buildings,
                vehicles=vehicles, ferries=ferries, evacuationExits=evacuation_exits)


def write_map(path, data):
    # Keep one feature per line so maps remain easy to review.
    with path.open("w", encoding="utf-8") as file:
        file.write("{\n")
        for key in ("id", "name", "width", "height", "tileSize"):
            file.write(f'  "{key}": {json.dumps(data[key])},\n')
        arrays = ("terrainRegions", "buildings", "vehicles", "ferries")
        if data["evacuationExits"]:
            arrays += ("evacuationExits",)
        for index, key in enumerate(arrays):
            file.write(f'  "{key}": [\n')
            file.write(",\n".join("    " + json.dumps(item) for item in data[key]))
            file.write("\n  ]" + ("," if index < len(arrays) - 1 else "") + "\n")
        file.write("}\n")


if __name__ == "__main__":
    catalog = json.loads((CONTENT / "buildings/harlow_town.json").read_text())
    parser = argparse.ArgumentParser(description=__doc__)
    scale = parser.add_mutually_exclusive_group()
    scale.add_argument("--expanded", action="store_true", help="Generate the 5,000-resident county")
    scale.add_argument("--full", action="store_true", help="Generate the 40,000-resident county")
    args = parser.parse_args()
    county = generate({template["id"]: template for template in catalog},
                      expanded=args.expanded, full=args.full)
    target = CONTENT / "maps" / (county["id"] + ".json")
    write_map(target, county)
    print(f"Generated {county['name']} with {len(county['buildings'])} buildings.")
