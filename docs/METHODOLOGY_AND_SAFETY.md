# Methodology and safety

StructLens is a preliminary screening aid. It helps a home owner collect photographs and answers, and
it tells them what a qualified professional should look at first. It does not inspect, measure, calculate
or certify anything.

**The rules described here are a prototype built for a student competition. They have not been validated
by independent qualified professionals or tested against real buildings.**
Treat every output as a reason to ask a professional, never as an answer.

## What StructLens never does

- It never says that a building is safe, and it never says that a building is unsafe.
- It produces no safety score, no probability of collapse and no estimate of capacity.
- It gives no repair or strengthening instructions, no dimensions and no material quantities.
- It does not replace an on-site evaluation by a qualified structural engineer or the local authority.

## How a screening works

1. The owner answers questions about the building (the profile). Any question can stay unanswered.
2. The owner adds photographs, each taken for a stated subject such as the facade or a column.
3. An AI model may review the photographs. It can only record three kinds of things, through typed
   tools: the quality of a photograph, an observation of a visible sign, and an answer the owner gave.
4. A deterministic rule engine written in Kotlin reads the profile, the photographs and the observations
   and produces findings. Each finding has a review priority.
5. The inspection plan lists which photographs are still missing or need to be retaken. Which parts it
   asks for follows the declared material: a building whose walls carry the weight (adobe, or brick
   without columns) is asked for its walls, their corners and their meeting with the roof, not for
   columns, beams and beam-column joints. When the material is unknown, everything is requested.
6. The report rearranges the findings into counts, next steps, unknowns and limitations.

The AI proposes; the rule engine decides. The model cannot create, remove or change a finding or a
priority. The same assessment always produces the same findings: rules use no clock, no randomness and
no network or file access.

## Two languages, one result

The rule engine writes its findings, photo requests and report sentences in English or in Spanish. The
language changes the wording and nothing else: the same assessment produces the same findings, with the
same priorities, sources and order, in both. The Spanish wording follows the same limits as the English:
it never says that a building is safe or unsafe. Answers and observations are kept in the language they
were recorded in and are not translated.

## Four kinds of information, kept apart

| Kind | Where it comes from | How it is treated |
| --- | --- | --- |
| Owner declared | Answers given by the owner | Taken as stated, never verified. Recorded with the source "owner declared". |
| AI visual analysis and AI inference | What a model reports seeing in a photograph, or infers | An observation, never a diagnosis. Recorded with its source and a confidence level. |
| Rule output | Findings produced by the rule engine | The only place where priorities come from. Recorded with the source "rule engine". |
| Unknown | Anything not answered or not photographed | Stays unknown. It is never replaced by an assumption or a typical value. |

Every finding lists the sources it relies on, and the observations and photographs behind it, so a reader
can trace where each statement came from.

Unknown information is never read as good news. An unanswered question is not treated as "no", and a part
of the building that was not photographed is not treated as free of problems.

## The interview log

Every question put to the owner is kept in an ordered log on the assessment: who asked it (a fixed
question of the app, or a follow-up chosen by the AI agent), the answer in the owner's words, the source
of the answer, and which profile fields or observations were set from it. A question that was not
answered stays in the log as unanswered.

The log exists for traceability. It shows how each piece of the assessment was obtained. The rule engine
does not read it: rules only see the profile, the photographs and the observations.

## Contradictions

Sometimes two pieces of information do not fit together. StructLens looks for a small set of such cases:

- a building declared to have one storey and also to have had storeys added;
- an engineering assessment of added storeys declared for a building declared to have none;
- an observation that refers to an added part of a building declared to have no added storeys;
- an observation of masonry that may lack confining elements in a building declared as confined masonry;
- an observation of a sign in reinforced concrete in a building whose declared material has none.

For each case it produces a short description and a question that could clear it up, for the AI agent to
put to the owner. It takes no side. It does not change the profile, does not discard the observation and
does not decide which statement is right; the rule engine keeps working with the information exactly as
it was recorded until the owner answers. An unanswered question contradicts nothing.

## Priority scale

Findings are ordered from most to least urgent. The priority of the whole screening is the most urgent
priority among its findings.

| Priority | Meaning |
| --- | --- |
| Immediate professional attention | A reported sign is compatible with an unstable condition. The screening stops and conservative safety guidance is shown. |
| High inspection priority | Something was declared or observed that a professional should review soon. |
| Further investigation required | Something was observed whose cause or importance cannot be told from a photograph. |
| Insufficient information | Something needed for the screening is missing or unusable. |
| No findings | No rule produced a finding from what was recorded. This is **not** a statement that the building is safe, and the app words it as "the rules produced no findings from what was recorded". |

"Insufficient information" is deliberately placed above "no findings": while anything required is
missing, the screening cannot end with "no findings". What is required: at least one photograph, a
photograph of every part the plan asks for, every photograph reviewed and usable, some information about
the foundation, and the two facts that say what kind of building it is, its main material and its number
of storeys.

A priority is an order for review. It is not a measure of risk and says nothing about how likely damage
or collapse is.

## Rules

Each rule reacts to one situation. Findings from observed signs always list several possible
explanations, because the same visible sign can have very different causes.

