# Demo script

A screencast of three to five minutes that a judge without an engineering background can follow. It
follows the order of the app: the title, the opening story, the town and its tutorial, a level won, a
collapse, the coach, a warning,
and then professional mode, where an AI reads a hand-drawn plan and a rule engine lists what an engineer
should check.

The script has three parts, in this order. Part C is the building game and needs no key. Part A is
professional mode on a built-in example and needs no key and no network: everything in it is covered by
the headless UI tests. Part B is professional mode with a house drawn on the spot and needs a live AI:
your own provider key, or, during the judging, the contest demo access (see "Contest demo access" in the
README), which needs no key. Of Part B, only reading a drawing has been seen with a live model, by the owner on the
desktop app, on builds before beams and sizes existed; nothing in it has been run live on this build or
on a tablet or phone, so it must be rehearsed and can be dropped.

The app opens on the title screen of the game, where a new player first sees the opening story by itself.
The title has one big Play, which leads into the town; the levels, the free site and professional mode are
all places there. Professional mode is reached from the player's own home, **Your real home**, at the start
of the town's road. Its picture carries an **AI Vision** tag: inside, a vision model reads the plan the
owner draws and the photos they send. Entering the home goes straight in, with no card: the contest demo
access is on by default, so AI Vision works with no key, and a small line on the drawing start says so
("AI Vision reads your drawing through the contest demo access; nothing is kept."). An own key is
optional, in Settings → Advanced; Settings also turns the demo access off.

Each step lists the screen, the action and one line of narration. The **Status** column says how far that
step has been verified, in these words only:

- **Tested headless**: an automated UI test drives this step in the real app without a window. Nobody is
  recorded as having watched it on a screen in this form.
- **Seen once, earlier build**: done by hand once on an earlier build and written down in the README or
  in `docs/AI_AGENT.md`; not repeated on this build.
- **Never run**: the code exists and its logic is tested with a scripted agent or a mock, but this step
  has not been run for real. Rehearse it before recording and drop it if it does not work.

On hardware, the app installs and launches on a Galaxy Tab S6 Lite. Seen there, in the game's look and
the dark theme: the title, a building level in plan, frame and 3D, a collapse in the frame on level 5,
the result card with the senior's "why", the wind in 3D, level 1 finished with its client, and the free
building site set up as a two-storey library, tested until it stood and finished in 3D, books downstairs
and tables upstairs; and in professional mode the start board with its disclaimer, the list of assessments,
and the two-storey example's summary with its 3D model, findings and report. No live AI call was run on
it: not a reading of a drawing, not a photo, not the coach. Every step below still has to be rehearsed on the device you record
on.

Record on a tablet or a phone-sized screen and switch to the desktop app for step A8. Use the app in
English. Before recording, delete leftover test assessments in Settings so the list shows only the
examples.

## Before you record

- Part B needs a live AI. The simplest is the contest demo access, which is on by default while it is
  open: no key to hide. With your own OpenRouter key instead, save it in Settings → Advanced and keep it out of the
  recording: type it before recording, and record Part A first, then save the key.
- Step B4 needs a photo of a real wall or column that you are allowed to show, in the device's photo
  library.
- Step A8 needs the desktop app running (`./gradlew :desktopApp:run`).
- While an analysis is running, the details cannot be edited and "Delete all" is disabled; wait for it
  to finish before moving on, so the recording does not show a greyed-out form.
- Do not say or imply that StructLens tells whether a house is safe. Use the words "what to verify" and
  "what a professional should check first".
- Do not present the example's questions and answers as a live analysis. The app labels them
  "EXAMPLE · synthetic questions and answers, not a live AI analysis"; keep that label in frame.

## Part C: the building game

The game needs no key. Its buildings and clients are made up, and every game screen says so: keep the
line "A game with simplified physics. It says nothing about a real building." in frame at least once.
Every level is a whole building, edited in plan and in the frame of one line at a time, and seen in 3D.

Before recording, pass levels 1 to 8, because a level opens only with the experience it needs (10 XP
for each level before it; every star earns 10 XP).
Each of these builds is the plain frame (a light column on every node of every storey, a light beam on
every bay of every line and floor, the lightest slab that reaches across each bay) with the changes
below, and each is held by the level tests to stand with three stars:

- Level 1, "A long room": the two beams on lines A and B made heavy.
- Level 2, "Floors on floors": the four columns of the ground storey made heavy.
- Level 3, "Two rooms": the two ground columns on line B and the beam on line B made heavy.
- Level 4, "Long rooms": the beams on lines A, B, C and D and the four columns on lines B and C made
  heavy.
