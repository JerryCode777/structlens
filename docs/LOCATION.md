# Location and context

Where a building is changes what is worth asking about it: the ground it stands on, the water it
sees, what it is built of. StructLens asks for the place in the coarsest way that is still useful
and never assumes anything from the name of a place.

## What is stored, and what is not

`BuildingLocation` (in `core/domain`) holds:

- the country (ISO 3166-1 code and name),
- the first-level division (a department in Peru, a state or region elsewhere),
- optionally the second level (a province in Peru),
- the kind of land the owner picks: coast, highlands, rainforest, other or not sure,
- town or countryside, or not sure.

There is no street address and there are no coordinates, for the same reason the app strips the
metadata of photographs. The picker says so on screen.

The typed `country` and `region` of older files keep working. `BuildingProfile.declaredPlace` is the
one place to read the location from: it uses the structured location while it still agrees with the
typed fields and falls back to them otherwise. `BuildingProfile.withPlace` writes both.

## The picker

`features/location/LocationPicker` works offline: no map service, no tiles, no network and no
library. For Peru it draws the 24 departments and Callao on a canvas and selects the one that is
tapped; a searchable list next to the map offers exactly the same choices and is what a screen
reader or a keyboard uses. Callao is smaller than a fingertip on the map and is chosen from the
list. For any other country the region is typed.

### Map data

| | |
|---|---|
| Title | Admin 1 – States, Provinces (1:10m Cultural Vectors), version 5.1.1 |
| Publisher | Natural Earth (naturalearthdata.com) |
| Licence | Public domain; free to use, modify and redistribute without permission |

How `core/location/PeruOutlineData.kt` was made from it:

1. the 26 features of Peru were taken from the source;
2. "Lima" and "Lima Province" were merged into the department of Lima, which gives 25 outlines;
3. shared borders were simplified together (weighted Visvalingam, 16 % of the points kept), so
   neighbours still meet along the same points;
4. islands under 200 km² were dropped;
5. coordinates were rounded to a hundredth of a degree.

The result is about 1 550 points in a 23 KB Kotlin file. It is a drawing to tap on: it is far too
coarse to decide where a border runs and it is not an authority on any boundary.

### Names

The 25 first-level divisions and their 196 provinces in `core/location/PeruDivisions.kt` are plain
names, written in Spanish in every language. The number of provinces per department is checked by a
test. The list of countries in `core/domain/Countries.kt` is likewise only names and codes.

## What the engine does with it

- **Inspection plan by construction system.** A timber and a steel building are asked for the same
  parts as any framed building, in their own words: posts and their base, connections, braces and
  roof timbers for timber; column bases, bolts, welds and braces for steel. Adobe and brick without
  columns keep their wall-bearing plan.
- **Context questions.** `contextQuestionsFor(profile)` returns the yes / no / not sure questions
  that the declared kind of land and material call for (flooding or a river nearby, timber touching
  the ground or decaying, the base of earthen walls getting wet, a heavy roof on earthen walls, rust
  near the sea). Each has one rule, which fires only on a "yes" and says what a professional should
  check. No rule reads the name of a place.
- **No typical material per region.** StructLens has no source for what is usually built where, so
  it has no such table and never remarks that a material is unusual for a place.
- **Report.** The report carries a "Location and context" block (`LocationContext`): the place, the
  kind of land, the answers to the context questions, all labelled as declared by the owner.

## The interview

The assistant can record two things about the place, each a choice from a short list and only from
what the owner has just said: the kind of land and town or countryside. It can also record the
answer to a context question, but only while that question is asked for the building; an answer to
any other is refused. It cannot record a country's division or a province: those are picked in the
app. The inspection status it reads has a `place` section that lists what is still unknown about
the place and the context questions that apply, with their answers.

## Seismic zone: a mechanism without data

StructLens does **not** assign seismic zones. What exists is the mechanism:

- `SeismicZoneTable` in the regional seam (`RegionalAssessmentStrategy.seismicZones`);
- `PeruRegionalStrategy`, which applies when the declared country is Peru and whose table is
  **empty, pending owner verification against the national seismic design standard**;
- `core/assessment/PeruSeismicZoneData.kt`, a template that lists every province with the value
  `null`, and a source that is also `null`.

While the table is empty the report says that StructLens states no seismic zone for the location
and that the professional should confirm it. Once a verified value and its source are filled in,
the report repeats the zone label next to the title and publisher of the standard and still asks
the professional to confirm it. Only the label is ever shown: no zone factor, no acceleration.

To fill the table, follow the steps written at the top of `PeruSeismicZoneData.kt`. In short: name
the standard (title and publisher only), copy the label of each province exactly as the standard
writes it, and leave `null` wherever the standard does not give one zone for the whole province.