| Rule | Reacts to | Priority | What it does **not** conclude |
| --- | --- | --- | --- |
| Immediate danger | A reported sign of leaning, partial collapse or rapidly growing cracks | Immediate professional attention | That the building is about to fail, or that it is not. It cannot confirm or dismiss an emergency. |
| Unverified vertical expansion | The owner declared added storeys and no engineering assessment is confirmed | High | That the original structure is overloaded. It may have reserve capacity; this is unknown. |
| Visible deterioration | Observed damaged concrete, exposed reinforcement or corrosion | High | How deep or extensive the deterioration is, or whether the element has lost strength. |
| Open storey | An observed storey that looks much more open than those above | High | That the storey is actually more flexible (a soft storey) or weaker (a weak storey). The title describes what is seen; hidden walls or frames may provide stiffness. |
| Short column | An observed column that seems restrained over part of its height | High | That the wall really restrains the column, or that the column is inadequate. |
| Vertical discontinuity | An observed column or wall that seems not to continue to the ground | High | That the load path is interrupted. The element may continue out of view or be properly supported. |
| Unconfined masonry | Observed masonry that seems to lack confining columns and beams | High | That confinement is absent. It is often hidden under plaster. |
| Differential settlement | Observed signs compatible with uneven settlement | High | That the foundation is moving, or that movement is ongoing. The signs have other possible causes. |
| Cracking | An observed diagonal, vertical or horizontal crack | Further investigation | The cause of the crack, or whether it is structural. |
| Plan irregularity | An observed irregular plan shape or unbalanced wall layout | Further investigation | That the building will twist in an earthquake. Interior walls and joints are not visible. |
| Pounding gap | Observed little or no separation from a neighbouring building | Further investigation | The actual separation, or anything about the neighbouring building. |
| Non-structural hazard | An observed element that could fall, such as a parapet or roof tank | Further investigation | That the element is unanchored. Fixings are rarely visible. |
| Unknown foundation | No foundation information is confirmed | Insufficient information | Anything about the foundation, good or bad. |
| Incomplete profile | The main material or the number of storeys is unknown | Insufficient information | Anything. Without them the rules did not know which signs apply. The use and the location stay listed as unknowns in the report but do not trigger this rule: no rule reads them and the profile form does not ask for them. |
| Missing evidence | The screening has no photographs | Insufficient information | Anything about the visible condition of the building. |
| Evidence quality | Photographs reviewed as unclear or insufficient | Insufficient information | Anything about the part of the building shown in those photographs. |
| Unreviewed evidence | Photographs that nobody has reviewed yet | Insufficient information | Anything about what those photographs show. |
| Incomplete photo coverage | Parts of the building the inspection plan asks for that have no photograph | Insufficient information | Anything about the parts that were not photographed. |

### Rules from what the owner knows

Four rules use answers that only the owner can give, asked in an optional section of the profile. Each
answer is yes, no or "not sure". Only a "yes" produces a finding. "Not sure" produces none and is listed in
the report under what is still unknown.

| Rule | Reacts to | Priority | What it does **not** conclude |
| --- | --- | --- | --- |
| New or growing damage | The owner declares that damage appeared recently, got bigger, or followed an event such as an earthquake, heavy rain, an impact, a fire or nearby works | High | What the damage is or what caused it. It may be in finishes only, or older than it seems. |
| Removed support | The owner declares that a wall, column or support was removed, or an opening made later | High when a floor or roof is above it; further investigation when nothing is above or that is unknown | That the building was weakened. A beam or lintel may have been designed for it. |
| Site condition | The owner declares a recent excavation or lost ground next to the building, or a slope, a cut or filled ground | High for an excavation or lost ground; further investigation for a slope, cut or fill alone | That the ground is moving or the foundation affected. |
| Added load | The owner declares that something heavy was added or a floor is now used for storage | High when it is on an upper floor or the roof; further investigation when where it is was not declared; none when declared to be on the ground | That the floor is overloaded. No weight is measured or estimated. |

One more owner statement works the same way. When the owner declares that the ground floor is mostly
open (a shop, a garage, parking) and the building has more than one storey, or an unknown number, the
open ground floor rule produces a finding with the priority "further investigation required". It is a
statement, not an observation: it never creates the open-storey finding that a photograph can, which has
a higher priority and stands beside it when both exist. With a single storey nothing is above the open
floor and the rule is silent.

These findings say that they rest on what the owner remembers and that nobody observed or verified it.
They do not replace the immediate-danger rule: cracks reported as growing rapidly still stop the screening.
None of them asks the owner to look closer; the site findings say to keep away from the edge of an
excavation, a cut or a slope.

### Rules from where the building stands

Five rules use yes / no / not sure questions about the conditions the building lives in. The question
about water is asked of every building; the others are asked when the kind of land or the material the
owner declared calls for them. As above, only a "yes" produces a finding, each rests on the owner's word
alone, and all have the priority "further investigation required". No rule reads the name of a place.
[LOCATION.md](LOCATION.md) describes what is asked about the place and what is not stored.

| Rule | Asked when | Reacts to | What it does **not** conclude |
| --- | --- | --- | --- |
| Flooding or water nearby | Always | The owner declares that the site floods in heavy rain, or that the building is close to a river or a stream | That the ground or the foundation was affected. Neither can be seen from above the ground. |
| Timber in contact with the ground or decayed | The material is timber, or the land is rainforest | The owner declares timber touching the ground, or with rot or insect damage | How much of any piece is affected. Timber can be sound or hollow under the same surface. |
| Base of earthen walls wet or worn | The material is adobe, or the land is highlands while the material is unknown | The owner declares that the base of adobe or earth walls gets wet or is worn away | How much of the wall is affected, or where the water comes from. |
| Heavy roof on earthen walls | As the previous one | The owner declares that the roof over adobe or earth walls is a heavy one | How the roof rests on the walls, or whether the walls are tied together at the top. |
| Rust near the sea | The land is coast | The owner declares that the building is close to the sea and shows rust stains or rusted bars | How much steel has been lost. That cannot be judged from stains on the surface. |

