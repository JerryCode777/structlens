# Architecture

## Two modes in one app

StructLens is a building game first and a professional tool second, and the two share no data.

- **The game** (`core/game`, `core/coach`, `features/game`): a story of commissions from invented
  clients, a tutorial on a training building, nineteen levels that are whole buildings in plan with
  storeys (each line of the plan solved as a flat frame) and a free building site. The twelve
  elevation levels of the first version stay in the code as the check of the building engine. A
  build is tested by a plane-frame solver in up to four phases (dead load, people, wind, shaking; the
  wind drops before the ground shakes, so the two are never tested together); the engine itself
  decides what stands, and an optional AI coach only reads the record. Everything in it is a game value and none of it describes a
  real building. See "The building game" in [METHODOLOGY_AND_SAFETY.md](METHODOLOGY_AND_SAFETY.md).
- **Professional mode** (everything else below): an AI reads a hand-drawn plan of a real home and asks
  what it does not show, and a deterministic rule engine lists what an engineer should check first.
  It gives no stars and no stand-or-fall verdict, and the game's engine never simulates a drawn or
  assessed home: `core/game` imports nothing of an assessment, and a test reads the sources to hold it.

The app opens on the game's title. A new player first sees the opening story (`GameStoryIntro`), gives
a name and plays the tutorial. The levels are plots along the road of a town (`GameMapScreen`,
`GameTown`): after the tutorial and after each level passed the engineer walks to the next plot, and its
level opens on arrival. A level that stands shows its lesson (`LessonCard`) before the result.
The title has one big Play and no other way in: Play leads into the town, where everything is.
Professional mode is reached from the player's own home in the town (`GameTownPlaces`), and starts on
its drawing board. Professional mode is drawn
in the game's look (its palette, signboard cards and game buttons) and keeps its own words, rules and
data.

## The game's 3D view

`features/game/scene3d` draws a level's building in 3D beside its plan and frame. Like the model of a
home below, it is shared Kotlin on a Compose canvas with no 3D engine, and the same building model, with
the same part ids, as the plan and the frames. What it adds is decoration, and none of it changes a
result:

- **The site.** The building stands on its footings on grass, under a sky with hills and a tree
  (`GameBuildingScene`, `GameScene`); scenery between the camera and the building fades.
- **The test.** The building moves as its test solved it, drawn larger and saying so. While a wind step
  plays, the wind blows: streaks drift, the tree leans and a flag flaps (`GameWind3D`). A building that
  cannot stand comes down from the same fall its frame shows (`BuildingFall`), and says the fall is only
  for show.
- **The finish.** After a test that stands, the building is finished floor by floor as the space its
  client asked for, from a small look for each level (`FinishedLook`): rooms dressed for their use, a
  garden or a door on the ground, a roof, and the client in their room (`FinishedSpace`). A test holds
  every level's finished building to a budget of faces a tablet can turn. A free building is finished
  by the use its player chose, with nobody in it and its top slab the roof; in one with more rooms than
  any level has, only the room the camera looks into is furnished.
- **Speed.** A frame's faces and outlines go to the canvas as one list of triangles in one call
  (`TriangleBatch`, `drawTriangles`), drawn in a layer of its own clipped to the view, with each face's
  colour worked out once and kept between frames. A drag turns the building without recomposing the
  screen, and outlines are left out while a finger is down. The one call that hands the triangles to
  the canvas is the only platform code in the game's drawing: on Android it is used from Android 10, and only once
  a test triangle drawn the way the screen draws comes out in its colours; otherwise every face is drawn
  as a path, slower and never wrong.

## Principle of professional mode: the AI proposes, the engine decides

```
Drawing / photos / answers ──► AI agent ──(typed tools)──► Domain state ──► Rule engine ──► Findings ──► Report
                                  ▲                            │
                                  └──── reads state, asks ─────┘
```

The model can only call typed tools that add evidence quality, observations and profile answers, ask a
question about the owner's drawing, propose what the drawing shows, or propose how the building looks.
Tool input is validated by the domain, and a proposed plan reaches the rule engine only after the owner
confirms it. Findings and priorities are produced only by deterministic Kotlin rules,
so the same assessment always produces the same result and a model cannot declare a building safe.

## The path of an assessment

The app starts on a drawing board (`features/welcome`), and the first stroke creates the assessment.
From there an assessment is one path of six steps, computed from what is stored by `assessmentPath`
(`features/path`): your drawing, your model, photos, place and details, findings, report. The first two
are optional and are never "the step to do now", so an owner who starts from a photo is not sent back to
draw. The step names are stored, so a step keeps its name when the order changes.

