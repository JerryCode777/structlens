<div align="center">

# StructLens

**Structural Intelligence for Everyone.**

[![Kotlin Multiplatform](https://img.shields.io/badge/Kotlin_Multiplatform-2.4.10-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/docs/multiplatform.html)
[![Compose Multiplatform](https://img.shields.io/badge/Compose_Multiplatform-1.11.1-4285F4?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/compose-multiplatform/)
![Android](https://img.shields.io/badge/Android-API_24+-3DDC84?logo=android&logoColor=white)
![iOS](https://img.shields.io/badge/iOS-simulator-000000?logo=apple&logoColor=white)
![Desktop](https://img.shields.io/badge/Desktop-JVM-E76F00?logo=openjdk&logoColor=white)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)

A building game where you give a made-up building its frame and shake it,<br>
plus a professional mode where an AI reads a hand-drawn home plan and a rule engine says what an engineer should check first.

**98.8%** of the production Kotlin is shared code in `commonMain` ([measured](#shared-code)).

🎥 **Screencast (3:44):** [youtu.be/qmEpM-fxSfI](https://youtu.be/qmEpM-fxSfI)

</div>

| The story | The title | The town |
| --- | --- | --- |
| ![Picture four of the opening story: the young engineer in a hard hat beside Mrs. Petronila with her books](docs/images/game-story.png) | ![The title of the game, with one big Play into the town and the player's name](docs/images/game-title.png) | ![The town mid-campaign: finished buildings on the passed plots, the engineer by the plot reached](docs/images/game-map.png) |
| Five pictures open the game, one line each. | One big Play; the levels, the free site, professional mode. | Levels are plots on a road; the engineer walks to the next. |

| A level being built | A collapse, and "Why?" | The lesson first |
| --- | --- | --- |
| ![A two-storey corner shop in plan beside the frame of one of its lines](docs/images/game-3d.png) | ![The corner shop fallen in 3D, with its result: It fell, Keep building, Want a hint? and Why?](docs/images/game-fall.png) | ![The lesson card of level 1 over the finished reading room](docs/images/game-lesson.png) |
| Parts placed in plan and in the frame of one line. | A part breaks, it falls; "Why?" and the hints tell what broke first, with no AI. | A level passed says what it taught before the stars. |

| The finished room and its client | The free site, finished | Professional mode |
| --- | --- | --- |
| ![Mrs. Petronila reading in her finished room of books over her garden, with the result](docs/images/game-result.png) | ![A two-storey library on the free site that stood, finished in 3D](docs/images/game-free-finished.png) | ![The summary of a built-in example, with its steps](docs/images/summary.png) |
| Level 1 stands: her reading room, finished in 3D, only for show. | Choose a use, a size and a test; a library that stood. | A synthetic example, labelled so, walked from drawing to report. |

These are headless renders of the shared UI, not device captures; see [Screens](#screens).

## Try it now, without building

Ready-made builds of this version are attached to the
[v1.0.0 release](https://github.com/JerryCode777/structlens/releases/tag/v1.0.0). No AI key is needed:
AI Vision works through the contest demo access by default.

- **Android:** download `StructLens-1.0.0-android.apk` on the phone or tablet and open it. Android asks
  once to allow installs from that source. It is a debug build, signed with the debug key.
- **macOS (Apple Silicon):** open `StructLens-1.0.0-macOS-AppleSilicon.dmg` and drag StructLens to
  Applications. The app is not notarized, so the first time right-click it and choose **Open**.

## Quick run

Every platform also builds from source. You need JDK 17. The full steps, requirements and timings are
under [Run it](#run-it).

**Android** (Android SDK with platform 37; a device with USB debugging or a running emulator):

```
./gradlew :androidApp:installDebug
```

Then open "StructLens" from the launcher.

**iOS simulator** (macOS with Xcode; JDK 17 on the path, because Xcode calls Gradle): open
`iosApp/iosApp.xcodeproj` in Xcode, choose an iPhone simulator and press Run. The command-line build is
under [iOS simulator](#ios-simulator).

**Desktop:**

```
./gradlew :desktopApp:run
```

**Tests:** `./gradlew :shared:jvmTest` runs the shared suite on the JVM, with no display needed.

## Judge's walkthrough (about 5 minutes)

No AI key is needed at any step: the live AI of the last step runs through the
[contest demo access](#contest-demo-access), open during the judging. Button names are the app's English
ones.

1. **The story.** On a fresh install a short story plays by itself over the title: five pictures of a
   town on the hills, the ground shaking, the firm and Mrs. Petronila. Tap to go on and press **Start** on
   the last one. The name card follows: type a name and press **Start**, or press **Skip**, and the town
   opens. (**Skip** on the story leaves you on the title; **Play** then opens the name card, and then the
   town. **Watch the intro** shows the story again.)
2. **The first day.** In the town the firm's senior asks: "Your first day! Want to learn the basics on
   the training site?" Press **Yes, show me**: the engineer walks to the training site, the first place
   down the side street of your neighbourhood, and the tutorial opens. A hand shows each step on one room
   with four heavy columns: the beams both ways (the front and back dragged from column to column in plan,
   the two sides put on top in their frames), a slab, **Test it**. Every test brings the weight, the
   people, the wind and an earthquake, and each breaks something new: the two long beams break when the
   people come in, so they are made heavy; the wind against the long side breaks a side beam, so a brace
   goes in each side frame; the earthquake shakes it the other way and breaks a front beam, which the
   braces do not help, so a wall goes in the front and back frames; and it stands. Follow it to the end
   (about two minutes): back in the town, the engineer walks from the training site to the first plot,
   and level 1 opens when they arrive. (**I'll explore first** closes the question: level 1 is open
   anyway, and the training site stays in the town, to play the tutorial again at any time. Back leaves
   the tutorial early and counts as done. From then on **Play** leads into the town, and you walk the
   engineer to a place with the arrows, or the arrow keys, and go in with **Enter**, or tap the place.)
3. **Level 1, "A long room".** Read Mrs. Petronila's commission and press **Take the
   job**. In the plan, pick **Light column** and tap the four corners; pick **Light beam** and drag along
   each of the four sides (or tap one end, then the other); pick **Thin slab** and tap the bay. Press
   **Test it**: under the weight of her books the beam on line A breaks, and the floor falls.
4. **Why?** On the result, press **Why?**: the firm's senior says what broke, how and when, from the
   test's own record, with a hint from the game. No AI is involved. Stuck? **Want a hint?** gives the
   senior's hints one press at a time: the idea, then where it broke (line A lit in the plan, "try a heavy
   beam there"), then a 3-star solution from the studio drawn faint, which caps this visit at one star.
   The same help is behind the senior's round **?** beside undo and redo, on every level of the campaign
   and at any time, before the first test too: there, hint 2 says what to build first, read from the
   level and the build ("storey 1 still needs columns at A-1, B-1, A-2, B-2"). Left 45 seconds without
   building or testing, the senior offers it once: "Stuck? I can give you a hint." After a fall, with an
   AI available, the help also offers **Ask the senior why**, the same coach as behind **Why?**.
   Press **Keep building**.
5. **Make it stand.** Pick **Remove** and tap the two long beams, on lines A and B. Pick **Heavy beam** and
   build them again. Press **Test it**: it stands. The firm's senior first says what the level taught
   ("What you learned"); press **Got it**, and the result gives three stars. Tap **3D**, next to the
   frame's name (**Frame 1** or the like): the room is finished as the reading room she asked for, over
   her garden, with her inside. Drag to turn it. The finish is only for show.
6. **The free site: choose what to build.** 30 XP of experience (three stars) open it. Press Back to reach
   the town and tap the free site, past your home on the side street that leaves the main road at the
   crossroads (from the title, press **Play** first). Under
   "What is it for?" pick a use, such as **Home**. Under "How big?" press **−** until **Bays across: 1**
   and **Storeys: 1**. Press **Next: the test**.
7. **The free site: choose the test.** Under "What will the test bring?", slide **Ground shaking** all the
   way to **very strong**, and read "What this test asks of your building". Press **Start building**.
8. **Build, test, see it finished.** Build the same light frame as in level 1 (four light columns, four
   light beams, a thin slab) and press **Test it**: the ground shakes harder step by step, and the frame
   falls. Press **Keep building**, rebuild with **Heavy column** and **Heavy beam**, and test again: it
   stands, and the 3D view shows it finished as the use you chose. The free site gives no stars and
   counts no coins.
9. **Professional mode: a labelled example.** In the town, press **Go to…** at the top and choose
   **Your real home · AI Vision**: the engineer runs there in under a second, however far along the road
   they stood (H does the same on a keyboard). Or walk them back along the main road with the arrows to
   the crossroads at its start, then down the side street (the arrow that points into it). At **Your
   real home**, the house with the **AI Vision** tag, press **Enter** (or tap the house). It opens at once, with no key to type. The first time, a short guide told by the firm's
   senior opens (**Next**, or **Skip**). To look before any AI, tap **See examples** and open **Two-storey
   home over a shop (synthetic demo)**, labelled as synthetic. Its **Summary** shows all of its steps:
   **Your drawing** (with **See how this plan was read**, a recorded and labelled replay of the
   questions), **Your model** (drag to turn it), **Findings** (a review priority, never a safety score,
   each finding with its source) and **Report**.
10. **Live AI, no key needed.** Back on the board that says "Draw your house", AI Vision works through
    the contest demo access, which is on by default during the judging. A small line under the board
    says where the drawing goes: "AI Vision reads your drawing through the contest demo access; nothing
    is kept." Draw a house and tap **Have the AI read my drawing**: the AI asks about what the drawing
    does not show, and only your answers count. A photo is sent only when you tap **Send this photo for
    analysis**, under a line that says it goes through the contest demo access. (A key of your own, from
    [OpenRouter](https://openrouter.ai), is optional: save it in **Settings → Advanced**, behind the
    round button at the top right of the board; an own key always wins over the demo access, and
    **Settings** also turns the demo access off.) Live readings were seen only on earlier builds; see
    [What was verified, and what was not](#what-was-verified-and-what-was-not).

If the demo access says it is closed, the judging is over or its spending limit is spent; your own key
in **Settings → Advanced** still works.

What steps 3, 5 and 8 say the engine does is held by tests. In `DemoScriptTest`, level 1's light frame
falls at the beam on line A under its own weight and furniture, and heavy beams on lines A and B stand
with three stars. In `FreeSiteTest`, for every use, the one-bay, one-storey light frame falls in the
shaking anywhere in the slider's "very strong" third, and the same frame in heavy parts stands. Nobody
has yet played these steps by hand from start to finish.

## Contest demo access

So that judges can try the live AI without an account, the app offers a third way besides a key of
your own and the labelled examples: the contest demo access. It is on by default, so the real home
opens straight into a board whose drawing AI Vision can read; **Settings** has its switch, to turn it
off, and one line that says what AI Vision uses; the entry for an own key waits, closed, under
**Advanced**. With it, the app sends its requests, in OpenRouter's format, to a
small Cloudflare Worker of the author's instead of to OpenRouter, without any key; the Worker adds the
key and forwards them. The Worker is in [`proxy/`](proxy/README.md).

- The key is never in the app or in this repository. It is a Worker secret, made for this purpose on
  OpenRouter with a spending limit.
- Nothing is stored or logged by the Worker: no request, drawing or photo. It accepts only the app's own
  model (`anthropic/claude-haiku-5.5`, which the app then always sends), caps the answer length,
  excludes providers that keep data, and lets one address send at most 20 requests a minute.
- It is open during the judging and closed afterwards; the app then says so and points to Settings,
  where an own key, under **Advanced**, still works. An own key always wins over the demo access.
- Where the data goes is said where it is sent: a small line on the drawing board, the consent lines
  for photos and the interview, and the privacy note in **Settings**, which names the author's server.
- Turning it off is kept where the key would be kept, so on iOS it lasts until the app restarts, and
  the demo access is on again after that.
- The tests run with it off, or with a scripted agent, so no test can reach the Worker.
- `proxy/` is about 70 lines of JavaScript and is not counted in the shared-code figures below.
- No live run through the demo access is recorded in this repository; the tests replace the network with
  a mock, as for an own key.

## Where it comes from

In Peru, as in many places, families often build and extend their own homes, a storey at a time, without
a structural engineer. Few of them are ever shown how a building carries its weight down to the ground,
or what an earthquake asks of it. StructLens began as a tool to screen such a home, and grew a game in
front of it: playing with made-up buildings is a gentler way to feel why a beam must be deep, why an
open ground floor is weak, or why a wall must reach the ground, than learning it from a crack. The game
uses simplified physics and says nothing about a real building, and professional mode never certifies
one: it only lists what an engineer should check first.

## What it is

StructLens is a building game for anyone, and a tool for professionals, in one Kotlin Multiplatform app.

**The game.** You are a young structural engineer starting at a small, made-up firm, Beam & Sway. Each
level is a commission from a made-up client: a reading room full of books, a bakery whose front must stay
open, a theatre with a water tank on the roof. You give the building its structure, in plan, in the frame
of each line and in 3D, and press **Test it**: the furniture goes in, then the people, then the wind blows and
drops, then the ground shakes. A real plane-frame solver loads what you built, one frame for each line of
the plan; it stands, or a part breaks and it falls. An AI coach can read the test with you; it decides nothing, and
only the next test says whether an idea helped. The game is complete without any AI, and it is a game: its physics is simplified, its
numbers are game values, and it says nothing about a real building.

**Professional mode.** For a real home, an AI model reads a floor plan drawn by hand and asks what the
drawing does not show; photos, the place and the owner's answers fill in the rest; and a deterministic
rule engine lists what an engineer should check first, with the source of every statement. No AI
decides a finding, and nothing in it is a verdict on the building.

> Professional mode provides preliminary structural screening and educational guidance. It does not
> certify structural safety or replace an on-site assessment by a qualified structural engineer. Its
> rules are a prototype and have not been validated by independent professionals. The game simulates
> only its own made-up buildings and never the home being assessed.

The app opens on the title screen of the game. The first time, a short story plays by itself, the
player gives a name, and in the town the firm's senior offers the tutorial on the training site (the
first day at the firm). The levels are
plots along the road of a small town: after the tutorial and after each level passed, the engineer
walks to the next plot and its level opens. Every star earns 10 XP of experience, and every project
needs some before it opens: level 1 none, each later level 10 XP for every level before it, so one star
in each earlier level is always enough and more stars open later plots sooner. A locked plot says how
much it needs against what the player has, and that more experience is needed to build it. The title
has one big Play, and Play leads into the town, where everything is: the player walks the engineer along
the road with the arrows or the keyboard and goes in with Enter, or taps a place; no walk takes more than
two and a half seconds. **Go to…** in the header sends the engineer in under a second to the real home,
the next project, the free site or the training site, where Enter waits to be pressed. The town goes two ways: the
main road carries the chapters and the levels, and at its start a crossroads, where a side street
branches off to the player's own neighbourhood. The free site opens with 30 XP, from its place on that
side street; professional mode is reached from the player's own home, the first house on it. What has and has not
been verified is listed under "What was verified, and what was not".

One codebase runs on Android, Desktop (JVM) and iOS. The solver, the levels, the story, the rule engine,
persistence and the whole user interface are shared Kotlin. Platform code is limited to the launchers,
the camera and photo picker, the locale switch, voice, the storage of the provider key, the one call
that hands the game's 3D view its triangles to the platform's canvas, and the player for the game's
sounds.

## Screens

These are headless renders of the shared Compose UI, drawn by the JVM test harness at 1280 x 800 dp
(six at 800 x 1280 dp, a tablet held upright), in English and in the game's day look. They are not
captures from a phone or a tablet: no device, emulator or simulator was used to make them, and nothing
in them was seen moving: the frames of a test and of a fall were stepped by a test clock. The same code
draws these screens on Android, Desktop and iOS. All of these pictures are drawn by
`ReadmePicturesRenderTest`, which runs only when it is given a folder to write them to:

```
STRUCTLENS_RENDER_DIR=/path/to/folder ./gradlew :shared:jvmTest --tests '*ReadmePicturesRenderTest*' --rerun-tasks
```

It writes full-colour PNG files under the names used here; they are reduced to 256 colours before they
are committed. Every AI answer in them is the scripted, synthetic one of the test harness.

### The game: build it, test it

The app opens on the game. **It is a game with simplified physics and says nothing about a real
building**; every screen of it says so, it reads no assessment and no assessment reads it. The
campaign is whole buildings, given their structure in plan, in the frame of each line and in 3D.

| The opening story | The title |
| --- | --- |
| ![Picture four of the opening story: the young engineer in a hard hat beside Mrs. Petronila with her books, and the dashed outline of her room over the garden](docs/images/game-story.png) | ![The title of the game, with one big Play into the town, Watch the intro, Replay the tutorial and the player's name](docs/images/game-title.png) |
| Picture four of five: "Mrs. Petronila waits with her books. Every building is a promise to someone." A tap shows the next picture, and Skip is always there. It plays by itself the first time; Watch the intro tells it again. | One big Play, with where the player has got to; it leads into the town, where the levels, the free site and the real home all stand. Below, Watch the intro and Replay the tutorial. The player's name and rank are the game's own. |

| The town, the first time | The town, further on |
| --- | --- |
| ![The town at the start, in a tall window: the main road with the chapter sign and the engineer by level 1, and at its foot a crossroads with a side street to the player's home](docs/images/game-town-start.png) | ![The town mid-campaign: finished buildings with their stars and lessons on levels 1 to 3, the engineer walked back to level 4, the open plots after it waiting](docs/images/game-map.png) |
| The road of the levels climbs from a crossroads; the side street off it leads to the player's neighbourhood: their real home, which opens professional mode, and further along the free site, locked until 30 XP. Past the sign of the first chapter the engineer stands by level 1, its client waiting; the plots after it are fenced, each saying that more experience is needed and how much XP it needs against what the player has. | Passed plots are finished buildings with their use, their stars and the lesson in a few words. Nine stars are 90 XP, which opens every level up to the tenth; here the arrows have walked the engineer back to level 4, and Enter would go in. The keyboard walks them too, and tapping a plot walks them there. The stars here were written by the render harness, not earned by playing. |

| A building in plan and in the frame of one line | The same building in 3D |
| --- | --- |
| ![A two-storey corner shop in plan beside the frame of one of its lines](docs/images/game-3d.png) | ![The same corner shop in plan beside its 3D view](docs/images/game-editor.png) |
| A part is placed in the plan: a column on a crossing, a beam along a line, a slab on a bay, a wall in a frame. The frame shows one line of the building, storey by storey. The coins left are at the top right, and the tray gives each part's price a cell. | The 3D view takes the frame's place, turned with a finger, with the walls and the loads on each floor. |

| The test | Wind in 3D |
| --- | --- |
| ![A test under way, with its loads as a strip of pictures](docs/images/game-test.png) | ![A narrow tower in the wind, seen in 3D while the test plays](docs/images/game-wind.png) |
| The engine loads the building in phases, shown as a strip of pictures: its furniture, then people, then the wind or the ground shaking, as the level has them, with the one under way in words. Here the ground shakes. Movement is drawn larger than solved, and the screen says by how much. | The wind grows step by step, from one side; the 3D view moves with it, and the strip and its words say which step is playing. |

| A building coming down | What is left |
| --- | --- |
| ![The corner shop's plain frame, fallen in 3D, with its result](docs/images/game-fall.png) | ![The same building fallen in the frame of one line, with the result beside it](docs/images/game-fallen.png) |
| **The fall is decoration.** The test ends at the last state it solved; what is drawn after "it cannot stand" is a small deterministic animation and decides nothing, and the screen says so. | The client's reaction and the result: Keep building; Want a hint?; and "Why?", which opens the firm's senior with the game's own reading of the test and works without any AI. |

| The senior's hints |
| --- |
| ![Level 1's plain frame fallen, with two of the senior's hints on the result, the idea and where it broke, and line A marked on the plan](docs/images/game-hints.png) |
| After a failed test, Want a hint? gives the senior's hints one press at a time. Here two: the idea, then where it broke, with that line marked on the plan. A third shows the studio's solution, drawn faint over the plan and the frames, for at most one star on that visit. The frame behind is the fall, drawn for show. |

| The lesson, first | A finished space and its client |
| --- | --- |
| ![The lesson card of level 1, "What you learned", over the finished reading room](docs/images/game-lesson.png) | ![Mrs. Petronila reading in her finished room of books over her garden, with the result](docs/images/game-result.png) |
| A level that stands first says what it taught, told by the firm's senior; Got it leads on to the result. | The building is shown finished, for show only: on level 1, Mrs. Petronila reads among her books over her garden. Her reaction, the stars and what the level taught are on the result, with Next level and See the studio's solution. |

| The free site: what to build, and the test | A free building that stood |
| --- | --- |
| ![Step 2 of the free site's setup: a strong wind from the side and strong shaking both ways, what this test asks of the building, and a picture of the site](docs/images/game-free-setup.png) | ![A two-storey library on the free site that stood, finished in 3D, with the result beside it](docs/images/game-free-finished.png) |
| The free site asks what to build and how it will be tested, then says what that test asks of the building. Here a library, in step 2 of 2: strong wind from the side and strong shaking both ways. | A free building that stood, finished as the library its player chose: books and armchairs downstairs, reading tables upstairs, a flat roof. The result says what worked hardest, and the note under it that a real building would twist and the game does not simulate it. No coins and no stars. |

### Professional mode: a real home

Professional mode is the firm's desk inside the same game: the game's cream signboards and buttons, but
no stars, no test and no verdict. It is a preliminary screening that never certifies safety.

| The guide, the first time | The start |
| --- | --- |
| ![The firm's senior telling the first card of the guide to professional mode](docs/images/pro-guide.png) | ![The start: a board that says "Draw your house"](docs/images/start.png) |
| The first visit opens on a short guide told by the firm's senior, a card per step, each pointing at the control it is about. Skip is always there, and "See the guide" shows it again. | Professional mode starts on a board. The faint plan is an example it draws by itself; it is never part of a drawing. |

| The board | A question about the drawing (example data) |
| --- | --- |
| ![The board with a drawn floor plan and stamps](docs/images/board.png) | ![A question asked about the drawing, with a scripted assistant](docs/images/ai-question.png) |
| A floor plan drawn with the box and line tools, with a door, a window and stairs stamped on it. | **Example data.** The question comes from a scripted assistant built into the test harness, not from a live model: it shows where a model's question appears and how it is answered. |

| The summary | The model |
| --- | --- |
| ![The summary of a built-in example, with its steps](docs/images/summary.png) | ![The 3D model of a built-in example](docs/images/model.png) |
| A built-in example, synthetic and labelled so, walked through its steps: the drawing, the model, the photos, the details, the findings and the report. | Its 3D model. Its upper storey repeats the drawn one because the example's owner is said to have declared it; the legend says so. |

| Findings | Report |
| --- | --- |
| ![Findings of a built-in example](docs/images/findings.png) | ![Report of a built-in example](docs/images/report.png) |
| A review priority, never a safety score, for the same synthetic example, beside its model as a picture. Each finding says where it comes from. | Counts per priority and the ordered next steps, labelled as demo data. |

Not in these pictures: the "Place and details" step also asks what holds the house up (columns and
beams, the walls themselves, both, or "Not sure") and the typical sizes of its columns, beams and walls.
A size is what the owner declares; a text that is not a size is not recorded. The model draws beams, and
its legend says which thicknesses are the declared ones and which are schematic. Neither the form nor
the model judges a size.

## The game

The game is called "Build it, test it". The player gives a made-up building its structure, in plan,
in the elevation of each line and in 3D, presses **Test it**, and watches it stand or fall. A tutorial on a
one-bay training building comes first, tested under its weight, the people, the wind and an earthquake:
four heavy columns, four beams and a slab; the two long beams that carry the slab break when the people
come in, and are made heavy; the wind against the long side breaks a side beam, and a brace goes in each
side frame; the earthquake, shaking it the other way, breaks a front beam, and a wall goes in the front
and back frames, because each direction needs its own; then it stands. Then nineteen levels
teach, in order, how a building is given its structure. The first five are one bay deep, so the plan,
the frames and the 3D view start nearly empty: a long room whose slab rests on its long sides, floors
on floors, two rooms that share a line, three long rooms whose slabs span one way, and a room too wide
for the thin slab. Then the wind, stiffness, and a long shed whose frames across it are too deep for a
brace; an open ground storey, a heavy tank on the roof, a tall first storey, a narrow tower in the wind;
walls, that they reach the ground, and how they work with a frame; and last, buildings pushed along X
and along Y: a tower in the wind from two sides, a corner shop whose glass front cannot take a wall, row
houses with shop fronts all along the street, and four storeys on few coins.

**The opening story.** The first time the app opens, before the name and the town, five pictures
tell in one line each why the game exists: a town on the hills where families build their homes one
storey at a time; the ground shakes and some houses crack; the player joins Beam & Sway and the
firm's senior hands them a hard hat; Mrs. Petronila waits with her books ("Every building is a promise
to someone"); and "Let's build!". A tap shows the next picture, **Skip** is always there, and
**Watch the intro** on the title tells it again. With reduced motion every picture is drawn still.

**The town.** The levels are plots along the road of a small town, under the chapter signs of the
story: an empty lot behind a fence while a level is closed, with a sign saying that more experience is needed and how much;
the building site with its client waiting once it opens; and the building finished once it is passed,
with its number, its stars and the lesson in a few words. The road runs to the right in a wide window
and climbs in a tall one. The engineer stands by the plot the player has reached, which hops a little.
Tapping a plot walks the engineer there, and the level opens on arrival; after the tutorial, the first
time, they walk from the training site to level 1, and after **Next level** from the plot just finished
to the next one. On a new player's first visit the firm's senior asks whether they want to learn the
basics on the training site: **Yes, show me** walks the engineer there and opens the tutorial; **I'll
explore first** closes the question, and level 1 is open either way.
At the start of the main road is a crossroads, with a signpost: the main road goes on to the levels,
and a side street, down from it in a wide window and to the right in a tall one, leads to the player's
own neighbourhood behind a hedge. There stand three places that are not levels: first the training
site, always open, where the tutorial is played and played again; the player's real home,
which opens professional mode and carries an **AI Vision** tag, since a vision model reads the plan and the
photos there through the contest demo access, or with the player's own key; it opens at once), and the free site, locked until three stars are earned. The arrows show
only the ways open from where the engineer stands, and a walk between the two roads always goes through
the crossroads. With reduced motion the
engineer does not walk, and the level opens at once.

**The lesson card.** When a test stands, the firm's senior first says what the level taught, under
"What you learned"; **Got it** leads on to the client's reaction and the stars. **Hide** folds the card
into a small "What you learned" pill at the bottom right, so the finished building can be seen whole; a tap on
the pill opens it again.

**Hints, and the studio's solution.** After a failed test the result offers **Want a hint?**, and each
press gives a more concrete one, as a puzzle game does: the level's lesson, without saying where; then
where the test first broke, lit in the plan with its line marked, and the kind of change that helps there
(a heavy beam, a heavy column, braces or walls along the push, or heavier frames where neither fits), read
from the part and the test alone (`core/game/LevelHints.kt`); then **See how the senior would build it**:
a 3-star solution from the studio, drawn faint in blue over the plan and the frames, with **Copy it**.
Once it has been seen, that visit to the level gives at most one star; stars earned before are kept.
After a pass, **See the studio's solution** shows it beside the player's build with both costs, and says
whose was cheaper. Every level of the campaign has one (`core/game/StudioSolutions.kt`), and a test holds
that each passes core's checks, fits its budget and stands with three stars; it is one good way to build
the level, not the only one. The training building and the free site give no hints.

**The senior's "?".** On every level of the campaign a round **?** beside undo and redo opens the same
hints at any time, counted together with the ones on the result. Before a failed test there is no "where
it broke", so hint 2 says what to do first instead, read from the level and the build alone
(`core/game/FirstStepHints.kt`): the floors the level asks for need a slab on each loaded bay, a slab
needs beams under the edges that carry it, and a beam a column under each end down to the ground; the
first of those still missing, storey by storey from the ground, is named by the labels of the drawing,
and after them whatever core's readiness check still finds, or, with everything there, "press Test".
After a fall, with an AI available, **Ask the senior why** opens the same coach as **Why?**; without one it
is not offered. A player who has neither built nor tested for 45 seconds, with no card or test in the
way, gets the senior's offer once a visit ("Stuck? I can give you a hint."), which opens the help or goes
with **Not now**; with reduced motion it appears without moving. In the tutorial, which has its own
guide and no "?", a step that waits 15 seconds is shown again: a ring of light round the hand, and
"Try this:" before its line.

**Sounds.** The game has a few short cues: a tap, a part put in place, a test starting, gusts of wind, the
ground rumbling, a chime when a building stands, a star, a soft thud when it falls, and the start of the
story. None is a recording or a file: `core/sound` computes each one in Kotlin from sine waves and a
little noise, as 16-bit samples, with the loudest at a quarter of full scale (about −12 dB) and the
gusts and rumbles quieter still. Each platform only plays those samples: AudioTrack on Android,
AVAudioPlayer under an ambient audio session on iOS (the silent switch mutes it and other music keeps
playing), javax.sound on the desktop. Placing a part and a building falling also give a light vibration.
A **Sounds** switch in Settings, under Game, turns both off. Professional mode and Settings are always
silent, and the JVM test suite runs with sounds off. On the Mac the clips were opened, but nobody has listened to
them yet; on Android and iOS the players were compiled and never heard, and the
vibration has never been felt on a device.

**The free building site.** 30 XP of experience (three stars) open it. It has no lesson and gives no stars, and it asks what
to build before anything is built. Step 1 is the building: what it is for (a home, an office, a shop, a
library or a hall, which sets the weight of the furniture and of the people on every floor, in game
values) and how big it is (bays across and deep, the length of each bay, the storeys and their height).
Step 2 is the test: the weight always, people or not, and the wind and the ground shaking, each with
how hard and which way, beside a card that says in words what that test will ask of the building and a
small picture of the site. Then the building is given its structure in plan, frame and 3D as in a level,
under the sign "Free site · no coins, no stars"; "Change building or test" goes back to the setup, and
says so before taking away parts that no longer fit. A building that stands is finished in 3D as its
use, only for show and with nobody in it, under a flat roof that is its top slab, with nothing above:
a home; a shop below a home; a library with books wall to wall on storey 1 and tables to read at
upstairs; offices with desks; a hall with seats before a stage and open floors above. In a building with
more rooms than any level has, only the room the camera looks into is furnished.

The campaign was first twelve levels seen only from the front. They were moved to whole buildings
under the same ids, so stars a player had earned carry over, with one exception: "The short column"
had a foundation higher on one side, and the building model puts every foundation on level ground. A
stepped site would be a new kind of foundation and would need its own check, so that level was
dropped rather than faked. Its old record still loads. The elevation levels and their solver were
then removed from the code.

**Whole buildings.** Every level is a whole building on a grid in plan with storeys: columns where two
lines cross, beams, walls and braces on a line, slabs over a bay. The plan, each elevation and the 3D
view draw the same model, and a part has the same id in all of them; lines are labelled as on a
drawing, A, B, C one way and 1, 2, 3 the other. In the corner shop the walls can only stand at the back
and the sides, and the test warns that a real building would twist. **There is no 3D solver.** Each line of the plan is solved as a flat frame with the
same solver; a slab is a weight shared out to the beams at its edges and a floor that moves as one piece,
never analysed as a plate; a sideways push at each floor is shared among the frames along it by their
stiffness, without twisting; and the twist warning never changes a result. The details and what they
leave out are in [docs/METHODOLOGY_AND_SAFETY.md](docs/METHODOLOGY_AND_SAFETY.md#whole-buildings-plan-elevation-and-3d).
A building is edited in plan, one storey at a
time, and in the elevation of one line at once: side by side on a wide screen, as tabs on a phone, with
one selection shared by both and one tray. A slab is laid only in plan and a brace only in an elevation,
and its span is drawn from the shape of its bay, never chosen. The client's job comes first, and the
result tells the client's reaction, the stars and the game's sentence about the test, with the twist
warning under the buttons. The 3D view sits beside the plan and the frame, or in a third tab on a phone,
and shows the building moved by its test, drawn larger than it moved and saying so. A test plays back in
the frame where it matters and in plan before the result, with its loads drawn: furniture, people, and
the wind or the shaking with the way each comes. In 3D the building stands on a site with sky, hills,
footings and a tree; while a wind step plays the wind blows, streaks drifting, the tree leaning and a
flag flapping. A building that cannot stand comes down in its frame and in 3D, from the same fall, and
the screen says the fall is only for show. After a test that stands, the 3D view
finishes the building as the space its client asked for (a reading room, a bakery, a chess hall, a
potato store), with the client inside, and says it is only for show. None of that scenery, motion or
finish changes a result.

**The story.** The player gives a name (kept on the device, never sent to any AI provider) and starts
at Beam & Sway, an invented firm. The levels are grouped in four chapters (first jobs, taller
buildings, walls, whole buildings), each level is a commission from an invented client with one thing they insist on,
which is the level's lesson ("the shop front stays open: people need to see the bread"), and the client
says something after a win and after a collapse. Stars earn ranks, from junior engineer to partner.
None of the firm, its people or its clients stands for a real company, person or place. A test holds
every client's demand to what the level really is.

**Why the game and professional mode belong together.** Professional mode tells an owner what an
engineer should look at first; it can name an open ground floor, but it cannot make
anyone feel why they matter. The game does that part, with the same ideas and none of the owner's data. It is also all shared Kotlin: the
solver, the levels, the screens and the fall are in `commonMain`.

**How it is kept apart from professional mode.** The game tests only the made-up buildings of its levels,
never the home being assessed. Its code (`core/game`) imports nothing of the app but the two
languages, the rule engine and the stored assessments do not name the game, and a test reads the source
files to hold both. Progress is kept in a file of its own. Every stiffness, strength, weight and price
is a game value in game units, with no number from a building code, and every game screen carries the
sentence "A game with simplified physics. It says nothing about a real building." Passing a level is
not a check of any real design.

**The solver, and how it is tested.** Each line of a building is a plane frame solved by the direct
stiffness method: three unknowns at each joint, one linear solve for each load. Columns and beams bend;
a brace is a pinned bar and a wall is two crossed pinned struts, both described at the top of
`BuildingSimulation.kt`.
A test goes through up to four phases: the dead load (the floors with their furniture and finishes),
the people coming in, the wind from one side growing step by step, and the ground shaking harder step
by step, one way and then the other. The furniture and the people stay to the end; the wind drops
before the ground shakes, so the two sideways loads are tested one after the other, never together,
and the people are still in when the ground shakes. After each solve the part used
furthest beyond its game strength breaks, the frame is solved again without it, and so on until it
holds or cannot stand. The wind and the shaking are game values too: no pressure, load factor or
combination comes from any standard. The solver is tested against closed-form cases from any textbook of
structural analysis (a cantilever, a beam on two supports, a beam held at both ends, a portal frame
pushed sideways, a braced truss, and frames that cannot stand, which are refused). It is linear,
first order and quasi-static, and the collapse is a chain of brittle breaks: the table of what that
leaves out is in [docs/METHODOLOGY_AND_SAFETY.md](docs/METHODOLOGY_AND_SAFETY.md#the-building-game).

**Levels checked by search.** Nobody play-tested the levels, so the tests play them. The nineteen levels
of the campaign are held to a search: from the plain light frame, every single move (one part
heavier, one wall or one brace in any bay of any line and storey) must lose, except in the four levels
whose lesson is one move, where only that move may win: a heavier part on the middle line of "Two
rooms", a brace in the open ground storey of "The open ground storey", a wall in "The first wall", and a
wall in the ground storey of "Walls down to the ground". The heaviest frame must not win any level;
tempting half-answers must fail; and a stored answer must stand with every part below 90% of its
strength and take three stars. The tutorial is walked step by step as a screen would walk it, and
each of its tests ends as the step says.

**The coach.** After a test the game says in fixed sentences what broke first, how and when. With a
provider key the player may also ask an AI coach, which can only point at parts of this structure and
steps of this test and say what to try; it proposes no change to the building and applies nothing, and
only the next test says whether an idea helped. See
[docs/AI_AGENT.md](docs/AI_AGENT.md#the-coach-of-the-building-game). The game is complete without it.

**What was played, and what was never played.** The levels are proven winnable and losable by stored
builds and by the search above, not by a person: whether they are fun, fair or too hard has not been
tried. The screens are driven by headless tests (the opening story, the title, the town with its walk,
its places and its chapters, building in plan and in a frame, the test and its playback, the lesson
card, the result, the 3D view, the tutorial, the free site, the coach's card, a phone-sized layout,
Spanish). On a Galaxy Tab S6 Lite, at commit `2dde777`, these were seen: the title, a
building level in plan, frame and 3D, a collapse in the frame on level 5, "A big room" (a column on line
B broke first), the result card there with the senior's "why" and the game's hint, the wind in 3D, the
finished space of level 1 with its client, and the 3D view turned at about 60 frames a second, measured
with a system trace on that finished level. On a later build (commit `9cbc7c4`), on the free building
site, a two-storey library under a light wind from the side and a light quake both ways was tested three times: the light frame fell under its own weight, heavy columns with light beams fell in the wind at a beam of storey 1, and heavy columns with heavy beams stood, column B-1 at 92% of its strength; in 3D it was finished as two storeys under a flat roof, books downstairs and tables upstairs. The whole
campaign has not been played through by anyone, and no live coaching call has been made.

## Professional mode

The rest of this README up to "What works today" describes professional mode: the screening of a real
home from a drawing, photos and answers. Inside, it works as before.

## Why

A homeowner who sees a crack, or who added a storey years ago, usually has two options: ignore it or pay
for an inspection without knowing whether it is needed. StructLens sits before that decision. It never
answers "is my house safe?". It answers "what should a professional look at first, and what is still
unknown?", and it shows where every statement came from.

## How it works

```
Drawing / photos / answers ──► AI agent ──(typed tools)──► Domain state ──► Rule engine ──► Findings ──► Report
                                  ▲                            │
                                  └──── reads state, asks ─────┘
```

**The AI proposes, the engine decides.** A model can only call typed tools that record the quality of a
photograph, an observation, an answer, a question about the drawing, or a proposal of what the drawing
shows, which counts only after the owner confirms it. Findings and priorities come exclusively from deterministic
Kotlin rules, so the same assessment always gives the same result and a model cannot declare a building
safe. Unknown information stays unknown and is never read as good news.

**Three layers.** The rules are organised so that the tool works anywhere and can be made local. A
common core holds the signs and the owner questions that apply in any country, such as new damage, a
removed wall, the ground beside the building or added weight. A second layer follows how the home is
built: an adobe or plain brick home is asked for different photographs than one with columns and beams.
A third layer is for local context, where a rule tied to a territory and its published sources plugs in.
Peru is the first one and, in this version, only as a mechanism: its seismic zone table is empty until
its values are verified, so the report states no zone. With an unknown location the first two layers work
on their own. The core does not implement any country's standards. What is asked about the place, and
what is deliberately not stored, is in [docs/LOCATION.md](docs/LOCATION.md).

The method, the full list of rules and what each rule does **not** conclude are in
[docs/METHODOLOGY_AND_SAFETY.md](docs/METHODOLOGY_AND_SAFETY.md). The architecture and decision log are
in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and what the model can and cannot do is in
[docs/AI_AGENT.md](docs/AI_AGENT.md).

## The flow

Professional mode starts on a drawing board that says "Draw your house". There is no form first: the first stroke
creates the assessment, and "Have the AI read my drawing" leads straight on. From there every assessment is one path of six steps, shown in a step bar on
each of its screens, with a summary that says which step comes next:

1. **Your drawing.** The owner draws the floor plan by hand, seen from above, and can add stamps for
   doors, windows, columns and stairs and measure lines with a length typed on them. With a provider
   key, a model reads the drawing: it first asks the owner what the drawing does not tell it (whether
   two lines drawn side by side are a wall, a beam or a wall with a beam on top, what holds the house
   up, how many columns, how long a wall is, whether a side is open), and every question accepts
   "I don't know". It then proposes an outline, walls, openings, columns, beams and stairs, drawn over
   the ink. The app itself then asks, on one card for each kind the plan shows, the typical size of the
   columns, the beams and the walls in centimetres; a model never states a size, and "I don't know"
   stays unknown. The owner corrects the proposal and confirms it; only a confirmed plan is used. Photos of the building's own drawings can
   be attached here too.
2. **Your model.** The home as a 3D model raised from the confirmed plan: walls with their doors and
   windows, columns, beams under the floor above, stairs, one level per declared storey and the roof.
   Columns, beams and walls are drawn at the sizes the owner declared, and at schematic proportions
   otherwise; the legend says which. It can be turned, zoomed,
   lifted apart storey by storey, cut away to look inside and reduced to its structure, and the owner
   can paint its walls, roof, doors and window frames. Whatever was not drawn or declared is translucent
   with dashed edges and named as unknown. Two things are asked here when they are not known: whether the
   roof is flat or sloped, and whether the other storeys have the same walls as the one drawn.
3. **Photos.** The app asks for one photograph at a time, following the inspection plan, and keeps an
   interview log. With a key, the owner can send a photo for analysis and answer follow-up questions.
4. **Place and details.** Where the building is, then what it is made of, its storeys, what holds it
   up, the typical sizes of its columns, beams and walls, and what only the owner knows. Every question
   accepts "Not sure".
5. **Findings.** The rule engine turns everything recorded into findings with a review priority.
6. **Report.** Counts per priority, ordered next steps, the declared location, what was asked about the
   drawing with the owner's answers, declared lengths and declared sizes, what is still unknown, and
   the limits.

Beams, what holds the house up and the declared sizes shape the model and are printed in the report.
No rule reads them, and no size is compared with a requirement of any building code.

The first two steps are optional: an owner can also start from a photo, or from the list of
assessments, and never draw. Without a key the drawing is kept but nothing reads it, so there is no
confirmed plan; the built-in examples show a read plan without a key.

If a sign of possible immediate danger is reported, the inspection stops asking for photographs and shows
conservative safety guidance instead.

## What works today

In the app:

- The drawing board as the start, the list of assessments, and the six-step path above with its summary,
  in a phone layout and a wide layout.
- A deterministic rule engine with 30 rules. Each finding has a review priority, competing hypotheses,
  limitations, what is still missing, and a trace of where it came from.
- Four of those rules work from what the owner knows and a photo does not show, asked in an optional
  section of the profile: damage that is new or followed an event, a wall or support that was removed,
  the ground the building stands on, and weight that was added. "Not sure" never produces one of these
  findings; it is listed in the report as unknown.
- Five more rules work from yes / no / not sure questions about where the building stands: flooding or a
  river nearby, asked of every building, and timber touching the ground, the base of earthen walls, a
  heavy roof on earthen walls and rust near the sea, asked when the declared kind of land or material
  calls for them. Only a "yes" produces a finding.
- The place is picked offline: a country, and for Peru a department on a tappable map or from a list, and
  a province. No address and no coordinates are stored.
- A floor plan drawn by hand on a whiteboard (pen, line, rectangle, eraser, words, a street mark, a move
  tool, zoom and pan, and a pencil-only mode once a stylus has touched the board), with stamps for
  doors, windows, columns and stairs and measure lines the owner can type a length on. What the drawing
  shows is proposed by an AI model through a closed tool, after it asks the owner what it cannot see:
  at most twelve questions in three rounds, each a count, a length, yes or no, a choice or a few words.
  The proposal is drawn over the ink, corrected by the owner and used only once confirmed. Declared
  lengths are shown as declared and never used in a calculation; two that do not fit the drawing's
  proportions are flagged, and neither is preferred. One rule
  reads the confirmed plan: outline, inward corners, wall length in each direction, where the walls sit and
  how much of each side has no wall, with four screening findings whose thresholds are StructLens's own
  and unvalidated.
- The building's drawings, attached as photos of each sheet and kept apart from the evidence photos. The
  report lists them for the professional; an optional AI reading says only what kind of sheet each one
  is and what it shows, never a value from it. PDF files are not accepted yet.
- A sketch of what is known about the home, drawn as a small 3D scene that can be turned: a crisp line
  was seen in a photo, a dotted one was declared, a dashed one is unknown, and each finding is pinned on
  it. It takes its outline from the plan the owner confirmed, when there is one. It is not a survey or a
  structural model, and says so.
- A 3D model of the home raised from the confirmed plan: walls with their doors and windows, columns,
  beams and storeys, with members at the sizes the owner declared when there are any, drawn by a small 3D pipeline written in shared Kotlin on a Compose canvas. It can be turned,
  zoomed, lifted apart, cut away and reduced to its structure. Whatever was not drawn or declared is
  translucent and named as unknown; the model is not a survey and says so.
- What the building looks like: optional colours for walls, roof, door and window frames and a wall
  finish, picked by the owner by painting the model or proposed by a model from one photo, each with its
  source. It is stored and travels with the assessment and colours the 3D model; no rule or report reads
  it. A part nobody gave a colour to keeps a neutral one.
- Three more things only the owner declares shape the model and nothing else: whether the roof is flat or
  sloped (a sloped roof is drawn with two slopes over a rectangle and one slope over any other outline),
  where the stairs are, and whether the other storeys have the same walls as the one drawn. Only a "yes"
  to the last one makes the model repeat the drawn storey; otherwise the other storeys stay translucent.
  The roof and whether the storeys are alike are asked on the model step, and both can also be settled
  by a question about the drawing or in the AI interview. The model's legend says when storeys are
  repeated because the owner said so.
- Detail in the model that follows from what was drawn and declared, and adds no fact: a frame in every
  window and door, a sill under an outside window, a lintel over a wide opening, a step at a street
  door, a parapet round a roof declared flat, and floor slabs that show as bands. The band the building
  stands on is drawn as unknown, with dashed edges, until the owner says they know how the foundation
  was built. A sloped roof has an edge and eaves, and the walls go on up to it.
- What is scenery in the model is kept apart from what is known. A strip for the street is drawn only in
  front of the side the owner marked as facing the street; when the front is only assumed to be the
  bottom of the drawing, there is no street. In the dark theme the windows are lit: that is atmosphere,
  not a statement that anyone lives there or that the windows are where a photograph shows them. When
  the model is built up on screen, floors drop into place and walls rise; that motion shows the order of
  the storeys, nothing about how the building was built.
- A question about the drawing can settle three facts of the profile when the model marks it as doing
  so: the number of storeys, the shape of the roof and whether the storeys are alike. The reply is
  typed, it fills only what the profile does not know, and a reply that differs from what was already
  declared is not written: the earlier answer stays and the difference is raised to ask about.
- When reading a drawing fails, the board says what happened in plain words (no key, no credit, the
  provider not responding, an answer that did not pass the checks) and offers "Copy details": a short
  technical record without the key, the picture, the drawing or the owner's answers.
- Photos can be imported and viewed. Location and other metadata are stripped in pure Kotlin before a
  photo is stored. JPEG, PNG and WebP are accepted.
- The inspection plan shows which photographs are still needed and which need a retake.
- A safety interrupt screen that replaces the inspection when immediate danger was reported.
- Settings for the contest demo access with one line on what AI Vision uses, a privacy option, and,
  closed under **Advanced** until opened (open while a key is saved), the own AI provider key and the
  model, plus deleting all saved assessments.
- Ten built-in examples, each labelled as synthetic data, that show the whole flow without a key: from
  a one-storey adobe home and a timber home on posts to a five-storey building over shops, including one
  where the rules find nothing to report and one where almost nothing is known. Nine have a drawn plan
  of their own with stamps, a measure line, a confirmed plan and the questions their story would raise;
  on such a plan "See how this plan was read" replays the questions and recorded answers step by step,
  labelled as synthetic and not a live AI analysis. The tenth has no plan, on purpose.
- Assessments saved as one JSON file each, with their photos in a folder next to it.
- An assessment can be saved as a single file with its photos and imported on another device. The demo
  case is not exported or imported.
- The report can be exported as a page that opens in any browser, to print or save as PDF. Photos are
  not included in it. It includes what was asked about the drawing, the owner's answers and the
  declared lengths, with their sources named.
- "Ask about this finding": with a key, the assistant explains what the rule engine recorded for a
  finding. It cannot change the finding or its priority.
- Voice, where the platform offers it: dictating an answer through the Android system dialog, and
  reading the assistant's reply aloud on Android and iOS. Desktop has neither. This code is compiled on
  every platform but has never been exercised, on a device or otherwise.
- English and Spanish, switchable at runtime. The switch covers the interface and everything the rule
  engine writes: findings, photo requests, the report and the demo case. Rule ids, priorities and the
  order of findings are the same in both languages.

AI analysis:

- The agent talks to OpenRouter and is reachable once a key is entered in Settings → Advanced, or, without a key,
  through the [contest demo access](#contest-demo-access), which passes the same requests through the
  author's Worker and keeps nothing. A photo is sent only after the owner agrees for that photo, and the
  interview only after the owner agrees to share answers.
- The model can only propose typed tool calls. Every call is validated; a call that tries to set a
  priority or declare the building safe is rejected. Details are in [docs/AI_AGENT.md](docs/AI_AGENT.md).
- Without a key or the demo access, photos are stored unreviewed, no questions are asked, and the app says so. The rule
  engine then reports that the photographs have not been reviewed.
- **Live analysis has been run a few times, in a limited way, and not for the drawing.** The automated
  tests replace the network with a mock or a scripted agent. The runs against the real OpenRouter API
  are recorded in [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run): with
  `anthropic/claude-haiku-5.5`, the opt-in JVM test completed a photo turn, an interview turn and an
  explanation of a finding on an image drawn by the test, and one photo analysis was made from the
  Android app on an emulator, through the consent card, with a key saved in Settings.
  Reading a freehand drawing was seen by the owner on the desktop app, on builds before beams and sizes
  existed, with their own OpenRouter key, the default model and the app in Spanish: once a model asked
  a round of questions (the one on screen was written in English, a fault fixed since), and on a later
  reading a proposal reached the review with 4 corners, 5 walls, no openings and 6 columns, from a
  sketch of column boxes joined by double lines. The owner judged it incomplete: no beams, and nothing
  asked about the double lines. Whether the questions were answered to the end and whether either plan
  was confirmed was not recorded.
  Never run with a live model: the questions about double lines and about what holds the house up,
  proposing beams, the size cards after a live proposal, proposing the building's colours from a
  photo, reading a sheet of drawings, photos of real buildings, the iOS network engine, a photo or
  interview turn started from the Desktop app, and anything at all on a physical device.

Known limits of this build are listed in [docs/AI_AGENT.md](docs/AI_AGENT.md); the most visible ones are
that the key is not persisted on iOS and is stored unencrypted, readable only by the current user, on
Desktop.

## Known limitations

These are limits of the current design, not bugs waiting for a fix.

- **The rules are a prototype.** They have not been validated by independent structural engineers or
  against real buildings.
- **Little was verified on a physical device.** The app installs and launches on one Android tablet, a
  Galaxy Tab S6 Lite. Parts of the game were seen there (see "What was played, and what was never
  played"), and of professional mode the board, the list and a synthetic example's summary, 3D model,
  findings and report. Not verified on hardware: the camera, drawing with a finger or a stylus, a live
  analysis. The rest was exercised by tests, on an Android emulator, an iOS
  simulator and a Mac. Windows and Linux desktops were not tried beyond the tests passing on Linux in CI.
- **A plan needs a model.** Only an AI model turns a drawing into a plan, so without a provider key the
  drawing is kept and nothing more happens to it. That reading is tested with a scripted agent. With a
  live model it was seen twice by the owner on the desktop app, on builds before beams and sizes
  existed (see "What works today"), and the one proposal seen was incomplete; how well a real model
  reads a hand drawing or asks about it is otherwise unknown, and nothing has been run live since the
  questions about double lines and what holds the house up were added.
- **The model is a schematic.** Its ground plan follows the confirmed plan, and declared lengths when
  they agree, but heights are not to scale, a flight of stairs is laid along the nearest wall because
  nothing says which way it climbs, and whether a sloped roof has one slope or two is the model's
  choice. Storeys the owner did not describe are translucent shells.
- **Voice is unverified.** Dictation and read-aloud are compiled on every platform but have not been
  tried on a device. Desktop has neither, and iOS has read-aloud only. On Android, if the system closes
  the app while the dictation dialog is open, the dictated text is lost.
- **The provider key is not kept on iOS.** It lives in memory and has to be entered again after the app
  restarts. On Desktop it is stored in a file only the current user can read, not encrypted. On Android
  it is encrypted with a key held by the Android Keystore.
- **An assessment file has a size limit.** Photos are stored at full size, and one exported file can
  carry roughly 48 MB of them. When they do not fit, the export carries reduced copies (at most 2048
  pixels on the longest side) and says so; if even those do not fit, the assessment cannot be exported
  as one file.
- **Photo formats.** JPEG, PNG and WebP are accepted; HEIC is rejected. A PNG or WebP that depends on an
  embedded orientation tag is stored without it and may show rotated; photos from a camera are JPEG and
  keep their orientation.
- **Recorded words are not translated.** Switching the language rewrites what the rule engine writes,
  but not what was recorded: the owner's answers and the assistant's observations stay in the language
  they were written in, so a finding built on an observation can show a Spanish title over an English
  description. The published references keep their original titles.
- **The Spanish engine text has not been reviewed by a second reader.** It is checked by tests for
  completeness and for wording that reads as a verdict, not for style.
- **Live AI analysis is lightly exercised.** See "What works today"; no photo of a real building has been
  analysed, and a live model has read a freehand drawing only twice, on the desktop app, on builds
  before beams and sizes existed.
- **The game is a game.** Its physics is simplified on purpose (linear, in two dimensions, brittle
  breaks), its numbers are game values, and nothing in it describes a real building or the home being
  assessed. Its levels were checked by tests that play them, not by people. What only shows in plan,
  such as a building twisting because its walls are not balanced, is warned about in words and never
  simulated.
- **The pictures are renders, and the iOS UI tests have never been run in their current form.** The
  images under "Screens" are drawn by the test harness, not captured on a device. The iOS UI tests were
  rewritten for the drawing start, compiled, never run; see "iOS simulator UI tests".

## Run it

All commands are run from the repository root after a clean clone.

### Requirements

| For | You need |
| --- | --- |
| Everything | JDK 17. The Gradle wrapper downloads Gradle 9.7.1 itself. |
| Android | Android SDK with platform 37, and `ANDROID_HOME` set or a `local.properties` file with `sdk.dir`. Minimum Android version: API 24. |
| iOS simulator | macOS with Xcode and an iOS simulator runtime. Built here with Xcode 27.2. |

The first build downloads Gradle and all dependencies, so it needs a network connection. Measured once
on an Apple M5 from a fresh clone with an empty Gradle cache (the Kotlin/Native compiler was already
downloaded, so add its download on a new machine):

| Step, in this order | Time |
| --- | --- |
| `./gradlew :shared:jvmTest` (first command, downloads everything) | 9 min 32 s |
| `./gradlew :androidApp:assembleDebug` | 1 min 49 s |
| `./gradlew :androidApp:installDebug` | 4 s |
| iOS simulator build with `xcodebuild` | 6 min 27 s |
| iOS simulator UI tests with `xcodebuild test` | 2 min 45 s |

Later builds are much faster.

### Tests

```
./gradlew :shared:jvmTest
```

Runs the shared test suite on the JVM: 1772 tests at commit `4d177840`, 379 of them in the game's packages
(its engine, its coach and its screens). The
`ui` test package holds 179 of
them: 165 user-interface tests that drive the real app or one of its components without a window, so
they also run on a machine with no display, and the 14 of `ReadmePicturesRenderTest`, which do nothing
unless asked to draw the pictures. More tests of single screens, such as the whiteboard, the plan
questions and the report, sit beside their features. Some of them run with an analysis in progress, using a scripted
agent in place of the provider.

### Desktop

```
./gradlew :desktopApp:run
```

Assessments are stored in `~/.structlens/assessments`.

Packaging an installer is optional; running the app needs only the command above.
`./gradlew :desktopApp:packageDmg` (or `packageMsi`, `packageDeb` on their platforms) refuses to run on a
Homebrew JDK. Use another JDK 17 distribution such as Temurin for packaging, or add
`-Pcompose.desktop.packaging.checkJdkVendor=false` as a workaround. With that flag the macOS `.dmg` was
produced on a Homebrew JDK; the packaged app was not launched, and Windows and Linux packaging were not
tried.

### Android

Start an emulator or connect a device with USB debugging, then:

```
./gradlew :androidApp:installDebug
```

Open "StructLens" from the launcher. To only build the APK, run `./gradlew :androidApp:assembleDebug`.

### iOS simulator

Replace the device name with one listed by `xcrun simctl list devices available`.

```
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' \
  -derivedDataPath iosApp/build build

xcrun simctl boot "iPhone 18 Pro Max"   # prints an error if it is already booted; that is harmless
open -a Simulator
xcrun simctl install booted iosApp/build/Build/Products/Debug-iphonesimulator/StructLens.app
xcrun simctl launch booted io.github.jerrycode777.structlens
```

Xcode calls Gradle during the build to compile the shared Kotlin framework, so JDK 17 must be on the
path. You can also open `iosApp/iosApp.xcodeproj` in Xcode and press Run. The app icon is drawn from
the same geometry as the desktop icon.

### iOS simulator UI tests

The Xcode project has a small XCUITest target that taps through the real app on a simulator:

```
xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -sdk iphonesimulator -destination 'platform=iOS Simulator,name=iPhone 18 Pro Max' \
  -derivedDataPath iosApp/build
```

**These tests were rewritten for the drawing start, compiled, never run.** Nobody has run them, so
whether they pass is not known. They and the app compile with the command below, which starts no
simulator; it builds for Apple silicon simulators only, because the shared module has no Intel
simulator target:

```
xcodebuild build-for-testing -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' \
  -derivedDataPath iosApp/build EXCLUDED_ARCHS=x86_64
```

This is also the only check that builds the iOS app itself: the Gradle task used on every change
compiles the shared Kotlin for iOS but not the Objective-C header Xcode reads.

There are five: the start is a board that asks for a drawing, and reading it is offered only once
something is drawn; without a key the board says that reading needs the AI and keeps the drawing; the
example offered on the start is read step by step under its "synthetic" label; an example is walked from
the list to its model, its findings and its report; and choosing a photo on the start opens the photo
library without any form first. The tests find controls by their English text, so the simulator has to
be set to English. They draw by dragging across the middle of the screen. A run that draws leaves an
assessment named "Untitled building" in the simulator app.

### What was verified, and what was not

Three kinds of evidence are kept apart here: what the automated tests check on every change, what was
done by hand once on an earlier build and not repeated, and what has never been run.

**Checked on every change, last at commit `4d177840`:** `spotlessCheck`, the whole test suite on the JVM
(1772 tests, none failing), the desktop compilation, the Android debug build and the iOS simulator
compilation of the shared code; at that commit the iOS app and its UI tests were also built with
`xcodebuild build-for-testing`. These
run on a Mac; the tests, the formatting check and the desktop and Android builds also run in CI on
`ubuntu-latest`, without a display.

| Area | Verified by automated tests | Verified by hand | Never run |
| --- | --- | --- | --- |
| Rule engine, report, contradictions, inspection plan | Yes, in English and Spanish, including that both languages give the same findings | The findings (six, with their sources) and report of the synthetic two-storey example were seen on the Galaxy Tab S6 Lite | Against real buildings or by an independent engineer |
| Drawing board, stamps, measure lines | Yes: headless UI tests draw strokes, place stamps and type lengths | The board, with its disclaimer, was seen on a Galaxy Tab S6 Lite; nothing was recorded about drawing on it there | Drawing with a finger or a stylus was not recorded as verified on any device |
| Questions about the drawing, the proposal, its review and confirmation | Yes, with a scripted agent in place of the provider | Seen by the owner on the desktop app, on builds before beams and sizes existed, in Spanish: a live model asked a round of questions once, and on a later reading a proposal reached the review (4 corners, 5 walls, no openings, 6 columns), which the owner judged incomplete. Not recorded: answers given to the end, a plan confirmed | With a live model on Android or iOS; on this build anywhere |
| Example replay ("See how this plan was read") | Yes | | On a device |
| Model step (3D model) | Yes: the plan read into walls, openings, columns, stairs, storeys and roof; the painting order from many viewpoints; its gestures, views and painting, headless | Headless renders of the built-in examples were looked at, at tablet size in the light theme; not every view of every example. On the Galaxy Tab S6 Lite the synthetic two-storey example's 3D model was seen on its summary | Turning and zooming it with fingers on a device |
| Photos: import, metadata stripping, viewer | Yes, on the JVM | Once, on the iOS simulator on an earlier build: a sample photo with camera, date and GPS blocks was imported and the stored copy held only image data and its colour profile | The camera, on any device |
| Photo analysis and interview with a model | Yes, with a mock network and a scripted agent | A few live runs on an earlier build: the opt-in JVM test, and one photo from the Android emulator. See [docs/AI_AGENT.md](docs/AI_AGENT.md#recorded-live-run) | Real building photos; iOS; Desktop app; any physical device |
| Colours of the building from a photo | Yes, with a scripted agent | | With a live model |
| Beams, what holds the house up, declared sizes of columns, beams and walls | Yes: beams validated, stored and drawn; sizes accepted only as whole centimetres in range, unknown by default, never overwritten; the size cards and the details form, headless; and the rule engine gives the same findings, contradictions, inspection plan and report whatever they say | Headless renders of one example with beams were looked at | On a device; with a live model: the live readings seen were on builds before these existed, so whether a model asks about double lines or proposes beams well is unknown |
| Roof shape, stairs, storeys alike, answers that settle a fact | Yes: each is unknown by default, and the rule engine gives the same output whatever they say | | On a device; with a live model |
| Messages when reading a drawing fails | Yes, with a scripted agent and a mock network | | Against a real provider failure |
| Place picker and map of Peru | Yes | | On a device |
| Report screen and exported page | Yes: content and escaping of the page as text | | The page opened in a browser or printed; the save dialog |
| Import and export of an assessment file | Yes: the file format, limits and fresh ids | | The platform file dialogs |
| English and Spanish | Yes: every screen test names its language; engine text is compared across languages | | A review of the Spanish by a second reader |
| The building game: solver, levels, test, progress | Yes: the solver against closed-form cases; old progress files loading, with stars kept under the same ids; the timeline of a test; the wall between the game and the screening, on the source files | | By a person: no level was play-tested |
| Whole buildings: frames per line, slabs, floors shared out, twist warning, the nineteen levels, the tutorial and the free site | Yes: slab shares, a column under two frames, a floor moving as one piece, by hand-worked numbers; each level's half-answers lost, a fair answer won with three stars, and the one-move search; the tutorial walked step by step; the twist warning on a lopsided building and not on a balanced one | Seen on the Galaxy Tab S6 Lite: the title, a building level in plan, frame and 3D, a collapse in the frame (level 5, "A big room"), the result card with the senior's "why" and the game's hint, the wind in 3D, the finished space of level 1 with its client, and the 3D view turned at about 60 frames a second (measured with a system trace) on that finished level. At commit `9cbc7c4`, on the free building site, a two-storey library under a light wind from the side and a light quake both ways was tested three times: the light frame fell under its own weight, heavy columns with light beams fell in the wind at a beam of storey 1, and heavy columns with heavy beams stood, column B-1 at 92% of its strength; in 3D it was finished as two storeys under a flat roof, books downstairs and tables upstairs | By a person: no level was play-tested to the end of the campaign. Not seen on a device: the tutorial screen, the fall in 3D, the other levels' finished spaces, the free site's other uses |
| The game's screens and the fall | Yes, headless: the opening story, the town (a plot's states, the walk to a tapped plot and the level opening on arrival, at once with reduced motion, the home and the free site), building by dragging, refusals, the test, the lesson card, the result and its stars, a phone-sized layout, Spanish; the fall as numbers | A collapse in the frame, on the tablet, as above. The opening story, the town and the lesson card were not on the build seen on the tablet | On a desktop or a phone |
| The game's coach | Yes, with a scripted agent: every hint held against the test's record | | With a live model |
| Voice | Compiles on every platform | | Everywhere |
| The game's sounds and vibration | Yes: every cue is short, stays under its ceiling, starts and ends at silence and sounds the same every time. The players compile on every platform; the JVM test suite runs with sounds off | On the Mac the clips were opened; nobody has listened to them | Heard on Android or iOS; the vibration felt on a device |

**Done by hand once, on an earlier build, and not repeated since the start screen changed:**

| Step | What was seen then |
| --- | --- |
| Fresh clone | Every command in "Run it" was run from an empty directory with an empty Gradle cache, on macOS with an Apple M5, JDK 17 and Xcode 27.2. |
| Desktop | `:desktopApp:run` started the app and it kept running without errors. The window itself was not inspected. |
| Desktop packaging | Not verified. See the note under "Desktop". |
| Android emulator | `installDebug` installed the app and it opened on its start screen. Nothing further was tapped in that pass. |
| iOS simulator | On an iPhone 18 Pro Max simulator (iOS 27.0) the app built, installed and launched, and the XCUITest target of that build passed. Those tests have since been rewritten for the drawing start, compiled, never run; see "iOS simulator UI tests". |
| iOS device | Not verified. No signing team is configured in the Xcode project. |
| Windows and Linux | Not verified, apart from the tests passing in CI on Linux. |

**On hardware:** an earlier build installs and launches on a Galaxy Tab S6 Lite; the current one was not installed there. Seen there, in the
game's look and the dark theme: the title, a building level in plan, frame and 3D, a collapse in the
frame on level 5, the result card, the wind in 3D, a finished space with its client, the 3D view turned
at about 60 frames a second, and the free building site set up as a two-storey library, tested until it
stood and finished in 3D (at commit `9cbc7c4`); and in professional mode the drawing board with
its disclaimer, the list of assessments, and the synthetic two-storey example's summary with its 3D
model, findings and report. Never run on a physical device: reading a drawing with a live model, a
photo analysis, a call to the coach, the camera, and drawing with a finger or a stylus.

### Try the examples without an AI key

On the start screen choose **See examples**. It leads to the example assessments on the list of
assessments. The first one is a synthetic two-storey home with an unassessed added storey, a wall crack
and an unclear column photo. You can walk through its six steps: the drawing with its stamps and measure
line, the model, the photos still needed with a recorded interview, the details, the findings and the
report. On the drawing, **See how this plan was read** replays the questions asked about it and the
recorded answers, one at a time; it is labelled as synthetic and calls no model. Every example is
read-only and labelled as synthetic data on every screen that shows it; none describes a real building or
a live AI analysis.

With no key and the demo access turned off, you can still create your own assessment: the drawing, the place and details, the photo
import, the findings and the report all work. The drawing is then kept without being read, and photos
are stored without being reviewed.

### Add an AI key

StructLens never ships a key. During the judging no key is needed: the **Contest demo access** is on
by default (see [Contest demo access](#contest-demo-access)), and its switch in **Settings** turns it
off. A key of your own is optional: open **Settings**, open **Advanced: use your own AI key**, paste
your [OpenRouter](https://openrouter.ai) key under "Your AI provider key" and save it. The key stays on the device and is never written to this
repository; a key saved here wins over the demo access.

- **Model.** Also under **Advanced**. Leave the model field empty to use the default (`anthropic/claude-haiku-5.5`), or enter any
  OpenRouter model id that accepts images and tool calls.
- **Privacy.** "Only use providers that do not keep my data" is on by default. With it, a model that has
  no such provider fails instead of being routed elsewhere.
- **Consent.** Nothing is sent when a photo is added. Each photo is sent only when you choose "Send this
  photo for analysis" for it.

To check a key against the real API from the command line, without the app:

```
OPENROUTER_API_KEY=your-key ./gradlew :shared:jvmTest --tests '*LiveOpenRouterSmokeTest*' --rerun-tasks
```

Without the variable this test passes without doing anything. It uses a drawing, not a photo of a real
building, and it uses provider credit.

## Shared code

Measured, not estimated. Kotlin lines per source set, counted with:

```
for d in shared/src/commonMain shared/src/androidMain shared/src/jvmMain shared/src/iosMain \
         shared/src/commonTest shared/src/jvmTest androidApp/src desktopApp/src; do
  printf "%-26s %5s lines %3s files\n" "$d" \
    "$(find "$d" -name '*.kt' -exec cat {} + | wc -l | tr -d ' ')" \
    "$(find "$d" -name '*.kt' | wc -l | tr -d ' ')"
done
cat iosApp/iosApp/*.swift | wc -l          # the iOS launcher
cat iosApp/iosAppUITests/*.swift | wc -l   # the iOS UI tests
```

Result at commit `fd627b62` (lines include blank lines and comments):

| Source set | Kotlin lines | Files | What it contains |
| --- | ---: | ---: | --- |
| `shared/src/commonMain` | 80,535 | 303 | Domain, rule engine, agent, provider client, storage, evidence, the 3D model, the game and its solver, all UI |
| `shared/src/androidMain` | 415 | 7 | Camera launcher, locale switch, key storage in the Android Keystore, voice, the game's 3D triangles with a check of them on the GPU, the game's sound player |
| `shared/src/jvmMain` | 211 | 7 | Camera launcher (none on desktop), locale switch, key storage in a user-only file, voice (unavailable), the game's 3D triangles, the game's sound player |
| `shared/src/iosMain` | 225 | 8 | Camera launcher, locale switch, in-memory key storage, read-aloud, `MainViewController`, the game's 3D triangles, the game's sound player |
| `androidApp` | 33 | 1 | `MainActivity` |
| `desktopApp` | 92 | 2 | `main()`, the window and its icon |
| **Production Kotlin** | **81,511** | **328** | |
| `shared/src/commonTest` | 44,870 | 183 | Shared tests, including the UI tests |
| `shared/src/jvmTest` | 5,746 | 30 | JVM-only tests, including the gated picture, frame-time and demo-video recorders |

`commonMain` holds 80,535 of the 81,511 production Kotlin lines: **98.8%**. The iOS launcher adds 30 lines
of Swift, and its UI tests 162 more. Of the 50,616 lines of Kotlin tests, 44,870 (88.6%) are in `commonTest`
and run against the same shared code.

The code was also scanned for the Kotlin coding conventions (public declarations without KDoc, constant
naming, wildcard imports, non-null assertions, over-long lines, leftover TODOs, files over 450 lines): at
the last full scan, across 176 Kotlin files, it reported nothing. The code has grown to 536 files since
then and the scan has not been repeated in full; by line count alone, 46 production files are now over
450 lines (`AnnotatedPhoto.kt`, `AppScaffold.kt`, `AssessmentDestinations.kt`, `BuildingHints.kt`,
`BuildingModel3d.kt`, `BuildingPlanScreen.kt`, `BuildingSimulation.kt`, `BuildingWords.kt`,
`Components.kt`, `DemoHomes.kt`, `DrawingsScreen.kt`, `ElevationStage.kt`, `FindingsScreen.kt`,
`FinishedSpace.kt`, `FreeBuildingSetup.kt`, `FreehandPlan.kt`, `GameBuilding.kt`, `GameFall.kt`,
`GameHud.kt`, `GameKit.kt`, `GameMapScreen.kt`, `GameStory.kt`, `GameStoryIntro.kt`,
`GameTitleScreen.kt`, `GameTown.kt`, `GameTownPlaces.kt`, `GameView3D.kt`, `InspectionAssistant.kt`,
`InspectionScreen.kt`, `InspectionToolbox.kt`, `LocationPicker.kt`, `MeshBuilder.kt`, `ModelOverlay.kt`,
`ModelRenderer.kt`, `OpenRouterAgent.kt`, `PathUi.kt`, `PeruDepartmentMap.kt`, `PlanInterview.kt`,
`PlanQuestionStep.kt`, `PlanSketchRule.kt`, `PlanStage.kt`, `PlanWhiteboard.kt`, `ProfileScreen.kt`,
`ProposalEditing.kt`, `ReportScreen.kt` and `ToolSchemas.kt`).
Formatting is enforced by ktlint through Spotless.

## Project layout

- `shared/` — Kotlin Multiplatform module for android, jvm, iosArm64 and iosSimulatorArm64.
  - `core/domain` — immutable, serializable model, including the freehand drawing, the questions about
    it, the confirmed plan and the building's appearance.
  - `core/assessment` — rule engine, rules, inspection plan, context questions, report, contradiction
    detection and the regional strategy seam.
  - `core/knowledge` — published references, cited by title and publisher only.
  - `core/location` — the divisions of Peru as names, and the outline of its departments for the map.
  - `core/storage` — JSON file per assessment and the observable app state.
  - `core/evidence` — photo import and metadata stripping.
  - `core/agent` — AI agent port, turn loop, validated tools, the OpenRouter client and key settings.
  - `core/bundle` — one-file export and import of an assessment with its photos.
  - `core/voice` — ports for dictation and read-aloud, with per-platform implementations.
  - `core/demo` — the labelled synthetic cases.
  - `core/game` — the building game: the frame solver, parts, levels, the test of a build and the
    player's progress, and the whole buildings in plan with storeys, tested one frame for each line.
    Game values only; it reads nothing of an assessment.
  - `core/coach` — the game's optional AI coach, outside both the game and the screening agent.
  - `core/sound` — the game's sound cues, computed as samples in Kotlin, and the port each platform
    plays them through.
  - `designsystem`, `features/*` — shared Compose Multiplatform UI: the drawing board the app starts on
    (`features/welcome`), the path, its summary and the model step (`features/path`), the whiteboard
    with the plan questions and the review (`features/plan/freehand`), the sketch of what is known and
    the 3D model with its own geometry in `features/building/scene3d` (`features/building`), the place
    picker (`features/location`), the building's drawings
    (`features/drawings`), the game's title, opening story, town, levels in plan, frame and 3D, lesson card, tutorial, free site, test and fall (`features/game`) and the screens of each step. `App.kt` is
    the entry point, `AppScaffold.kt` and the `*Destinations.kt` files compose the screens,
    `Navigation.kt` holds the back stack and `AppServices.kt` builds the long-lived objects.
- `androidApp/`, `desktopApp/`, `iosApp/` — launchers that call the shared `App()`.
- `docs/` — architecture, methodology, the AI agent, location and context, and the screencast script.

## Development

```
./gradlew spotlessApply    # format with ktlint, official Kotlin style
./gradlew spotlessCheck    # check formatting
```

## License

Apache License 2.0. See [LICENSE](LICENSE).