An observation that rests only on unclear or insufficient photographs is **not** discarded. The finding
built on it is still produced, with the same priority, and the engine adds a limitation to it saying that
it may change once the photographs are retaken. Separately, the evidence quality rule asks for the retake.
The alternative, dropping the finding, would let a blurred photograph of exposed reinforcement end in a
quieter result than a sharp one.

### Drawings of the building

The owner can attach the building's drawings as photographs or images of each sheet, and say what kind
each one is (architectural, structural, another kind, or not sure). PDF files are not accepted yet:
showing one needs a renderer on every platform.

**What a sheet is.** A document about the building. It is kept apart from the photographs: it is not
evidence, no observation rests on it, and it does not count as a photograph of any part of the building.

**What StructLens does with it.** It keeps the sheets for the professional who reviews the building and
lists them in the report with their kind and who said so. If the owner asks, an AI model looks at a
sheet and records only what kind of sheet it appears to be, whether the image can be read, and which of
a fixed list of things it shows. That reading is labelled as AI visual analysis.

**What StructLens does not do.** It does not read sizes, dimensions, reinforcement or any other value
off a sheet, it does not judge the design, and it never compares the building with its drawings. A
building often differs from its drawings.

| Rule | Reacts to | Priority | What it does **not** conclude |
| --- | --- | --- | --- |
| Drawings not seen | The owner declares structural drawings and no structural sheet is attached; or the structural sheets attached could not be read | Insufficient information | Anything about the building or about the design. Readable sheets produce no finding and no statement that the building follows them. |

Declaring that there are no structural drawings while a sheet marked or read as structural is attached is
treated as a contradiction for the interview to ask about; neither side is taken as right.

### The plan sketch

The owner draws the plan of the home by hand on a whiteboard, as on a sheet of paper, and one rule,
`PlanSketchRule`, turns four clear cases into findings.

**Drawn freehand.** The plan is ink (`PlanDrawing`: strokes, labels, stamps for doors, windows, columns
and stairs, measure lines, and a mark on the street side). Ink alone is not a plan. A proposal of what
it shows (`PlanProposal`: an outline, walls, openings, columns) is made by a model, which first asks the
owner what it cannot see in the drawing. The app's own `tidy`, plain geometry with no AI, no longer
produces a plan: it is a first geometric reading that may be handed to the model as a hint that can be
wrong, and it answers "unreadable" when the ink has no closed outline instead of guessing one. Plans
confirmed from the tidy by earlier versions still load and still say so. A proposal is checked
(`validated()`) and shown to the owner; the rule engine reads it only after the owner confirms it
(`ConfirmedPlan`, which records who proposed it). If the drawing is changed afterwards, including a
stamp or a measure line, the confirmed plan stays as confirmed and the app can say that the drawing
changed.

**The questions about the drawing.** What the model asks and what the owner replies is kept
(`PlanInterview`): the question is the model's, the answer is the owner's word, and "I don't know" is an
answer that stays unknown. A question is one of five kinds (a count, a length in metres, yes or no, one
of a few choices, a few words), an answer that does not fit its kind is refused, and at most twelve
questions are asked for one plan. The interview travels with the confirmed plan and the report prints
it, with its sources named. The rule engine does not read it.

**Declared lengths.** A freehand plan is not drawn to scale and nothing is measured from it. The only
real lengths are the ones the owner declares: typed on a measure line, or answered for a wall. A length
must be above zero and at most 200 m, a bound that only catches slips of the finger. Declared lengths
are context: they are shown in the report and can give the picture an approximate size for display, and
no rule, finding, priority or calculation uses them. When two declared lengths put the size of the plan
more than one and a half times apart (ratio 1.5, a threshold of this app, wide on purpose because a
hand drawing is out of proportion, and unvalidated), the app says so, prefers neither, averages nothing
and gives the plan no size; the same is raised as a contradiction to ask the owner about.

**The older grid.** Earlier versions drew the plan on a grid of 12 by 12 squares (`PlanSketch`: squares,
walls on the grid lines, the size of a square, the front). That editor is gone. A plan stored that way
still loads and is still read with plain geometry (`readPlan` in `core/assessment/PlanReading.kt`); the
app shows it as it is and offers to draw it again by hand.

**One reading for both.** The rule does not look at squares or at strokes. Both kinds of plan are
reduced to the same counts and shares (`PlanMeasures`), which do not depend on how large the plan was
drawn, and the same shape gives the same findings whichever way it was drawn. A confirmed freehand
plan is read first; a grid sketch is read when nothing was confirmed. Only what a plan states is
counted: an outline is a shape, not a wall, and an opening is taken out of the wall it is in.

**What the sketch is.** A drawing from memory. It gives the outline of one storey, the typical floor, and
where the owner remembers walls.

**What it is not.** It is not a survey and it measures nothing. Sizes are rounded to whole squares. A
wall in the sketch has no thickness, material, height or openings, and a light partition counts the same
as a structural wall. Columns, beams, floors and other storeys are not in it. A side drawn without a wall
may be open or may simply not have been drawn.

**What is read from it.** Whether the squares form one piece; the bounding box and the plan area; the
parts of the bounding box that are not building (a missing corner, a bite out of a side, a courtyard),
each with its size as a share of the bounding box; the number of inward corners; the total length of
wall parallel to the front and from front to back; the shorter of those two divided by the longer; and
how far the walls of each direction sit, on average, from the middle of the drawn squares, as a share of
the plan's size in that direction; and, for each side of the outline, the share of it that has no wall.
Lengths and areas are in metres only when the owner set the size of a square.