The drawing step is where the plan is made. The ink (`PlanDrawing`) says nothing to the rule engine. A
model reads it in a turn of its own, may first ask up to twelve typed questions in three rounds
(`PlanInterview`), then proposes a `PlanProposal` that the owner corrects and confirms
(`ConfirmedPlan`). Without a provider nothing reads the drawing. The app's own geometry (`tidy`) only
supplies a first outline that the model is told may be wrong. Details are in
[AI_AGENT.md](AI_AGENT.md#the-freehand-plan) and
[METHODOLOGY_AND_SAFETY.md](METHODOLOGY_AND_SAFETY.md).

The model step shows the home built from the confirmed plan, as the 3D model described below. It also
asks the one thing the model needs and nobody said yet: whether the roof is flat or sloped.

## Three layers of rules

StructLens is a preliminary screening tool meant to work in any country, with room for local
applications. The rules are split by what they depend on, and the code keeps the three apart.

| Layer | Depends on | Where it lives | Today |
| --- | --- | --- | --- |
| Common core | Nothing but what was declared and observed | `PreliminaryRules.all` | Signs seen in photographs, evidence and profile completeness, and the four owner questions: new or post-event damage, a removed support, the site, added load |
| Construction system | The declared main material | Base rules and `inspectionPlanFor`, never a regional strategy | The inspection plan asks wall-bearing buildings (adobe, brick without columns) for their walls, corners and roof meeting instead of columns, beams and joints |
| Local context | The declared country or region, with an identified source | `RegionalAssessmentStrategy` implementations, and only there | The seam exists and is tested; no local rule is included in this version. Peru is the intended first application |

The rule that keeps them apart: geography appears only in a regional strategy's `appliesTo`, and a
strategy never decides by material alone. An unknown location matches no regional strategy, so the
first two layers always work on their own. The common core does not implement or claim to cover the
standards of any country.

## The building sketch

`features/building` draws what is known about one home as a small 3D scene that can be turned. It is
built in four layers, each of which can be tested without the next.

1. **Scene.** `buildingSceneOf(assessment, result, footprint)` returns a `BuildingScene`: plain data with
   no Compose in it. It says how many storeys were declared (or that the number is unknown), whether a
   storey was declared as added, whether the material has a frame to draw, the state of each part from
   its photographs (seen, waiting for review, unclear, not photographed, photographed something else,
   not visible in photographs, not applicable), the declared or observed features (an opening where a
   support was removed, an open ground floor, a slope, an excavation, a load on top, a close neighbour) and one pin per finding
   in the order of the findings list. It assumes nothing: an unknown number of storeys stays unknown, and
   an unknown answer adds no feature. Which parts apply comes from `plannedSubjectsFor`, the function the
   inspection plan uses, so the sketch and the plan cannot disagree about a material. The `Footprint` is
   a set of grid cells; the default is a placeholder rectangle that a drawn plan can replace.
2. **Mesh.** `SceneMesh.of(scene)` turns the scene into flat four-sided faces in world units (walls only
   on the outside of the footprint, a top per storey, a block below the ground, and a box for a neighbour
   or a declared load) and gives every finding a 3D anchor with the direction its surface faces. It is
   built once per scene.
3. **Frame.** `SceneFrame.of(mesh, pose, size)` applies the camera (`SketchCamera`: yaw, pitch, zoom, an
   orthographic projection), how far the storeys have risen and how far they are lifted apart, shades
   each face from one fixed light, and sorts the faces from the farthest to the nearest. Painting them in
   that order is the whole hidden-surface method (the painter's algorithm); it is enough because the
   geometry is boxes. A pin whose surface is turned away is kept and marked as hidden. The frame is held
   in a `derivedStateOf`, so it is computed once per camera position and shared by the drawing and by the
   pins' touch targets.
4. **Paint.** `SceneRenderer` draws a frame on a plain Compose canvas: no shaders, no platform graphics
   API, no dependency.

What the line means does not change with the angle or the light: a crisp edge was seen in a photograph,
a dotted one was declared or photographed unclearly, dashed grey is unknown, dashed amber was added later.
A part nobody has seen is a translucent wireframe whose far side shows through; it gets no texture and
only a faint shadow. The foundation is a faded block below a translucent ground, labelled "not visible in
photos", and is never drawn solid. Brick and adobe courses are drawn only where the material was declared
and the wall was seen, and the number of courses follows the size on screen. A pin's shape tells its
priority, a dashed ring marks a finding that rests on an unclear photograph, and the legend and the
caption "A sketch of what is known. Not a survey or a structural model." are part of the component.

Motion explains instead of decorating. The first time, the scene assembles in order: ground, storeys
rising, walls filling in, declared features, pins. Afterwards a new assessment or result moves only what
changed, with springs. "Separate the storeys" lifts them apart so each floor can be read; selecting a
finding turns the view to its part of the building and pulses its pin three times. Nothing loops: the
canvas is redrawn only while a value is moving. With `animated = false`, or when iOS reports "Reduce
Motion", everything shows at once; on Android, Compose already applies the system's animation scale.

Dragging sideways turns the building and a fling keeps it turning for a moment. Vertical drags are left
to the page, so a screen with the sketch on it still scrolls. A long press followed by a drag also tilts
the view, two fingers zoom, a wheel zooms with Ctrl held, and a double tap resets it.

Two options change what the sketch is a picture of. `style = SketchStyle.ILLUSTRATION` draws a kind of
home instead of one home, for examples: every part the building has is drawn solid, and there are no
pins, legend, caption or foundation label, because nothing in it is about evidence. `showCaption` and
`contentDescription` let a caller that already says these things leave them out.

The footprint comes from the plan the owner confirmed (`footprintFor`: the confirmed freehand plan
first, else a grid plan stored by an earlier version), when the plan is in one piece, turned so that the
side marked as the front is the front of the sketch. A plan wider or deeper than six squares
is grouped into blocks, so an L, a U or a courtyard keeps its shape while a narrow notch may be lost. The
walls, openings and columns of the plan are not shown in the sketch, and neither is the building's
appearance (`BuildingAppearance`), which is stored for a later view. A plan never adds a storey, a frame
or an open ground floor to the sketch: those come only from what the owner declared. Without a usable
plan the footprint is a placeholder rectangle.

On a sketch at least 760 dp wide, each finding's title is written in a gutter beside the building and
joined to its pin by a thin line. `layoutPinLabels` stacks the titles on the side of their pins, in the
pins' order from top to bottom so that no two lines cross, and returns nothing when they do not fit: no
labels is better than overlapping ones. The building is fitted to the middle and never under a title.

The camera is fitted to the building, not to a sphere around everything, and the picture's aspect follows
the building's height, so a one-storey home fills its card. The size comes from an ordinary layout
modifier, not from subcomposition, so the sketch can be measured with intrinsic sizes. With
`interactive = false` it installs no pointer input at all, for a sketch inside something that is itself
pressed. The view's yaw, pitch and zoom live in `SketchView`: a finger changes them at once, and whatever
moves the view by itself (a fling, an ease to a finding, a reset) runs one at a time.

## The 3D model

`BuildingModel3d` is the other picture of the home: not what the photographs show, but what the owner
drew and declared, raised into a small architectural model that can be turned, zoomed, lifted apart and
looked into. It is shown right after a plan is confirmed and can be placed on any screen. Everything is
shared Kotlin on a Compose canvas: there is no 3D engine, no shader and no platform graphics API (the
game's 3D view, above, adds one platform call for its triangles, and the game's sounds a player). The
geometry lives in `features/building/scene3d`, which has no Compose in it and is tested on its own.

1. **Description.** `modelSpecOf(assessment)` returns a `BuildingModelSpec`: the outline, the walls with
   their openings, the columns, the stairs, the declared storeys and material, the roof the owner
   declared, whether the owner said the other storeys are like the drawn one, and a flag for everything
   that was not declared. The plan is turned to its street side exactly as the rule engine reads it. With lengths the
   owner declared that agree (`PlanScale.Declared`) the ground plan is in metres; otherwise its longer
   side is a fixed number of units and nothing can be measured on it. Heights are always a drawing
   convention: no answer declares one. Without a confirmed plan the outline is the grid sketch's, and
   without that a placeholder.
2. **Walls.** `wallPieces` gives the plan's walls, which are lines, a thickness. Walls are cut where
   another ends on them or crosses them, and where pieces meet their ends are mitred, so that no two
   pieces overlap. Each piece is cut along its length into solid wall and openings.
3. **Mesh.** `buildModelMesh` raises floors cut to the outline, the walls with windows cut between sill
   and lintel and doors down to the floor, glass and door leaves, columns, a short flight where the plan
   has stairs, and the roof: flat, two slopes over an outline with four corners, or one slope over any
   other outline, with a thickness, a fascia and the walls continued up to it. Only the storey the plan shows gets walls, unless the owner said the others are alike.
   Round what is declared it adds the detail that makes it read as a building (`MeshDetail.kt`): a frame
   in each window and door, a sill under an outside window, a lintel over a wide opening, a step at a
   street door, a parapet round a flat roof. Each follows from an opening, its kind, an outside wall or
   the declared roof; none adds a fact. The beams of the plan hang under the floor above, and columns,
   beams and walls are drawn at the size the owner declared when there is one (`ModelSizes`, which
   says for each kind whether its size is declared or schematic). The band the building stands on is drawn as unknown unless the
   owner said they know the foundation. The mesh is built once per description and never changes.
4. **Order.** A canvas has no depth buffer, so what is farther must be painted first. Each layer (a
   floor, or the walls of a storey) has a binary space partition: walking it from the eye's side gives
   the exact order from any viewpoint, and building it cuts polygons that pass through each other, such
   as a column standing in a wall. Layers never share a height, so the eye's own height orders them. A
   test casts rays through the picture and checks that what is painted last is what is really nearest.
5. **Frame.** `ModelFrame` projects the mesh with a perspective camera into arrays that are made once
   and filled again for each frame. Building up, lifting apart and cutting away are a lift, a rise and a
   fade per layer (`place`), so the same tree orders a layer wherever it is.
6. **Paint.** `ModelRenderer` paints a frame: sky, a ground plate with a grid, a shadow that is dark at
   the foot of the walls and soft where it ends, the polygons from the farthest to the nearest with
   their edges, then the findings. Colours are worked out once per mesh (`ModelColors`): one sun fixed to
   the world, warm materials, cool shade, darker where a wall meets the floor.

What is not known is never drawn as fact. The storeys the plan does not show repeat its outline as
translucent shells with dashed edges, and their floors are real only because the number of storeys was
declared. When the owner says the other storeys have the same walls (`BuildingProfile.storeysAlike`),
and only then, they are drawn with the plan's walls, and each outside door or wide opening is left on
them as an opening nobody named. The roof is a translucent lid until the owner says whether it is flat
or sloped (`BuildingProfile.roofShape`); nothing else decides it, and which sloped roof is drawn is the
model's choice. A flight of stairs is laid along the nearest wall, because a plan says only where
stairs are. An opening nobody named is a dashed panel. A building nobody drew is translucent from the ground up, and its caption calls it a
placeholder. The legend names each of these, and the caption says the model is not a survey and whether
it is to scale. Scenery is kept apart from what is known. The strip for the street is drawn only in front of a side
the owner marked as the front (`spec.frontMarked`); an assumed front gets none. Windows are lit in the
dark theme as atmosphere, and say nothing about the building. The band the building stands on has dashed
edges until the owner says they know the foundation. When the model is built up, `place` drops each
floor a little past its place and lets it settle (`landing`), and raises the walls; the motion is only a
way of showing the storeys in order.

Colours from `BuildingAppearance` change how the model looks and nothing else: a
translucent wall stays translucent whatever colour it is given, and a part nobody gave a colour to
keeps a neutral one. The model shows no score and no verdict.
With "Structure" on, columns are drawn solid, and walls only when the declared material is one in which
walls carry the building; otherwise the legend says that which walls carry it is not known.

Findings appear on the model only where the rule engine produced them and they say where they are: a
side the plan leaves open, an inward corner of the outline, an open ground floor, storeys added on top.
The others are counted beside the model, never placed. Selecting one turns the model to it.

One finger turns the model and tilts the view, two fingers zoom and move it, a double tap brings it
back; a mouse drags, pans with the second button and zooms with the wheel. It builds itself up when it
opens (floors drop in, walls rise storey by storey, the roof last), and turns slowly until it is first
touched; both are finite, and a touch ends them. With `animated = false` or reduced motion it is shown
at rest. A tapped surface can be given a colour from a short row; the model stores nothing and reports
the choice to its host as the owner's.

## Modules

Three Gradle modules plus an Xcode project; boundaries inside `shared` are packages, not modules.

| Module | Role |
| --- | --- |
| `shared` | Domain, rule engine, AI agent, persistence, shared Compose UI, and the small platform pieces behind ports |
| `androidApp` | `MainActivity`: says where files live and applies the system bar style |
| `desktopApp` | `main()`: the window and its icon |
| `iosApp` | Xcode project that hosts the shared `App()` through `MainViewController`, plus a UI test target |

Targets of `shared`: android, jvm, iosArm64, iosSimulatorArm64. The iOS targets produce the
`Shared` framework used by `iosApp`, which also proves that shared code has no JVM-only dependency.

## Packages in `shared`

Core, with no user interface:

- `core/domain` — `BuildingAssessment` aggregate: profile, evidence, observations, interview log,
  findings, the freehand plan (drawing, plan interview, confirmed plan with its declared lengths) and
  the building's appearance, which only colours the 3D sketch. Immutable and serializable. It also owns the shared input rules, such as the storey and
  age ranges and what reads as a place name, and `Language`, the languages the engine writes in.
- `core/assessment` — `AssessmentRule`, `StructuralRuleEngine` and the preliminary rules, plus pure
  functions built on them: `inspectionPlanFor` (which photos are still needed),
  `buildAssessmentReport` (counts, ordered actions, unknowns, limitations, and what was asked about the
  drawing with the declared lengths), `detectContradictions` (things to ask about, never resolved here)
  and the `RegionalAssessmentStrategy` seam. It also reads a plan: `readConfirmedPlan` and `readPlan`
  reduce a confirmed freehand plan or an older grid plan to the same scale-free measures, and `tidy` is
  the geometric first reading of the ink.
- `core/knowledge` — small catalogue of published references, cited by title and publisher only.
- `core/location` — the first-level divisions of Peru and their provinces as plain names, and the
  simplified outline of the departments that the place picker draws. See [LOCATION.md](LOCATION.md).
- `core/storage` — one JSON file per assessment (`AssessmentCodec`, `FileAssessmentRepository`, with
  atomic saves) and `AssessmentStore`, the observable app state. `AssessmentStore.update` applies a
  change to the latest stored assessment under a lock and never recreates a deleted one, and
  `applyChanges` and `applyProfileForm` work out what a writer changed so that only that is applied.
- `core/evidence` — photo import next to the assessment file, metadata stripping in pure Kotlin
  (`ImageMetadataStripper`), thumbnails, and the photo picker port.
- `core/bundle` — `AssessmentTransfer` and its codec: a whole assessment with its photos as one file,
  for moving it between devices.
- `core/agent` — the provider-agnostic `VisionAgent` port, the `InspectionAssistant` turn loop, the
  validated tool set (`InspectionToolbox`), including the turn that asks about and reads the owner's
  drawing, the `OpenRouterAgent` adapter on Ktor, and the key settings behind a `SecretStore` port. Tool calls that set a priority or declare the building safe
  are rejected. See [AI_AGENT.md](AI_AGENT.md).
- `core/voice` — `SpeechInput` and `SpeechOutput` ports for dictation and read-aloud.
- `core/sound` — the game's sound cues (`SoundCue`), made by `SoundSynth` as 16-bit samples from sine
  waves and a little noise, never louder than a quarter of full scale, with no sound file; the
  platform's `SoundPlayer` only plays them. Only the game's screens are given sounds.
- `core/demo` — the labelled synthetic cases, each built once per language.
- `core/game` — the building game, apart from everything above: a plane-frame solver by the direct
  stiffness method (`FrameSolver.kt`), the game's parts, levels and edit rules, the test of a build as
  a timeline of solved states and breaks in four phases (`simulate`), the tutorial as data
  (`Tutorial.kt`), the free building site as the player sets it up, with what its test will ask
  (`FreeSite.kt`), the story of the firm and its clients (`GameStory.kt`),
  the game's words in two languages, and the player's progress and name in a file of its own. The
  whole buildings are here too: the model on a grid in plan with storeys (`GameBuilding.kt`), its edit
  rules and gaps (`BuildingRules.kt`), its test as one frame for each line (`BuildingSimulation.kt`),
  its levels (`BuildingLevels.kt`) and words (`BuildingWords.kt`). Pure Kotlin with game values only;
  it reads nothing of an assessment. See "The building game" in [METHODOLOGY_AND_SAFETY.md](METHODOLOGY_AND_SAFETY.md).
- `core/coach` — the game's optional AI coach. It sits outside `core/game`, which knows nothing of
  the app, and outside `core/agent`, whose assessment turns do not name the game; it borrows only the
  transport of a tool turn. Its hints are held against the test's record. A change it may propose is
  checked by the level's rules in the core, and no screen of the app offers one. See "The coach of the building game" in [AI_AGENT.md](AI_AGENT.md).

Shared user interface:

- `designsystem` — theme, colours, type, layout thresholds and reusable components.
- `features/welcome`, `features/assessments` — the drawing board the app starts on, and the list, with
  import and the examples.
- `features/path` — the six steps of an assessment as a pure function of what is stored
  (`assessmentPath`), the step bar, the summary screen, the model step and the step for the drawing and
  the building's drawings.
- `features/profile` — the details form and `saveProfileForm`, which writes only what the owner changed,
  the example homes and the two-question card.
- `features/location` — the offline place picker and the tappable map of Peru's departments.
- `features/plan`, `features/drawings` — the freehand plan whiteboard with its stamps and measure
  lines, the questions about the drawing, the review of the proposal and the replay of how a plan was
  read; and the sheets of the building's drawings with their controller.
- `features/inspection` — the guided inspection: photos, the interview, the evidence viewer, "Ask about
  this finding", the safety interrupt, and the controller and session that run one action at a time.
- `features/findings`, `features/building` — findings with their trace, and the 3D sketch of what is known.
- `features/photo` — a photo with the places of its observations marked on it.
- `features/report` — the report screen and its export as an HTML page, including the block about the
  drawn plan.
- `features/settings` — language, provider key, model, privacy option, the game's sounds, delete all.
- `features/transfer` — the file dialogs for import and export, and the staged export file.
- `features/shell` — navigation rail, system back and system bar appearance.
- `features/game` — the game: the title, the opening story (`GameStoryIntro.kt`), the town with its
  plots, its walking engineer, its chapter signs and its own places (`GameMapScreen.kt`, `GameTown.kt`,
  `GameTownPlaces.kt`), the lesson card (`LessonCard.kt`), the pieces every building screen shares (the
  test button, the tray's buttons, the strip of phases, the stars and the result's notes, in
  `GameHud.kt`; a frame's fall and playback), and the coach's card (`coach`); the free building site's
  setup in two steps and its building screen (`free`); the whole buildings' screens, the plan and frame editors, their playback and fall and the
  tutorial on the training building (`building`); and the 3D view with its site, wind, fall and finished
  spaces (`scene3d`).

At the root of the package:

- `App.kt` — the single entry point every platform calls.
- `AppState.kt` — the state that outlives a screen: the navigator, drafts and inspection memories.
- `AppScaffold.kt` — the wide layout with the navigation rail or the narrow one, and the banners.
- `Destinations.kt`, `ListDestinations.kt`, `AssessmentDestinations.kt`, `GameDestinations.kt` — one
  composable per destination.
- `Navigation.kt` — `Screen`, the `Navigator` back stack (saveable) and the rail sections.
- `AppServices.kt` — the composition root: builds the store, the photo store, the agent and the
  other long-lived objects from the one directory the platform supplies.

Platform-specific code is limited to ports: photo capture and picking, voice, the default locale,
key storage, the HTTP engine dependency, the call that draws the game's 3D triangles
(`drawTriangles`, with Android's check that it draws them right), and the player of the game's sounds
(`rememberSoundPlayer`: AudioTrack, AVAudioPlayer, javax.sound), which only plays samples computed in
`core/sound`.

Dependencies point inwards. Nothing under `core` imports `features` or `designsystem`. Within `core`:
`agent` uses `assessment`, `evidence` and `domain`; `bundle` uses `evidence` and `domain`; `storage`
uses `assessment`, `demo` and `domain`; `assessment` uses `knowledge` and `domain`; `location` uses
`domain`; `demo` uses `assessment` and `domain`; `domain` and `voice` use nothing else. Nothing in
`core/domain` imports Compose, I/O or networking.

## Decision log

1. **Few modules, clear packages.** One developer and a short schedule; extra modules cost build
   time and give nothing a package boundary does not.
2. **Deterministic rule engine separate from the model.** Explainability, testability, safety.
3. **Ordered priorities with "no concerning indicators" last.** Missing information always outranks a
   favourable result.
4. **JSON file per assessment instead of a database.** The same file is the persistence format and the
   portable format to move an assessment from phone to desktop.
5. **User-supplied provider key plus labelled demo case.** No secret in the repo or the binaries, no
   hosted backend to keep alive, and judges can still run the full flow.
6. **AGP 9 KMP library plugin with separate app modules.** Follows the current official project shape.
7. **The explanation turn is read-only.** "Ask about this finding" gives the model no tools: it can
   only put the engine's finding into plain words. The priority is not even in the request, and the
   only thing stored is the question and the explanation in the interview log.
8. **Metadata is removed with an allowlist.** Only the parts of a JPEG, PNG or WebP that a decoder
   needs to show the picture are kept. A list of known metadata blocks would silently keep every
   block it had never heard of; an allowlist fails the safe way. Pixels are never re-encoded.
9. **An imported assessment file gets fresh ids.** Import assigns a new assessment id and new evidence
   ids and rebuilds every photo location, so a file from someone else can neither overwrite an
   existing assessment nor point outside its own folder.
10. **The Android activity handles configuration changes itself.** Rotation, resizing and a dark-mode
    switch no longer recreate the activity, so an analysis in progress is not cancelled by turning the
    phone. Saved-state paths remain for when the system ends the process. This had a consequence that
    was found afterwards: when the activity is not recreated, Android resets the process locale on
    every configuration change, so an app set to Spanish on an English device fell back to English on
    rotation or a dark-mode switch. The chosen locale is now applied again on each configuration
    change. That fix was checked on an emulator; it cannot be covered by a test on the JVM.
11. **Changes are merged, not written as whole copies.** An analysis can take a while and keeps
    running when the owner leaves the screen. Each writer applies only what it changed, through
    `AssessmentStore.update`, to the assessment as stored at that moment, and a late writer never
    brings back an assessment that was deleted meanwhile.
12. **The engine's text is chosen when it is computed.** Findings, photo requests, contradictions and
    the report are never stored, so each of them takes a `Language` (English by default) and writes
    its sentences in it. English and Spanish sit side by side in the rule, in a `Localized` pair, so a
    rule cannot gain a sentence in one language only without the test noticing. The language changes
    wording only: which findings exist, their ids, priorities, sources and order are identical, and a
    test compares them. The built-in demo case is not stored either and exists once per language
    under the same id. What is sent to the AI model stays in English whatever the app language. The
    rules do not use the UI's string resources: `core` has no dependency on Compose, and a rule's
    English and Spanish are easier to keep equivalent next to each other than in two XML files.
13. **What only the owner knows is asked as typed questions.** Whether damage is new, whether a wall
    was removed, what ground the building stands on and whether weight was added cannot be seen in
    a photograph. They are stored as `BuildingHistory` on the profile: yes, no or unknown, with a
    follow-up that only counts after a "yes" and, for two of them, a short note in the owner's
    words. One rule per question fires only on a "yes"; an unknown answer produces no finding and is
    listed among the report's unknowns, so not knowing is neither good news nor an accusation. The
    findings carry the source "owner declared", say that nobody verified them, and never tell the
    owner to go and look: the excavation and slope findings say to keep away from the edge.

14. **The drawing is the start, and only a model reads it.** The owner's first act is to draw the home,
    with no form before it. Turning ink into a plan is a model's job, after it asks what the drawing
    cannot show. The app's own geometry was a second way to a plan and is retired as one: it cannot
    ask anything and cannot read a side that is fully open. It remains as a hint the model may ignore.
    The cost is plain: without a provider key there is no plan, only the drawing.
15. **A proposed plan counts only when confirmed.** The model's proposal is validated whole, drawn over
    the ink and corrected by the owner. The rule engine reads the confirmed plan and never the ink, and
    a drawing changed afterwards marks the plan as stale instead of silently changing it.
16. **Declared lengths are context.** A freehand drawing is not to scale. The only lengths are the ones
    the owner types on a measure line or gives in an answer; they are shown in the report and used in
    no rule and no calculation. Two that do not fit the drawing's proportions are flagged, and neither
    is preferred.
17. **What the building looks like is kept apart from what is known about its structure.** Colours and
    finishes are stored with their source for the 3D view, and a test holds the engine, the inspection
    plan and the report to the same output with and without them.

18. **What the model needs is asked as its own facts, and none of them reaches a rule.** The shape of the
    roof, where the stairs are and whether the storeys are alike exist so that the model can be drawn.
    Each is unknown until the owner says, each is kept apart from the answers the rules read (the
    weight of a roof on earthen walls is a different question from its shape), and for each a test
    holds the engine, the inspection plan and the report to the same output whatever it says.
19. **An answer about the drawing may settle a fact, but never overrule one.** A question in the plan
    interview can be marked as settling the number of storeys, the roof shape or whether the storeys
    are alike. The list is closed and short, the reply is typed, and it fills only what the profile
    does not know. A reply that differs from an earlier declaration is not written; the difference is
    raised as a contradiction.
20. **Beams, the structural system and member sizes are declared, drawn and printed, and never judged.**
    A plan may show beams; the owner may say in plain words what holds the building up
    (`StructuralSystem`) and give one typical size for columns, beams and walls (`MemberSizes`). The
    sizes are asked by the app with fixed words after the model's proposal, so a model never states
    one. The structural system is kept beside the declared material and neither is derived from the
    other. None of the three reaches a rule: no size is compared with a requirement, and a test holds
    the engine, the contradictions, the inspection plan and the report to the same output across all
    of them. The accepted ranges are this app's own limits against slips, documented as such in
    `METHODOLOGY_AND_SAFETY.md`.
21. **The game is added beside the screening and shares nothing with it.** A level-based building game
    was added as a second mode. It simulates only the made-up buildings of its levels, with game
    values, and never the home being assessed: `core/game` imports nothing of the domain but the two
    languages, the rule engine does not name it, and a test holds both on the source files. Its
    solver is a real linear frame solver, tested against closed-form cases, and its collapse is a
    chain of brittle breaks, said to be a simplification wherever the game is described. It began as
    an elevation in two dimensions, so what only shows in plan (a building twisting) was not taught.
22. **Whole buildings are flat frames tied by their floors, not a 3D solver.** The owner asked for
    slabs and for a building edited in plan and in elevation, with a 3D view. The building is one model
    on a grid in plan with storeys, and the three views draw it with shared ids. It is tested with the
    plane-frame solver already proven, one frame for each line of the plan: a column is in two frames
    and sums their push, a slab is a weight shared out to its beams and a floor that moves as one piece,
    and each floor's sideways push is shared among the frames along it by their stiffness, exactly for a
    floor that does not turn. A 3D frame solver with twisting floors was weighed and not built in the time
    left: it would be new and unproven where this reuses a tested solver, and the cross-check between a
    building's frame and the same frame as an elevation level would be lost. What the shortcut leaves
    out, twisting, is not hidden: a storey whose stiffness stands off its weight gets a warning in words,
    which never changes a result.

23. **The whole campaign is played on the building model.** The owner chose "everything in three
    views": the elevation levels left the map, and their lessons were moved to whole buildings under
    the same ids, so stored stars carry over. A building is started one bay deep, so the first levels
    are almost as simple as the elevation ones were; depth and pushes along both directions come later.
    One lesson, the short column on stepped ground, was dropped rather than faked: the building model
    has every foundation on level ground. The elevation levels, the tutorial on them and their solver
    are kept, because the building engine is checked against them, but nothing on the map uses them.
24. **A level passed stays open.** A level opens once the one numbered before it has a star. When new
    levels were put into the campaign, a level a player had already passed could have found a new,
    unpassed level before it; a level with stars of its own is therefore always open.
25. **Professional mode wears the game's look.** The game is the front door, so professional mode is
    drawn as the serious desk of the same game: its palette, signboard cards, game buttons and a sky
    band behind the headers. Only the look is shared: its words still say what it does and does not
    conclude, and it shares no data with the game.

## SOLID in this codebase

| Principle | Where it shows | Known gap |
| --- | --- | --- |
| Single responsibility | Each rule is one object with one concern; `AssessmentCodec` only maps to and from JSON; `FileAssessmentRepository` only does file I/O; `Navigation.kt` only knows where "back" leads; `AppServices.kt` only builds objects; the former single `App.kt` is split into entry point, state, scaffold and destinations | `InspectionController` both stores photos and runs turns |
| Open/closed | A new rule is a new `AssessmentRule` object and a new provider is a new `VisionAgent`; neither the engine nor the turn loop is edited. Regional rules plug in through `RegionalAssessmentStrategy` | The rule list in `PreliminaryRules.all` and the tool list in `InspectionToolbox` are edited by hand |
| Liskov substitution | `ScriptedVisionAgent` stands in for `OpenRouterAgent` in tests and in the UI tests that need a turn in progress; any `AssessmentRepository`, `SecretStore` or speech port can replace another | None known |
| Interface segregation | Ports are small: `AssessmentRule` has one function, `AssessmentAttachments` one, `AssessmentRepository` three, `VisionAgent` one per kind of turn; speech input and output are separate ports | None known |
| Dependency inversion | `AssessmentStore` depends on the `AssessmentRepository` and `AssessmentAttachments` interfaces; `InspectionController` receives the agent port and an `update` function instead of the store; platforms supply implementations through `expect`/`actual` factories and one directory path | `AppServices` constructs the concrete classes directly; there is one composition root and no injection framework |

## Phases

| Phase | Scope | Status |
| --- | --- | --- |
| 1. Requirements | Contest rules, product specification, MVP scope | Done |
| 2. Design | Architecture, domain model, visual design | Done |
| 3. Construction | Core rules, shared UI, AI agent and platform ports, built in parallel | Done |
| 4. Integration | Merge the parallel work, wire inspection with photos and the agent | Done |
| 5. Draw-first flow | The drawing board as the start, stamps and measure lines, the model's questions about the drawing, the confirmed plan, declared lengths in the report, the six-step path, a drawn plan for nine examples | Done |
| 6. 3D model view | The model step draws the confirmed plan in 3D: walls with openings, columns, stairs, storeys, a declared roof, the building's colours and painting by the owner, in shared Kotlin with no 3D engine | Done |
| 7. The game | A building game as the front door: a plane-frame solver, levels first in elevation and then nineteen whole buildings in plan, frame and 3D, a story of a firm and its clients with an opening story, a town the engineer walks from level to level, a lesson card, a tutorial, a free site, an optional coach, the 3D view with its wind, fall and finished spaces, and professional mode in the game's look | Done |
| 8. Verification | Acceptance cases, code review, convention review: done on the earlier flow. Still open: the camera and drawing on a device (the game and professional mode's screens were seen on a tablet), a play-through of the campaign by a person, a live model reading a drawing on this build (the owner saw two readings on the desktop app before beams and sizes existed), a run of the iOS UI tests, which were rewritten for the new start and only compiled, a live call to the game's coach, a repeat of the fresh-clone pass | In progress |
| 9. Delivery | README, essay, screencast, public repository, submission | Pending |