- Level 5, "A big room": the four beams around the big room and the four columns on lines B and C
  made heavy (its slab is the thick one, the only one that reaches across it).
- Level 6, "The wind": one diagonal in the frame of line 1 and one in the frame of line 2.
- Level 7, "Too much sway": a diagonal in every bay of lines 1 and 2, on both storeys, slanting one
  way and the other in turn.
- Level 8, "A long shed": the beams on lines A to E and every column made heavy.

Then reset nothing: C2 is replayed on a level that is already passed.

| # | Screen | Action | Narration | Status |
| --- | --- | --- | --- | --- |
| C0 | The title, the opening story, the town, then the tutorial | Tap **Watch the intro** and tap through its five pictures to **Start** (on a fresh install the story plays by itself, the name card follows, and then the town, where the firm's senior asks "Your first day! Want to learn the basics on the training site?": **Yes, show me** walks the engineer to the training site and opens the tutorial; **I'll explore first** leaves level 1 open). On a returning player's title, **Replay the tutorial**, or tap the training site in the town: read the first-day card from Beam & Sway, and follow the hand on the training building, one room on four heavy columns: a column on each corner in plan; the front and back beams dragged from column to column in plan, then, the other way, a beam put on top in the frame of each side; a slab on the bay. Press **Test it**: the weight holds, and when the people come in the front beam breaks and the floor falls. Make the front and back beams heavy and test again: the floor holds, but the wind against the long side bends the side frames until the side beam on line A breaks. Open the frames on lines A and B and put a brace in each; test again: the wind is held, but the earthquake shakes the room side to side, across the braces, and the front beam breaks. Open the front and back frames and put a wall in each; test once more: it stands through the weight, the people, the wind and the earthquake. The first time, the town opens and the engineer walks from the training site to level 1. | "A town where families build their homes a storey at a time, and the ground shakes. In StructLens I am a young engineer at a small firm. On my first day I build one room and test it: its weight, the people, the wind, an earthquake. Each test breaks something new: the long beams, then a side beam in the wind, then a front beam in the earthquake. A brace stops the wind along the sides, but not the shaking along the front: each direction needs its own, so walls go there. Every line of the plan is a frame." | The story is tested headless (`GameStoryIntroUiTest`: its pictures in order, Skip, Start and the name card after it). The senior's question, both answers, the training site in the town and the walk to level 1 after the first tutorial are tested headless (`AppFlowUiTest`). The tutorial screen is played through headless (`BuildingTutorialUiTest`, with the hand and its 15-second nudge on the brace and wall steps), and each of its four tests ends as its step says, in the phase it says, at the part it says, held by core's `BuildingTutorialTest`. **Never run**: watched on a screen. |
| C1 | The town, then level 1, "A long room" | The engineer walks from the training site along the road to the first plot, and level 1 opens on arrival. Read Mrs. Petronila's card. Build the plain frame: a column on each corner, a beam on each side, the slab. Press **Test it**: under the furniture alone, the beam on line A bends beyond its strength, and the floor falls. Make the beams on lines A and B heavy and test again: it stands; the senior's card "What you learned" says what the level taught, and after **Got it** the result gives three stars; in the 3D view the room is finished as the reading room she asked for, over her garden, with her inside. Press **Next level**: back in the town, the engineer walks from her finished room to the next plot. | "Every level is a client, and every line of the plan is a frame. The room is narrow, so the slab rests on its two long sides, and those beams carry it all. Heavier beams there, and it stands. The numbers are game values, but the calculation behind the test is a real frame solver." | The engine's results for exactly these two builds are what this text says: the first falls at that beam under its own weight and furniture, the second stands at three stars with a column at 81% of its strength, held by `DemoScriptTest`. On the Galaxy Tab S6 Lite the finished room with Mrs. Petronila was seen, and turned at about 60 frames a second. The walk from the training site after the first tutorial, from a passed plot after **Next level**, and the level opening on arrival (at once with reduced motion) are tested headless (`GameTownTest`, `AppFlowUiTest`). Building it by hand from the plain frame: **never run**. |
| C2 | Level 9, "The open ground storey" | Read Mrs. Migas's card: the walls of the two upper storeys are already there, and the bay on the left of the shop front stays open. Build the plain frame and press **Test it**: the furniture, the people, then the ground shakes along X, harder and harder; at step 5 of 5 a column of storey 1 on line B is bent beyond its strength, and everything goes at once. Watch the playback in the frame where it matters and in plan, the building coming down in its frame and in 3D, then the result. | "The building has stiff walls upstairs and an open storey below. When the ground shakes, almost all the movement happens in the open storey, and that is where it breaks. It is the same idea the screening raises as an open ground floor; here I can see why." | The level tests hold that the plain frame falls and that its first break is in the ground storey. The column, the step and "everything at once" are held by `DemoScriptTest`. The playback and the fall are tested headless; the fall is decoration and decides nothing. A collapse in the frame was seen on the Galaxy Tab S6 Lite on level 5, "A big room", where a column on line B broke first; the fall in 3D has not been seen on a device. Building it by hand: **never run**; it is 45 parts, so build it before recording or speed that part up. |
| C3 | The same result, the panel under it | Read the panel headed "From the test", with its note "Written by the game from what the test measured. No AI." | "Without any AI the game tells me what broke first, how and when, from the test's own record." | Tested headless, in English and Spanish. |
| C3b (optional) | The same result, stuck | Press **Want a hint?** three times: the idea (the level's lesson), then where it broke, its line marked in the plan with the kind of change that helps, then **See how the senior would build it**: a 3-star solution from the studio, drawn faint in blue. Do not copy it if you want to keep the stars: once seen, this visit gives at most one star. The same help is behind the senior's round **?** beside undo and redo, at any time: on a fresh level, before any test, its second hint says what to build first ("storey 1 still needs columns at A-1, B-1, A-2, B-2"). Left alone 45 seconds, the senior offers it by himself: "Stuck? I can give you a hint." With an AI available, after a fall, the help also offers **Ask the senior why**, which opens the same coach as C4. | "When I am stuck the senior helps one step at a time, as a puzzle game does. I can ask him at any time, even before my first test; and if I sit still for a while, he offers. The last step shows a solution from the studio, and then this try is worth one star at most." | Tested headless, in English and Spanish (`BuildingHintsUiTest`, `SeniorHelpUiTest`: the "?" on a level and not on the free site or in the tutorial, the hints before a test, the offer at 45 seconds and not before, the tutorial's step shown again at 15 seconds, "Ask the senior why" with a scripted agent and not without an AI); what to do first is held by `FirstStepHintsTest`, where following it on every level leads to a building ready to test; every studio solution is held to stand with three stars by `StudioSolutionsTest`. **Never run** on a device. |
| C4 | The same panel, with a key saved or the demo access on | Tap **Ask the coach**. Read the line that says what is sent, then the coach's hints ("What happened", "Where to look", "Something to try") and its story of the test, and tap one to light up its parts. Make a change yourself, and test again. | "With my own key I can ask an AI coach. It can only point at parts of this building and steps of this test, and every sentence is checked against the test's record. It changes nothing and decides nothing: the next test does." | **Never run** with a live model: no live coaching call has been made. Tested with a scripted agent, which the app labels "EXAMPLE · scripted coach, not a live AI answer". Rehearse it; drop it if it does not work. |
| C5 | Level 9 again | In the frames of lines 1 and 2, put a diagonal in every ground-floor bay that is not shop front (three of them), and test: it stands, with three stars. | "Diagonals where the building allows them, down in the open storey, and it holds." | The level tests hold that this build stands with every part below 90% of its strength and three stars. One diagonal alone can also stand, at 99% of a column's strength or more (held by `DemoScriptTest`), which is why this step uses three. Built by hand: **never run**. |
| C6 | Level 17, "Corner shop" (open every level for testing by holding the map's title) | Build the stored answer: the plain frame, line B made heavy (its four columns and two beams), walls on both bays of line 2 and on lines A and C, both storeys; nothing on the glass front of line 1. Press **Test it**: it stands, with three stars, and under the buttons the warning that on storeys 1 and 2, for a push along X, the stiff parts stand about 40% of the plan off the middle of the weight. | "The front is glass, so the walls stand at the back and at the sides. It stands, and the game tells me honestly what it cannot show: a real building like this would twist as well as sway. This game does not simulate twisting, and says so." | The level tests hold that this build stands with three stars and gets the warning for storey 1 along X; the shares (42% and 41%) are held by `DemoScriptTest`. Opening a level ahead by holding the title is tested headless and shown nowhere on screen. **Never run** on a device. |

Then go on to professional mode, which is where Part A begins: in the town, walk the engineer back along
the main road with the arrows to the crossroads at its start, then down the side street to **Your real
home**, and press **Enter** (or tap the house). The drawing start opens at once; the first time, the
firm's senior's short guide opens over it (**Skip**).

## Part A: professional mode, the example, without a key

| # | Screen | Action | Narration | Status |
| --- | --- | --- | --- | --- |
| A1 | The real home, then the drawing start | Hold on the **AI Vision** tag on the house, enter, and hold on the small line under the board: "AI Vision reads your drawing through the contest demo access; nothing is kept." | "Many families build and extend their homes without ever talking to a structural engineer. StructLens does not tell you if a house is safe. Inside this house, an AI vision model reads the plan I draw and my photos: through the contest demo access, which keeps nothing, or with my own key, which stays on this device. First, an example." | Tested headless (`AppFlowUiTest`: the home opens at once, the demo access is on by default and the line is shown). **Never run** on a device. |
| A2 | The example, then its summary | Tap **See examples** and open **Two-storey home over a shop (synthetic demo)**. Tap **Summary** and hold on its six steps, then go back to **Your drawing**. | "This is a built-in example, labelled as synthetic on every screen. Every assessment is the same six steps: your drawing, your model, photos, place and details, findings, report." | Tested headless. The example's summary was seen on the Galaxy Tab S6 Lite, reached from an earlier build's start board. |
| A3 | Your drawing | Open **Your drawing**. Point at the ink, the column stamps along the front, and the measure line with 8 m typed on it. | "The owner drew the floor plan by hand, seen from above, stamped the columns and typed one length they knew. The drawing is not to scale and nothing is measured from it." | Tested headless |
| A4 | Your drawing, replay | Tap **See how this plan was read** and step through the four questions with **Next**. Keep the "EXAMPLE" label in frame, and hold on the last one: "What holds the house up: columns and beams, or the walls themselves?" | "Before proposing a plan, the AI asks what a drawing cannot show: is the front open, how many columns, how long is this wall, and, in plain words, what holds the house up. Only the owner's answer counts, and 'I don't know' stays unknown. The sizes of columns, beams and walls are asked by the app itself, never by the AI; this example's are in its report. In this example the questions and answers are recorded, not live." | Tested headless |
| A5 | Your model | Open **Your model**. Turn the model with one finger. Tap **Exploded** to lift the storeys apart, then **Cut-away** and look into storey 1: the shop front open between its columns with the beam over it, the walls from front to back, the stairs and the back window. Tap **What am I seeing?** and hold on the legend. | "The home appears as a model raised from the confirmed plan: the walls, the openings and the columns I drew. What nobody drew or declared is translucent, and the legend names it: here the upper storey and the roof. It is a schematic, not a survey, and heights are not to scale." | Tested headless, and looked at as headless renders of this example at tablet size. This example's model was seen on its summary on the Galaxy Tab S6 Lite. **Never run** on a device: turning and zooming with fingers. |
| A6 | Photos | Open **Photos**. Point at the photos taken, the next photo asked for, and the recorded interview. | "The app asks for one photo at a time. In an example the pictures are drawings, labelled as not being photos." | Tested headless |
| A7 | Findings, then one finding | Open **Findings**. Point at the overall priority and the sketch with its numbered markers, then open the first finding: "Possible explanations", "What we do not know", and the trace at the bottom. | "The top line is a review priority, not a safety score. Every finding lists several possible explanations and what is unknown, and its trace shows where it came from: the owner's answers or drawing, then a rule in the rule engine. No AI model decided this priority." | Tested headless. Seen on the Galaxy Tab S6 Lite. |
| A8 | Report, then the desktop app | Open **Report**. Scroll through the next steps, "The drawn plan: questions and declared lengths" with its line "The plan shows 3 beams." and the typical sizes (columns 25 × 25 cm, beams 25 × 40 cm, walls "I don't know"), "What is still unknown" and "Limits of this report". Then show the same example in the desktop app on its wide layout. | "The report is what I would hand to an engineer: what to verify, in order, what was asked about my drawing and what I answered, the sizes I declared, which the app prints and never judges, what is still unknown, and the limits of this screening. The same Kotlin code draws this on Android, iOS and Desktop." | Report: tested headless, and seen on the Galaxy Tab S6 Lite. Desktop: the app started once on an earlier build and its wide layout passes the headless tests; the window was not watched. |

## Part B: professional mode, your own house, with a live AI

| # | Screen | Action | Narration | Status |
| --- | --- | --- | --- | --- |
| B1 | Start | With the demo access on (the default) or your own key saved in Settings, enter **Your real home** and hold on the board that says "Draw your house" and on the line "Preliminary screening and guidance. Not a safety certificate." Draw a simple house: an outline, one inside wall. Add a door stamp and a measure line, and type its length. | "Now a real case. There is no form first: my first stroke starts the assessment, and it is saved as I draw." | Drawing, stamps and measure lines: tested headless. **Never run** with a finger or a stylus on a device, as far as is recorded. |
| B2 | Your drawing | Tap **Interpret my drawing**, agree to send the drawing, and answer the questions the AI asks, using **I don't know** for one of them. | "The drawing leaves the device only when I agree. The AI asks a few questions; it cannot state a length or a count itself." | **Seen once, earlier build**, by the owner on the desktop app in Spanish, before beams and sizes existed: a live model asked a round of questions; whether they were answered to the end was not recorded. **Never run** on this build, on a tablet or phone, or with the questions about double lines and what holds the house up. Tested with a scripted agent. Whether a real model asks useful questions, or stops after asking, is unknown. |
| B3 | Your drawing, review | Answer the app's cards about the typical size of the columns, beams and walls, one of them with **I don't know**. Then look at the proposal over the ink, correct one thing, and tap **This is my plan**. | "The sizes are asked by the app, not by the AI, and they are only what I say: nothing is measured and nothing is judged. The AI proposes, I correct, and only what I confirm is used. The rule engine never reads the ink or the proposal, only the confirmed plan." | **Seen once, earlier build**, by the owner on the desktop app, before beams and sizes existed: a live proposal reached the review with 4 corners, 5 walls, no openings and 6 columns, and the owner judged it incomplete; whether it was confirmed was not recorded. **Never run**: the size cards after a live proposal, a live proposal with beams, any of it on a tablet or phone. The size cards, the review and its corrections are tested headless. |
| B4 | Photos | Open **Photos**, choose a photo, read the first sentence of the "PHOTO NOT REVIEWED" card, then tap **Send this photo for analysis**. | "A photo is sent only when I choose to send that photo, and its location and camera data are removed before it is stored. The model can only propose observations; it cannot write a finding or a priority." | **Seen once, earlier build**, from the Android emulator with a test image that was not a building. Never run with a photo of a real building, on iOS, on Desktop or on a device. |
| B5 | Place and details | Open **Place and details**, pick the place, and answer two questions, one of them with "Not sure". | "Every question accepts 'Not sure', and the app never guesses." | Tested headless |
| B6 | Findings, a finding, then "Ask about this finding" | Open a finding, tap **Ask about this finding**, then **Explain this finding**. | "I can ask the assistant to explain a finding in plain words, in my language. It explains what the rule engine recorded. It cannot change it." | **Seen once, earlier build**, through the JVM test only, answered in Spanish. Never run from this screen in the app. |
| B7 | Report | Open **Report**, then **Export report** and save the file. | "It exports as a page I can print or save as PDF." | The page's content is tested. **Never run**: the save dialog, and the page opened in a browser. |
| B8 | A slide or the README table | Cut to the shared-code table in the README. | "About 99 percent of the Kotlin in this project is shared: the model, the rules, the AI agent, the storage and every screen. The platforms add only the launcher, the camera and photo picker, voice, key storage, the call that hands the game's 3D triangles to the screen, and the player for the game's sounds." | The figure is measured (98.8% at commit `59bb03e7`; re-run the command in the README before recording). |
| B9 | Start | Return to the start and hold on the disclaimer line. | "StructLens is a preliminary screening and a guide. It does not certify safety and does not replace an on-site evaluation by a structural engineer." | Tested headless |

## If something cannot be shown

- **The game's long build is too slow to record:** show the collapse on level 1 instead, "A long room":
  its plain frame is nine parts, and it falls under its own weight and furniture when the beam on line A
  breaks; heavy beams on lines A and B make it stand.
- **The coach does not answer in rehearsal:** drop C4. Do not present the scripted example as a live
  coach.

- **No key or no network, or the demo access is closed:** record Part A only, through **See examples**
  on the drawing start, and close with B8 and B9. A closed demo access says "The contest demo access is
  closed. Use your own key in Settings, under Advanced."
- **No live request through the demo access is on record.** Rehearse Part B with it before recording.
- **The model's questions or proposal do not work in rehearsal:** drop B2 and B3 and let the example's
  replay (A4) carry that part. Do not re-enact a live reading with the example.
- **The model is slow or hard to turn on the recording device:** turning it has not been tried on hardware. Keep
  A5 to the first view and the legend, without turning.
- **Export does not work in rehearsal:** drop B7 and end the report on screen.
- **Short on time:** drop B5 and B6.

## What not to show

- The game as if it said anything about a real building, or a level's stars as a check of a design.
- The Settings screen with a key visible.
- Any real person's home, address or face without permission.
- Voice dictation and read-aloud: the code is compiled but has never been run.
- Moving an assessment file between devices: the format is tested, the file dialogs have never been run.