**The four heuristics.** They are StructLens's own screening thresholds: round numbers chosen to catch
only clear cases. They are **not taken from any building code**, they have **not been validated by
structural engineers**, and they are stated here so they can be reviewed and changed. Each finding
prints the numbers it used.

| Finding | Fires when | Does **not** conclude |
| --- | --- | --- |
| Plan with inward corners | A part missing from the bounding box takes at least a quarter (0.25) of the plan in both directions | That the building twists or that the corner is damaged. How the parts are tied together is not in a drawing. |
| Far fewer walls in one direction | The direction with less wall has less than half (0.5) of the wall length of the other | That the building lacks resistance in that direction. Frames, wall material and thickness are not in the sketch. |
| Walls gathered on one side | The average position of the walls of one direction is at least a fifth (0.2) of the plan away from its middle | That the building will twist. Each wall segment counts the same, whatever it is made of. |
| A side that is mostly open | At least half (0.5) of a side of the outline has no wall: none drawn on the grid, or an opening in a confirmed plan | That the side is weak. Columns and beams that frame an opening, and wall below or above it, are not in a plan. On the grid, a side without a wall may simply not have been drawn. |

All four are "further investigation", carry the sources *owner declared* and *rule engine*, and carry the
limitation that the plan was drawn by the owner and is not a survey. A finding from a freehand plan that
a model read also carries *AI inference*, and its limitation says who read the drawing and that the owner
confirmed that reading.

**Silence is not a result.** When none of the four fires, the rule produces nothing. It never says that
a plan is regular, balanced or acceptable. A sketch with nothing drawn asks for nothing. A sketch drawn
in several separate pieces produces no finding; that, missing walls, sides without a wall and an unknown
square size are listed among the report's unknowns.

**Not done.** No wall density is computed. The reading exposes the plan area and the wall length in each
direction (`PlanReading.wallQuantities`) so such a check could be added later with values a qualified
person has verified.

Rules for a specific country or region can be added later through a regional strategy. When the location
of the building is unknown, no regional rule is applied.

### What the building looks like

A few optional colours and wall finishes (`BuildingAppearance`: walls, roof, door, window frames, and
walls per storey) let the 3D sketch resemble the real house. Each value keeps its source: picked by the
owner, or taken by a model from a named photograph, and it leaves with that photograph if the owner
deletes it. A slot nobody filled is unknown and the sketch keeps its neutral colour there. It is
cosmetic and nothing else: no rule, finding, inspection plan or report reads it, a test holds every demo
case to the same output with and without it, and a finish such as "exposed brick" names a look, not a
material or a condition. What a model sees of the structure is still reported as an observation.

The shape of the roof is kept the same way (`BuildingProfile.roofShape`: flat, sloped or unknown). Only
the owner's word sets it; it is unknown until they say, and the model then shows a translucent lid
instead of a roof. It is not derived from the material, from a photograph or from the answer about a
heavy roof on earthen walls, which is about weight and is the one a rule reads. A sloped roof is drawn
with two slopes over an outline with four corners and with one slope over any other outline; which of
the two is the model's choice, since the owner says only that the roof slopes, and it is never drawn
flat. A roof nobody gave a colour to is drawn in a neutral colour. No rule, finding, inspection plan or
report reads the shape, and a test holds every demo case to the same output for each shape.

Two more things the model draws come from the owner alone. A confirmed plan may say where stairs are
(`PlanProposal.stairs`, points inside the outline): the model draws a short flight there, laid along the
nearest wall because nothing says which way it climbs. And the owner may say that the other storeys
have the same walls as the one drawn (`BuildingProfile.storeysAlike`): only a yes makes the model
repeat the drawn storey on the others, with each outside door or wide opening left as an opening that
is not identified; a no or an unknown leaves them as translucent shells. That answer is a statement
about a look and is read by the model alone. It is not evidence that the storeys are alike, and no rule
reads it; the rule about storeys that do not line up works only from what was observed.

#### Beams, what holds the building up, and the sizes of its members

Three more things can be declared so that the model is nearer to the real building. None of them is an
input of a rule.

- **Beams.** A confirmed plan may show beams (`PlanProposal.beams`), each a straight stretch inside the
  outline. A beam says that one is there and nothing else. The model hangs it under the floor above;
  where it runs along a wall it is drawn as a band at the top of that wall. A pair of lines drawn side
  by side in a sketch can be a wall, a beam or a wall with a beam on top, and the drawing does not say
  which: the owner is asked (`PlanQuestionSubject.DOUBLE_LINES`), and "I don't know" stays unknown:
  such a pair is then read as the wall it looks like and no beam is proposed from it. The answer is an
  instruction to the model for its proposal, which the owner still reviews; the app does not check
  that the proposal followed it.
- **What holds the building up.** The owner may say, in plain words, that columns and beams hold the
  building up, that the walls themselves do, or both (`BuildingProfile.structuralSystem`). It is the
  owner's description and not an engineering classification. It is kept beside the declared material
  and neither is worked out from the other, even where one seems to imply the other: a home declared as
  confined masonry may be described by its owner as standing on columns and beams, and both statements
  are kept as they were made. The rules that depend on whether the walls carry the building read the
  declared material, as before, and do not read this answer.
- **Typical sizes.** After the model's proposal and before the owner reviews it, the app itself asks,
  with fixed words, the usual size of the columns, of the beams and of the walls, only for the kinds
  the plan shows and the details do not already hold a size for
  (`BuildingProfile.memberSizes`): two whole numbers of centimetres for a section, one for the
  thickness of a wall. One value stands for every member of its kind. Each is unknown until the owner
  gives it, "I don't know" leaves it unknown, and no default is ever shown as the owner's. A size given
  later that differs from one already in the details does not replace it: the difference is raised as
  a contradiction to ask about. The model draws a member at its declared size and at a schematic
  proportion otherwise, and its description says which, so the legend can tell them apart. A declared
  size is true to the plan only when the plan itself has a declared size.

**No size is judged.** StructLens does not compare a declared size with a minimum, a maximum or any
requirement of a building code, does not derive a capacity, a stiffness, a wall density or an adequacy
statement from it, and does not use it in any finding or priority. The accepted ranges below exist only
to catch a slip of the finger, such as metres typed for centimetres; a size inside a range is not
thereby adequate, and the ranges are not taken from any standard. A test holds every demo case to the
same findings, priority, contradictions, inspection plan and report with and without beams, with every
structural system and with sizes from one end of the ranges to the other. The report prints the sizes
as declared, under a note that says none was compared with a requirement.

A question about the drawing can settle four facts of the profile when the model marks it as doing so:
the number of storeys, the shape of the roof, whether the storeys are alike and what holds the building
up (`PlanQuestionSubject`). The reply is typed, never read out of free words, and it fills only what the
profile does not know yet. A reply that says something else than what was already declared is not
written: the earlier declaration stays, and the difference is raised as a contradiction to ask about.

### Constants that are StructLens's own

Every number below was chosen for this app. None comes from a building code or a published method, and
none has been validated by a structural engineer or against real buildings. They are listed so that they
can be reviewed and changed; each is a named constant in the code.

| Constant | Value | What it decides | Reaches a finding? |
| --- | --- | --- | --- |
| Inward corner | A missing part takes at least 0.25 of the plan in both directions | The "plan with inward corners" finding | Yes |
| Wall balance | The direction with less wall has less than 0.5 of the other's wall length | The "far fewer walls in one direction" finding | Yes |
| Wall offset | Walls sit, on average, at least 0.2 of the plan's size from its middle | The "walls gathered on one side" finding | Yes |
| Open side | At least 0.5 of a side of the outline has no wall | The "side that is mostly open" finding | Yes |
| Agreement of declared lengths | Two declared lengths put the plan's size more than 1.5 times apart | Whether the plan is given a size, and the contradiction that asks about it | No: it raises a question, never a finding |
| Longest declared length | 200 m | Which typed lengths are accepted | No |
| Questions about a drawing | At most 12 in all, 4 at a time, in 3 rounds | How much a model may ask before it must propose | No |
| Tying a question to a wall | Both ends within 0.08 of the drawing | Which wall an answered length is declared for | No |
| Accepted side of a column or beam section | 5 cm to 200 cm, whole centimetres | Which typed sizes are accepted; it only catches slips | No |
| Accepted wall thickness | 5 cm to 150 cm, whole centimetres | Which typed thicknesses are accepted; it only catches slips | No |
| Sizes the model can draw | A side between 0.08 and 1.2, a wall between 0.08 and 0.8 thick, in the model's units | A declared size outside them is drawn at the nearest one the model can draw | No |
| Size at which a plan is drawn in metres | The longer side between 3 m and 60 m | Whether the model uses the declared size or stays schematic | No |
| The geometric first reading (`tidy`) | A set of tolerances as shares of the drawing, such as 0.03 to simplify a stroke and 0.07 to merge its ends | The outline handed to the model as a guess that may be wrong | No |
| The model's proportions | Storey height, the rise of a roof, the run of a flight of stairs, and the thickness of walls, columns and beams when the owner declared none | How the model looks; none is declared by the owner and none is to scale | No |

Only the first four reach a finding, and each of those findings is "further investigation", prints the
numbers it used and says what it does not conclude.

## Safety behaviour

- **Possible immediate danger.** If any observation reports leaning, partial collapse or rapidly growing
  cracks, the screening is interrupted. The finding advises staying in or moving to a safe place without
  taking risks, not re-entering the building, and contacting local emergency services or a qualified
  structural engineer. The inspection plan is suspended, so the owner is not asked to take more
  photographs.
- **Photographs only from safe places.** Every photograph request says to take it from a safe, accessible
  place. StructLens never asks the owner to climb, to open up finishes or to approach damaged elements.
- **Photographs that do not show a home.** When the review finds that a photograph shows something else
  (a bridge, a landscape, a drawing), it is not described and it does not count as a photograph of its
  subject: the plan asks for that subject again as not photographed, not as a retake.
- **Low-quality evidence.** Unclear or insufficient photographs lead to a request to retake them, and
  they never count as covering their part of the building. A sign reported from such a photograph is
  kept as a finding, marked as resting on weak evidence; it is not treated as confirmed and not dropped.
- **Synthetic demo data.** The built-in demo cases are flagged as synthetic in their data and their
  titles, in both languages, and their reports say so. None describes a real building or a live AI
  analysis, their photographs are drawings, and none can be exported or imported. No demo case stages an
  emergency.

## The building game

StructLens also holds a game, beside the screening and apart from it. In it the player gives a made-up
building its structure, a test loads it, and it stands or falls. It exists to teach, by playing, a few
ideas about how a building is given its structure: where columns and beams go, why a building pushed
sideways needs bracing or walls, why an open ground floor is where trouble starts.

**A game with simplified physics. It says nothing about a real building.** That sentence is on every
screen of the game, and it is meant literally:

- **Only made-up buildings.** The game tests the buildings of its own levels and what a player builds
  freely on an empty grid. It never tests the home being assessed. The code of the game (`core/game`)
  does not know what an assessment, a confirmed plan or a profile is, the rule engine does not know
  the game exists, and a test checks both on the source files. A player's progress is kept in a file
  of its own.
- **Every number is a game value.** The stiffness, the strength, the weight, the people, the wind, the
  shaking and the price of everything in the game are in game units and were chosen so that each level
  shows its idea. None is a property of a real material, none is taken from a building code, and none
  was checked by an engineer. They are named constants in `PartType`, `SlabType` and `BuildingLevels`.
- **Passing a level proves nothing about a design.** Three stars mean that a made-up frame held a
  made-up load in a simplified calculation. It is not a check of any real structure, and the game
  never says a building is safe.

**What is real in it is the method.** Every level is tested as plane frames, one for each line of its
plan (see "Whole buildings" below); the elevation levels of the first version, kept in the code as the
check of that engine, were one frame seen from the front. The test solves a frame with the direct stiffness method of a first course in structural analysis: three unknowns at each
joint, a stiffness matrix put together from the members, one linear solve for each load. Columns and
beams are joined rigidly and bend; a brace is a pinned bar; a wall is two crossed pinned struts in its
bay, a simple stand-in for a panel and nothing finer. The solver is tested against cases whose answers
are in every textbook: a cantilever with a load at its tip, a beam on two supports and one held at both
ends under a spread load, a portal frame pushed sideways, a truss braced by a diagonal, and frames
that cannot stand, which are refused instead of solved.

**What is simplified, and how far:**

| In the game | What a real analysis would add |
| --- | --- |
| Linear and elastic: a part is as stiff under a large load as under a small one, and breaks all at once | Yielding, cracking and the gradual loss of stiffness before failure |
| Small movements, first order | The extra bending when weight moves sideways with the building |
| A test is up to four phases: the dead load, the people, the wind, the shaking. The dead load and the people stay to the end; the wind drops before the ground shakes, so the two sideways loads are tested one after the other and never together, and the people are in during the shaking. Each is a game value; nothing is multiplied by a load factor or combined as a standard would | Load factors, combinations and the chance of each load, as a code of practice sets them |
| The wind is a steady push from the left, at each floor, for the height of the side that floor gathers. It blows across the picture, so what is built in the picture does not catch more of it | Pressure that varies with height, gusts, the shape of the building, suction on the far side, wind from any direction |
| The shaking is a sideways push that grows step by step, one way and then the other, as a share of the weight present (furniture and people) | A building's own way of swinging, and everything that depends on time |
| A part breaks when the force along it and its bending together, the force across it, or Euler buckling over its length between joints passes its strength; the hardest-worked part is removed and the frame is solved again | How real members and their joints fail, redistribute and fall |
| A structure whose joints would move more than a cell is taken to be falling, and nothing more is calculated | The fall itself. What the screen shows falling is an animation, not a calculation |
| In the elevation levels, one flat frame seen from the front; in the whole-building levels, one flat frame for each line of the plan (see below) | A model of the whole building in three dimensions, in which a building whose walls are not balanced in plan twists. The game does not simulate twisting: the whole-building levels only warn of it |

How braces and walls work is the part of this most likely to be argued with, so it is kept in one
place: the file `WallsAndBraces.kt` and the two rows `BRACE` and `WALL` of `PartType`. A brace is one
pinned bar and a wall is the two diagonals of its bay; each works the same pulled or pushed, a brace
buckles by Euler's formula and a wall's bars do not, and how stiff they are next to the frame is a game
value.

**How the elevation levels were checked.** These are the twelve levels of the first version, seen from
the front, kept in the code and off the map. Nobody play-tests the levels, so the tests play them. For every level
they build the plain frame a first player builds (a light column on every foundation, a light beam
under every floor), every build one move away from it (one brace, one wall, one part made heavier) and
the frame made of the heaviest parts everywhere, and they hold each level to this: the plain frame is
lost, and still lost with 15% less wind and shaking; where the lesson is about arrangement, neither the heaviest
frame nor a single heavier part wins it; a stored first answer passes, still passes with 3% more
shaking; a stored build takes three stars, at a higher price than a first answer from the fourth level
on (the first three give three stars for the one move they teach); and in every stored answer each wall
stands on foundations or on a wall below it. This
says the levels behave as designed inside the game's model. It does not say they are fun, or that a
person finds them fair; that has not been tried.

### Whole buildings: plan, elevation and 3D

Every level of the campaign is a whole building drawn on a grid in plan with storeys: lines along X and
along Y, columns where two lines cross, beams, walls and braces on one line, slabs over the bay between
four lines. The plan, each elevation and the 3D view are drawings of that one model, and a part has the
same id in all of them. Lines are labelled as on a structural drawing: letters for the lines along Y (A,
B, C), numbers for the lines along X (1, 2, 3).

There is no three-dimensional solver. The building is tested with the same plane-frame solver, by three
simplifications, all in one file (`BuildingSimulation.kt`) and all stated here:

1. **Each line of the plan is a flat frame, solved on its own.** A column stands on two lines, so it is
   in two frames: it bends in each from that frame's loads, the push along it is the sum of the two, and
   its use adds the two bendings. Each frame shortens it only by the push that frame gives it, so a node
   drops by the sum of the two; each frame sees only its own share of that drop, a small effect on the
   beams that is left out.
2. **A slab is a weight and a floor, not a plate.** It is not analysed and has no strength of its own in
   the game. Its weight (its own, the furniture and the people) goes to the beams at its edges: a bay at
   least twice as long one way as the other spans the short way, half to each long side; any other bay
   is shared by the 45° lines from its corners, a trapezoid to each long side and a triangle to each
   short one. Each beam carries its share spread evenly along it: the total is right, the shape along
   the beam is simplified. Which way a slab spans is decided by its bay, never chosen. If a beam that
   carries a slab breaks, that floor falls.
3. **Each floor with a slab moves sideways as one piece, and does not turn.** The sideways push at a
   floor is shared among the frames along it by how stiff each is: every frame is pushed by one unit at
   each floor in turn, which gives its stiffness at its floors, and the floors are then moved so that the
   frames together balance the push. That is exact for a floor that moves as one piece without turning,
   and nothing more. The push of each frame reaches it at the first joint of that floor on its line.

The wind and the shaking come along X and along Y, one direction at a time: the furniture, then the
people, then the wind along each direction in turn, each dropping before the next, then the ground
shaking along each direction in turn. Never two sideways loads at once. The wind at a floor is the
height it gathers (as in the elevation levels) times the width of the face it meets; a building one line
deep counts as one cell deep, so that it still meets some wind. That is a game rule.

**The twist warning.** A building whose stiff parts stand off the middle of its weight would twist as
well as sway. The game cannot show that, and does not pretend to: for each storey and direction it
compares where the frames take the push (each frame's share of that storey's push, by its place across
the plan) with where the push comes from (the middle of the weight for the shaking, the middle of the
face for the wind). When the two are further apart than a tenth of the plan's depth, the test carries a
note, said in words as "a real building would twist as well as sway. This game does not simulate
twisting, so the test does not count it." The note is computed once, on the intact building, and never
changes how a test ends or its stars.

**How the whole-building engine is checked.** A frame of a building and the same frame built as an
elevation level give the same use of every part, the same sway and the same drop at every step, to
nine decimal places, under the weight, the people and the wind. Under the shaking they agree to within
1%: the building pushes a floor at its first joint, the elevation level where the weight is, so the beam
is squeezed differently. Other tests check, by hand-worked numbers, how a slab is shared out, that a
corner column under two frames shortens under the weight of both, that a push along X leaves every
frame along Y still, that a floor moves the same on every frame, that a stiffer frame takes more, and
that a lopsided building gets the warning and a balanced one does not.

**The campaign.** Nineteen levels, in four chapters. The first five are one bay deep, so a first
player meets the plan, the frames and the 3D view with almost nothing in them, and the push comes from
one direction at a time until the last chapter, but for the narrow tower. Eleven keep the id and the client of the elevation level
that taught the same idea, so stars earned there carry over: a long room whose slab rests on its long
sides, floors on floors, the wind, stiffness, an open ground storey under stiff walls, a heavy tank on the
roof, a tall first storey, the first wall, walls down to the ground, and walls with a frame. The tank is
a heavy load on the slab of one bay of the top floor: a weight on a slab, carried by its beams and shaken
with it, not a point load on a joint. The elevation level "The short column" has no building version: its
lesson needs a foundation higher on one side, the building model puts every foundation on level ground,
and a stepped site would be a new kind of foundation that would need a check of its own. Eight levels
were made for the building model: two rooms that share a line; long rooms and row houses, whose bays are
twice as deep as they are wide, so their slabs span one way and the beams across the front carry none of
them; a big room too wide for the thin slab, where only the thick one reaches and its weight must be
carried; a long shed with the wind on its long face, whose frames across it are too deep for a brace; a
narrow tower in the wind from both sides; a tower in the wind from two sides; and a corner shop. The last
level, four storeys shaken both ways, needs walls in each direction and stronger columns at the bottom,
and the heaviest frame costs more than its budget. A tutorial on a one-bay training building and a free
building site, with no stars, come with them.

| # | Id | Title | Plan, storeys | Pushed by | Lesson | Won by one move? |
| ---: | --- | --- | --- | --- | --- | --- |
| 1 | `first-beam` | A long room | 1 × 1 bay, 3 × 6; 1 | Weight | The slab spans its short way, onto the beams of its long sides | No |
| 2 | `two-storeys` | Floors on floors | 1 × 1 bay; 3 | Weight | The columns below carry every floor | No |
| 3 | `two-rooms` | Two rooms | 2 × 1 bays; 1 | Weight | The line between two rooms carries both | Yes: a heavier part on line B |
| 4 | `long-rooms` | Long rooms | 3 × 1 bays, each 3 × 6; 1 | Weight | Slabs span one way: the long beams carry them, the front and back beams nothing | No |
| 5 | `big-room` | A big room | 2 × 1 bays, 3 × 5 and 5 × 5; 1 | Weight | Only the thick slab reaches the big room, and its weight needs strength around it | No |
| 6 | `first-shake` | The wind | 1 × 1 bay; 1 | Wind along X | A brace in each frame along the wind | No |
| 7 | `too-much-sway` | Too much sway | 2 × 1 bays; 2 | Wind along X, sway limit | Strong is not stiff | No |
| 8 | `long-shed` | A long shed | 4 × 1 bays, each 3 × 6; 1 | Wind along Y | Frames too deep for a brace resist by their own strength, the end ones too | No |
| 9 | `soft-storey` | The open ground storey | 2 × 1 bays; 3, walls given above | Shaking along X | The open storey takes the movement | Yes: a brace in the ground storey |
| 10 | `heavy-top` | A tank on the roof | 2 × 1 bays; 2, a tank on one bay | Shaking along X | A heavy top pushes hard, all the way down | No |
| 11 | `tall-first-storey` | A tall ground storey | 2 × 1 bays; 2, the first 4 high | Shaking along X | The tall storey moves most | No |
| 12 | `narrow-tower` | A narrow tower | 1 × 1 bay; 4 | Wind along X and Y, sway limit | A narrow tower bends as a whole: braces in every storey, strong columns at its foot | No |
| 13 | `first-wall` | The first wall | 2 × 1 bays; 2 | Shaking along X | A wall is far stiffer than the frame | Yes: a wall |
| 14 | `walls-to-the-ground` | Walls down to the ground | 3 × 1 bays; 2 | Shaking along X | A wall works when it reaches the ground | Yes: a wall in the ground storey |
| 15 | `walls-and-frame` | Walls and frame together | 3 × 1 bays; 3, a tank on the open middle | Shaking along X | Walls take the push, the frame the weight | No |
| 16 | `wind-from-two-sides` | Wind from two sides | 1 × 1 bay; 3 | Wind along X and Y, sway limit | Each direction needs its own walls | No |
| 17 | `corner-shop` | Corner shop | 2 × 1 bays; 2, open front | Shaking along X and Y | Walls off the middle: a real building would twist (a warning only) | No |
| 18 | `row-houses` | Row houses | 4 × 1 bays, each 2 × 4; 2, the whole front open below | Shaking along X and Y | Walls at both ends for Y, at the two ends of the back for X | No |
| 19 | `four-storeys` | Four storeys | 2 × 1 bays; 4, a gate kept open | Shaking along X and Y, few coins | Strength at the bottom and in what reaches the ground, each way | No |

Bays are 3 cells on a side in most levels; the first level's room and the long rooms and the shed are 3
by 6, the row houses 2 by 4, the tutorial's 6 by 3, the big room 5 by 5 beside one of 3 by 5, and the
two rooms, the windy tower and the corner shop have bays of 4. A bay at least twice as deep as it is
wide is spanned one way; the thin slab reaches 4 cells and the thick one 6.

**How the levels are checked.** A smaller search than the elevation levels' one plays them: from the
plain light frame, every build one move away (one part made heavier, one wall or one brace either way in
any bay of any line and storey) must lose, except in the four levels whose lesson is one move, where
only that move may win: a heavier part on the middle line of "Two rooms", a brace in the ground storey
of "The open ground storey", a wall in "The first wall", and a wall in the ground storey of "Walls down
to the ground". The frame of the heaviest parts everywhere must not win any level: where it would
stand, it costs more than the budget. Each level is also held to a list of tempting half-answers that
must fail (for example, in the long room, heavy beams on the short sides; in the tank level, braces
under the tank only; in the tall first storey, heavy ground columns without braces, and braces upstairs
only; in walls down to the ground, walls above the shop fronts only; in walls and frame, walls without
a frame strong enough for the tank, and that frame without walls; in the windy tower, walls along one
direction only; in the corner shop, walls at the sides only; in the long rooms, heavy beams across the
front and the back; in the big room, thick slabs everywhere; in the long shed, braces along its long
faces and strong frames in the middle only; in the narrow tower, braces on light columns; in the row
houses, walls at the ends only, or at the back only) and to one fair answer that must stand
with every part below 90% of its strength and the sway below 90% of the limit, and earn three stars.
The tutorial is walked as a screen would walk it: each step's parts can be built in turn, the first
test falls at the beams the next step makes heavier, and the second test stands. A cheap answer two or
more moves away could exist; the search does not go that far. None of these levels has been played by a person.

**The story around the levels.** The player is a young engineer at an invented firm, and each level
is a commission from an invented client with one demand, which is the level's lesson. The story is
words only: it changes nothing in a level, and a test holds every client's demand to what the level
really is (a client who wants the ground floor open has a level that keeps it open). The player's
name is kept on the device for the story's words and is never part of what is sent to an AI
provider; a test checks the coach's request for it. The story says nothing about real buildings or
about whether a home is safe, and another test looks for such words in it.

The verdict of a test is data: which part broke first, how, at which step, and how it ended. The plain
sentences that tell it, in English and Spanish, are built from that data alone; an AI coach, where one
is set up, may explain a test and suggest a change, but its suggestion is an ordinary change checked by
the same rules as the player's, and it invents neither levels nor results. What it says is held against
the test's record: it may name only parts of this structure, call broken only what broke, and state no
number and nothing about a real building. It applies no change and tests nothing; the player makes the
change, or not, and the next test decides. The checks make a hint be about this test; they do not make
it good advice. No live coaching call has been made. See "The coach of the building game" in
[AI_AGENT.md](AI_AGENT.md).

## Limitations

- Photographs show surfaces only. Reinforcement, material strength, foundations and soil cannot be seen.
- Crack width, depth and activity cannot be measured from a photograph.
- The absence of a finding does not mean the absence of a problem. Only what was photographed and declared
  can be screened.
- Owner answers are not verified.
- AI observations can be wrong: a model can miss a sign that is present or report one that is not.
- The plan is the owner's drawing from memory, read by a model and confirmed by the owner. Its four
  heuristics use thresholds chosen by StructLens, not validated and not from a building code; see
  "Constants that are StructLens's own".
- The rule set is small and generic. It does not cover every structural system, material or hazard, and it
  does not implement any building code or standard.

## References

Some findings point to published documents as background reading: FEMA P-154 and FEMA E-74 (Federal
Emergency Management Agency), ISO 13822 (International Organization for Standardization) and ASCE/SEI 41
(American Society of Civil Engineers). They are identified by title and publisher only. StructLens does
not quote them, does not cite their clauses and does not apply their procedures.
