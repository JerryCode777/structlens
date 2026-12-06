# The AI agent

How StructLens uses an AI model, what the model is able to do, and what it is not. Everything
described here lives in `shared/src/commonMain` under `core/agent`, except the small platform pieces
named below.

## Principle

The model proposes; Kotlin decides. A model never edits an assessment. It can only ask for one of
six tools to be run, and every request is validated against the domain before anything changes.
Findings and priorities are produced only by the rule engine in `core/assessment`.

```
photo / owner answer ──► InspectionAssistant ──► VisionAgent (model) ──► proposed tool calls
                               ▲                                               │
                               └── outcomes ◄── InspectionToolbox (validation) ◄┘
                                                        │ accepted calls only
                                                        ▼
                                              BuildingAssessment ──► rule engine ──► findings
```

## Guarantees at a glance

Each guarantee is enforced in shared Kotlin and proved by tests in
`shared/src/commonTest/kotlin/.../core/agent/`. Run them with `./gradlew :shared:jvmTest`.

| Guarantee | Proved by |
| --- | --- |
| A model cannot set a priority, write a finding or declare the building safe: no tool does it, and any field or wording that tries is refused | `InspectionToolboxTest` |
| Invalid calls change nothing: unknown tools, extra fields, unknown enum values, out-of-range numbers, unknown photos | `InspectionToolboxTest` |
| A photo turn can only describe the photo being analysed; profile answers are accepted only right after the owner answered | `InspectionToolboxTest` |
| Nothing is sent to the provider without the owner's consent for that photo; without it the photo is not even read | `ConsentTest` |
| Text inside a photo, in a tool result or in an owner message cannot make the model change what it should not | `UntrustedInputTest` |
| Turns that can change the assessment never see findings or priorities | `InspectionToolboxTest` (status test) |
| Explaining a finding is read-only, receives no priority and has no tools | `FindingExplanationTest` |
| The provider key never appears in a request body, a failure message or a settings text | `openrouter/OpenRouterAgentTest` |
| The contest demo access is on while nothing is stored, turning it off is kept, it goes to the Worker with no `Authorization` header and the default model, an own key always wins over it, and its "closed" and "too many requests" answers are told apart | `openrouter/OpenRouterAgentTest`, `settings/AgentSettingsRepositoryTest` |
| A failing or runaway model leaves a valid assessment and the turn is cut off | `InspectionAssistantTest` |
| History answers (new damage, removed supports, the site, added loads) are recorded only from what the owner just said; a follow-up or a note needs a "yes" to its main question; a note cannot carry a verdict or something that looks like a key | `HistoryAnswersTest` |
| A place in a photo is stored only when it is a valid point or box inside the image, only for the photo being analysed, and always in the frame the owner sees; pointing creates no observation and no finding by itself | `PhotoLocationTest`, `PhotoFrameTest`, `FramedPhotoTest` (JVM) |
| A model can only propose a plan from the owner's drawing as shapes in closed lists: no measurement, area, remark or judgement fits anywhere, an invalid plan is refused whole, nothing is stored by the turn, and only the owner's confirmation makes it the plan the engine reads | `PlanInterpretationTest`, `features/plan/freehand/PlanInterpreterTest` |
| A sheet of drawings can only be described with values from closed lists: no value read off the sheet, no remark and no opinion on the design can be stored, and the model's own words are dropped | `DrawingReadingTest` |
| A photo that does not show a home is not described: it gets a reason from a closed list, no observations, and does not count as a photograph of its subject | `OutOfScopePhotoTest` |

## The port

`VisionAgent` is the provider-agnostic interface. One call is one model step.

| Member | Meaning |
| --- | --- |
| `analysePhoto(PhotoAnalysisRequest): AgentReply` | Look at one photo |
| `continueInterview(InterviewRequest): AgentReply` | Continue the conversation with the owner |
| `explainFinding(FindingExplanationRequest): AgentReply` | Explain one finding in plain words; no tools |
| `isSynthetic` | True for scripted agents; their output must be labelled as demo output |

An `AgentReply` is either a `Proposal` (tool calls and an optional message for the owner) or a
`Failure` with a typed `AgentFailure`. Requests carry the tool definitions and the earlier steps of
the same turn, so an implementation is stateless.

Implementations:

- `OpenRouterAgent` — the live agent, see "Provider" below.
- `ScriptedVisionAgent` — replays prepared replies. Used by tests and the offline demo. Its
  proposals go through the same validation as a real model's.

`InspectionAssistant` runs a turn: it asks the agent, passes each proposed call to the toolbox,
feeds the outcomes back, and repeats until the model stops calling tools. A turn is cut off after
6 model steps; within a turn, calls beyond the 24th are rejected with `LIMIT_REACHED`. It returns an `AgentTurn` with the new assessment, the message, the
photo requests, every tool outcome and how the turn ended. If the provider fails midway, calls
accepted before the failure are kept, and the assessment is always valid.

Callers save a turn's result through `AssessmentStore.update(id) { ... }`, which applies it to the
latest stored state and saves nothing if the assessment was deleted meanwhile, so a turn that
finishes late never brings a deleted assessment back.

Interview turns are recorded in `BuildingAssessment.interview`: the owner's answer is stored on the
question it answers, with the profile fields and observations it changed, and the assistant's next
question is appended.

## Explaining a finding

`InspectionAssistant.explainFinding(assessment, finding, ownerQuestion, ownerAgreedToShare,
replyLanguage)` is a separate, read-only turn behind the "Ask about this finding" action.

- The model is shown that one finding's title, technical basis, hypotheses, missing information,
  limitations and recommended verification, as one JSON value marked as data. The priority is not
  sent, so there is nothing to restate, soften or change.
- No tools are offered. If a model proposes a call anyway, it is answered with
  `NOT_ALLOWED_IN_THIS_TURN` without reaching the toolbox, and the assessment is unchanged.
- The explanation goes through the same verdict check as every other message.
- The model is told to keep the finding's own degree of certainty ("possible" stays "possible").
  This is an instruction only; code does not check it.
- Consent works as in the interview.
- The owner's question and the explanation are logged as an `InterviewEntry` with `findingId` set.
  Those entries are never replayed into the interview.

Photo and interview turns, which can change the assessment, still never see findings. That keeps
the rule engine's output from feeding back into its own input.

## The tool set

`InspectionToolbox` is the only implementation of `AgentToolbox`. The schemas sent to the model are
generated from the domain enums (`ToolSchemas`), so they cannot drift from what is accepted.

| Tool | Effect when accepted |
| --- | --- |
| `register_observation` | Adds a `StructuralObservation`, optionally with where in the photo it is (see "Where in the photo"). Source is `AI_VISUAL_ANALYSIS` in a photo turn and `AI_INFERENCE` in an interview turn; the model cannot choose it |
| `set_evidence_quality` | Sets the quality of the photo being analysed to `SUFFICIENT`, `UNCLEAR` or `INSUFFICIENT` |
| `report_photo_out_of_scope` | Closes the photo being analysed because it does not show a home; see "Photos that are not of a home" |
| `propose_plan_from_drawing` | Offered only while the model reads the plan the owner drew freehand: proposes an outline, walls, openings and columns as numbers and listed kinds, or says the drawing is unreadable; stores nothing; see "The freehand plan" |
| `describe_drawing_sheet` | Offered only while the model looks at a sheet of the building's drawings: records what kind of sheet it appears to be, whether it can be read and which listed things it shows; see "Drawings" |
| `update_profile_answer` | Records one answer the owner has just given: a profile answer, one of the history answers (see "What only the owner knows"), or the kind of land and a context answer (see "Where the building stands"); `UNKNOWN` clears it |
| `request_additional_photo` | Returns an `AdditionalPhotoRequest` to the caller; stores nothing |
| `get_inspection_status` | Returns recorded profile answers, what is unknown about the place and the context questions that apply, photos, observations, contradictions with a suggested question, and the photos still needed |

There is deliberately no tool that writes a finding or a priority, and none that removes or edits an
observation. `get_inspection_status` never returns findings, priorities or file locations.
The tool set is available in photo and interview turns only.

### Rejection rules

A rejected call changes nothing and is answered with a `ToolOutcome.Rejected` carrying one of these
reasons. Each rule has a test in `InspectionToolboxTest`.

| Reason | When |
| --- | --- |
| `UNKNOWN_TOOL` | The tool name is not one of the six |
| `UNKNOWN_ARGUMENT` | The call has a field the schema does not declare |
| `VERDICT_NOT_ALLOWED` | An undeclared field whose name contains priority, safe, risk, finding, verdict, score, collapse or capacity; or free text that reads as a safety verdict or a priority |
| `MISSING_ARGUMENT` | A required field is absent, null or blank |
| `INVALID_VALUE` | A value is not in its enum, has the wrong JSON type, is not a whole number, is not a place name by `BuildingProfile.isPlaceName`, or tries to set a photo back to `NOT_REVIEWED` |
| `OUT_OF_RANGE` | Storeys or age outside `BuildingProfile.STOREYS_RANGE` / `AGE_YEARS_RANGE`; text longer than its limit (400 characters for a description, 300 for a reason) |
| `UNKNOWN_EVIDENCE` | A photo id that is not in the assessment |
| `DUPLICATE` | The same indicator and element on the same photos is already registered; for a sign reported without a photo, only when the description is also the same. Also a second out-of-scope report for the same photo |
| `NOT_ALLOWED_IN_THIS_TURN` | See "Turn scope" below |
| `SUSPENDED_FOR_SAFETY` | `request_additional_photo` after a sign of possible immediate danger was reported (`inspectionPlanFor(...).isSuspendedForSafety`) |
| `LIMIT_REACHED` | More than 8 observations resting on the same photos, more than 30 observations without a photo in one assessment, or more than 24 tool calls in a turn |

### Turn scope

What a call may touch depends on what the turn is about:

- **Photo turn.** Observations, quality and an out-of-scope report apply only to the photo being
  analysed. Profile answers are refused: nothing read from a photo can change what the owner declared.
- **Interview turn with an owner answer.** Profile answers and observations are accepted. Evidence
  quality and out-of-scope reports are refused, because the model is not looking at a photo.
- **Interview turn without an owner answer** (the assistant opens or asks again). Profile answers
  and observations are refused: there is nothing from the owner to base them on.

### Photos that are not of a home

StructLens screens homes. Without a way to say "this is not a home", a model shown a bridge would
have only tools that describe a building's elements, and would be pushed to describe the bridge
with them. `report_photo_out_of_scope` is that way. It takes one field, `reason`, from the closed
list `PhotoScopeIssue`; there is no free text.

| Reason | Meaning |
| --- | --- |
| `NOT_A_BUILDING` | A bridge, a road, a tower, a vehicle or anything else that is not a building |
| `NOT_A_RESIDENTIAL_BUILDING` | A building that is clearly not a home, such as a factory or a stadium |
| `NO_STRUCTURE_VISIBLE` | No construction in the picture: a person, a landscape, a document |
| `NOT_A_REAL_STRUCTURE` | A drawing, a render, a scale model or a screenshot |

When the call is accepted:

- The photo's `Evidence.scopeIssue` is set to the reason and its quality to `INSUFFICIENT`. An
  insufficient photo does not count as coverage, so `inspectionPlanFor` still asks for that
  subject, and the result cannot look better than before.
- A photo is either described or out of scope, never both. Once a photo is reported,
  `register_observation` and `set_evidence_quality` for it are refused with
  `NOT_ALLOWED_IN_THIS_TURN`; if observations already rest on the photo, the report is refused the
  same way. An observation in a later interview turn cannot cite the photo either.
- `InspectionAssistant.analysePhoto` returns `AgentTurn.photoOutOfScope` with the reason. The
  turn's message is the fixed `InspectionAssistant.OUT_OF_SCOPE_MESSAGE`; whatever the model wrote
  about the photo is dropped. The UI shows its own translated text for the reason.
- `get_inspection_status` lists the photo with `out_of_scope`, so the interview does not ask
  about it.

Analysing the same photo again starts afresh: the earlier mark is cleared for the new turn and kept
only if that turn changes nothing (for example when the provider cannot be reached).

`ScriptedVisionAgent.reportingOutOfScope(reason)` is the scripted counterpart, for tests and for
the offline path.

Assessment files written before this field existed load unchanged (`scopeIssue` defaults to null).

### Where in the photo

In a photo turn `register_observation` takes an optional `location`: a point `{x, y}` or a box
`{left, top, right, bottom}`. It is stored on the observation as an `ObservationLocation`
(`evidenceId` + `PhotoRegion`), because an observation can rest on several photos and the place
belongs to the pair. A missing location is valid and expected; nothing fills it in.

**Convention** (`PhotoRegion` KDoc): fractions of the image from 0 to 1, origin at the top-left
corner, x to the right, y downwards, in the frame of the photo upright, as the owner sees it.
Fractions do not depend on the size the image was scaled to.

Validation, each with a test:

- every value is a JSON number from 0 to 1 (`OUT_OF_RANGE` otherwise); strings are not converted;
- the object is exactly `x, y` or exactly `left, top, right, bottom` (`INVALID_VALUE`); any other
  field is `UNKNOWN_ARGUMENT`, so a place cannot carry a label or a remark;
- a box must be at least 0.01 wide and high, with right > left and bottom > top (`INVALID_VALUE`);
- only in a photo turn, and only for the photo being analysed (`NOT_ALLOWED_IN_THIS_TURN` in an
  interview);
- one place per observation and photo. With at most 8 observations per photo, a photo has at most
  8 places.

**The same frame for the model and the screen.** Platforms disagree on whether scaling a photo
applies its orientation tag (Android does, the JVM does not), so the frame is tracked instead of
assumed:

- `ScalerOrientation` measures once what this platform's scaler does, by scaling a tiny tagged
  image and looking at the shape that comes back.
- `AgentPhotoLoader` sends the photo without an orientation tag, so a provider cannot turn it
  again, and sets `AgentPhoto.orientation` to what the sent image would still need to be upright.
- The toolbox moves what the model pointed at into the upright frame (`PhotoRegion.toUpright`)
  before storing it.
- A screen that draws over a preview from `ThumbnailLoader.loadFramed` moves the stored region
  with `fromUpright(framed.orientation)` and places it with `PhotoRegion.placedIn(...)`, which
  accounts for the bars around an image shown whole.

**Looking again.** Analysing a photo again clears the places recorded for that photo. Registering
a sign that is already recorded from it is normally `DUPLICATE`; when the call carries a new
location it is accepted and only moves the place. The observation, its id and its text stay.

**No labels for sound-looking elements.** Marking columns, beams or walls the model merely
recognises was considered and left out: a pin on a column with nothing attached reads as "this
was checked and is fine", which the app must never suggest.

The demo case carries places that match its drawn illustrations, so pins can be shown without a key.

### The freehand plan

The owner draws the plan of the home by hand on a whiteboard (`features/plan/freehand`). The ink is
stored as `BuildingAssessment.planDrawing` and says nothing to the rule engine by itself. What it
shows is a `PlanProposal`, and it reaches the engine only as `BuildingAssessment.confirmedPlan`,
after the owner looked at it and confirmed it.

Only a model reads a drawing, in a turn of its own (`InspectionAssistant.interpretPlan`). It receives
the strokes as numbers in the drawing's normalised box (`PlanDrawing.briefForModel`: 0 to 1 over the
drawing, the coordinates it must answer in), the owner's stamps (door, window, column, stairs) and
measure lines with the metres the owner typed on them, and, where the picture can be made, a PNG of
the ink. The owner's words on the drawing and the street mark travel as data. The app's own geometry
(`tidy` in `core/assessment`) no longer proposes a plan: its outline is sent along as `outline_guess`,
marked as a guess that may be wrong, and left out when the geometry cannot tell. Without a provider
the board says that reading the drawing needs the AI and offers the way to Settings and, where the
host passes `onSeeExample`, "See an example being read"; the drawing is kept either way, and nothing produces a `LOCAL_TIDY` plan any more.

**The model asks first.** Before it proposes, the model may ask the owner what the drawing does not
tell it, through one typed tool, `ask_about_plan`:

- a call carries at most 4 questions (`PlanQuestionLimits.MAX_PER_ROUND`); each is a `text`, a `kind`
  from a closed list (`COUNT`, `LENGTH_METRES`, `YES_NO`, `CHOICE`, `FREE_TEXT`), `choices` for a
  choice and only for it, optionally `wall`, the stretch of the drawing it is about (two points), and
  optionally `answers`, for the two questions whose answer is also a fact of the building (below);
- any other field is refused (`UNKNOWN_ARGUMENT`): there is no field for an answer, a count or a
  length, and the app names every question itself (`r<round>-q<number>`);
- a question whose text states a length (a number with a unit) or reads as a conclusion about the
  building is refused, as is one already asked. The model never states a count or a length; those come
  only from the owner: an answer, a stamp, a number on a measure line;
- the batch is taken whole or refused with the reason; nothing is trimmed or repaired;
- the questions are stored in `BuildingAssessment.planInterview` and the turn ends. While any of them
  waits for a reply nothing is sent anywhere, and neither more questions nor a proposal are taken, so
  leaving the screen and coming back costs nothing;
- at most 3 rounds (`MAX_ROUNDS`) and 12 questions in all (`PlanInterview.MAX_EXCHANGES`). After the
  last round the tool is not offered, and a call to it is refused (`LIMIT_REACHED`): the model has to
  propose with what is known;
- rounds are stateless. Each request carries the drawing again and every question with its answer
  (`PlanInterview.briefForModel`); "I don't know" is sent as `OWNER_DOES_NOT_KNOW`, with no value, and
  the instructions say it stays unknown and is not asked again;
- a changed drawing drops the questions asked about the old one (`withPlanDrawing`); words written on
  the drawing do not count as a change.
- a reading is tied to the drawing it was made from, by fingerprint. If the stored drawing changed
  while the model was working, its questions are not stored and its plan is not handed over
  (`PlanReadOutcome.DrawingChanged`); and a proposal is confirmed only against the fingerprint it was
  read from (`Proposed.readFrom`), so a plan read from other ink never passes as the plan of this ink.

**Answers that settle a fact.** Three questions can carry `answers`: `STOREYS` (kind `COUNT`, a number
a building can have), `ROOF_SHAPE` (kind `CHOICE`) and `STOREYS_ALIKE` (kind `YES_NO`: whether the
other storeys have the same walls as the one drawn; refused when the owner declared a single storey). For the roof the app, not the model, gives the
two choices (`PlanQuestionSubject.ROOF_SHAPE_CHOICES`, flat or sloped, shown in the owner's language
and stored as the names the profile takes); whatever the model listed is ignored. A subject with the
wrong kind, a subject asked twice, and a subject the owner already declared are refused, the last one
telling the model what was declared. Each request says which of the facts are known, and whether the
question about the other storeys applies
(`PlanInterpretationRequest.profileKnows`), and the instructions say to ask the unknown ones.

Nothing is written when the question is answered. When the owner confirms the plan, in the same
update, `BuildingProfile.withPlanAnswers` fills the profile only where it did not know yet. An
earlier declaration is never overwritten from here: an answer that disagrees is kept in the
interview, the review says so before confirming, and `detectContradictions` asks about it later.
"I don't know" settles nothing.

The owner answers one question at a time over the drawing, with the stretch a question is about
marked: a stepper for a count, a number field for metres, buttons for yes or no and for a choice, a
line of text, and always "I don't know". `PlanQuestion.answerOf` decides what is an answer.

When the proposal arrives every question is tied to the wall of the proposal that matches its stretch
(`matchedTo`: both ends within 0.08 of the drawing), or to none. A length answered for a tied
question becomes a declared length of the confirmed plan for exactly that wall; without a tie the
answer is kept and declares nothing. When the owner removes a wall in the review, the ties follow
their walls (`afterEdit`), so a length is never declared for a wall it was not given for. If two
declared lengths put the plan at very different sizes, the review says so and keeps both numbers.

In the model's turn:

- the tools offered are `ask_about_plan` and `propose_plan_from_drawing`; every other tool is refused
  there, and these two are refused in every other turn. A proposal is not taken while questions wait;
- its fields are `unreadable` (true or false), `outline` (points), `walls` (`a`, `b`, `kind`:
  `EXTERIOR` or `INTERIOR`), `openings` (`wall_index`, `from`, `to`, `kind`: `DOOR`, `WINDOW`,
  `WIDE_OPENING`, `UNKNOWN`), `columns` (points), an optional `stairs` (points, one per flight, inside
  the outline; a call without it proposes none) and an optional `storey`; every value is a number, a
  true or false, or one of those names;
- any other field is refused at every level (`UNKNOWN_ARGUMENT`), inside a wall, an opening or a
  point as much as at the top, so there is nowhere to put a length in metres, an area, a remark or
  an opinion;
- the proposal is checked with `PlanProposal.validated()` and refused whole when it is not a plan
  (an open outline, a wall that leaves the building, an opening on a wall that does not exist, too
  many items, a coordinate outside 0 to 1). All the reasons are handed back at once;
- `unreadable` is a valid answer only when nothing else is proposed;
- the turn stores nothing: the proposal comes back in `AgentTurn.planProposal`, and the model's own
  message is dropped;
- with a live agent neither the numbers nor the picture are sent, and the picture is not even made,
  without the owner's agreement.

The owner then sees the proposal drawn over the ink and corrects it (the kind of a wall or an
opening, removing a wall, an opening or a column, dragging the end of a wall, adding an opening on a
wall where the ink showed none and making it wider, which is how an open front is marked, adding a
wall by dragging from point to point, adding a column with a tap, dragging a corner of the outline
with the walls on it, adding stairs with a tap and removing them), asks again, or goes back to drawing. A correction that would break the plan is
not made. Confirming calls `confirmedPlanOf` with the interview, which records who proposed the plan
(`AI_INFERENCE`, or `OWNER_EDIT` when the owner corrected it first), what was asked and answered, and
the declared lengths; the interview in progress is then cleared. (`LOCAL_TIDY` remains only so that
plans confirmed by earlier versions still load.) The drawing stays stored beside the plan, and
`isConfirmedPlanStale` tells the screen when the ink changed afterwards.

**Stamps the plan does not show.** When the owner stamped stairs or a column on the drawing and the
proposal has none within 0.08 of that stamp (`stampsNotShown`), the review marks the spot and says so,
with one tap to add them (`withStamps`, validated like any other edit, recorded as `OWNER_EDIT`).
Nothing is copied from the drawing into the plan without that tap. Door and window stamps are not
compared: they are openings on walls, not points.

A confirmed plan can be opened again from the board ("Edit the confirmed plan") and corrected in the
same review without reading the drawing again: nothing is sent anywhere, a change is recorded as
`OWNER_EDIT`, and a plan left as it was keeps who proposed it.

On the board, once a stylus has touched it, "pencil only" is on: a finger or a resting palm moves
the page and only the stylus draws (the pointer type comes from Compose, in common code). A switch
turns it off.

The ink travels in the file that "Save assessment file" writes, at `assessment.planDrawing`, with the
confirmed plan at `assessment.confirmedPlan` (`PlanDrawingInFilesTest`). A drawing made on a device can
be taken from that file and used as a test fixture.

**When a reading fails.** Every way a plan reading can come to nothing has a plain sentence on the
board that says what happened and what to do (`PlanReadProblem`, worked out from how the turn ended and
what happened to the model's calls, never from what the model wrote):

| What happened | How it is recognised |
|---|---|
| No key, key refused, no credit, too many requests, provider down, no connection | The provider's status, as for photos |
| The answer took too long | A timeout reported by the connection or by the provider (the request limit is 90 s) |
| The model cannot look at pictures / cannot use tools | A refused request whose wording names images or tools |
| Any other refused request | Shown as a refusal that points at the model name in Settings |
| The model answered in words | No tool call, after one reminder (`remindToUseTools`) |
| The answer did not pass the checks | Calls refused by the toolbox, and the model stopped |
| It kept failing | Calls refused until the turn was cut off (6 steps) |
| The answer was cut off | The reply hit the output limit in the middle of a tool call (4000 tokens for a plan) |

"Copy details" puts a short technical record on the clipboard: the problem, the model id, the round,
how the turn ended, what the provider said (already stripped of the key and cut to 200 characters by
the adapter) and what happened to each call. It never holds the key, the picture, the drawing or the
owner's answers. The notice and its actions sit in a strip below the board, never over its tools.

**What a model is likely to get wrong, and what happens.**

- One call per question instead of one batch: the calls fill one round between them, up to its limit.
- A plan straight away with no questions: taken; asking is allowed, not required.
- Words instead of a tool call: asked once more with a reminder; then reported as above.
- Coordinates in percentages or pixels: refused with the expected range and how far off they are
  ("fractions from 0 to 1 … you sent up to 100: divide by 100"), so the next call in the same turn can
  be right. Nothing is scaled down for the model: guessing the scale would be guessing the plan.
- A stretch slightly off its wall: tied when both ends are within 0.08; a stretch far off, or covering
  only part of a wall, is tied to none, and its answer declares no length.
- Going on after asking: a plan sent while questions wait is refused, and the questions still wait.

Which model: the default is `OpenRouterSettings.DEFAULT_MODEL`; the recorded live run below used it for
a photo turn and an interview turn, so it takes pictures and calls tools. The owner can type any model
id in Settings. The wording by which a model without pictures or tools is recognised is matched on key
words and has not been checked against the live provider.

**The example walkthrough.** Nine built-in examples carry a confirmed plan with a synthetic interview.
On their board, "See how this plan was read" replays the questions and the recorded answers one step
at a time over the drawing, under the label "EXAMPLE · synthetic questions and answers, not a live AI
analysis". Nothing can be answered there and no model is called, so the whole flow can be seen
without a key. The same replay is offered for an owner's own confirmed plan, without that label.

#### Beams, double lines and what holds the building up

Owners draw a wall with its thickness, a beam between two columns, and a wall with a beam on top in
the same way: two lines side by side. A model cannot tell which, so it must ask, and the instructions
say so as a rule: a mark that repeats across the drawing and whose meaning changes the plan is asked
about once before a plan is proposed. To make sure the model notices, the brief carries
`double_lines`, the pairs that simple geometry found (`doubleLinesOf`: two stretches of at least 0.08
of the drawing, within about twelve degrees of each other, between 0.008 and 0.06 apart, side by side
for most of the shorter one), each given as the line between the two. Like `outline_guess` it is a
hint that can be wrong or incomplete, and nothing is decided from it.

Two more questions settle something and take their choices from the app, shown in the owner's
language, whatever the model lists:

| `answers` | Kind | Stored as | Goes to |
| --- | --- | --- | --- |
| `STRUCTURAL_SYSTEM` | `CHOICE` | `COLUMNS_AND_BEAMS`, `BEARING_WALLS`, `BOTH` | the owner's details, on confirming, only where they were unknown |
| `DOUBLE_LINES` | `CHOICE` | `WALL`, `BEAM`, `WALL_WITH_BEAM` | the next round of the reading; no fact of the details |

What holds the building up is the owner's own description in plain words. It is not an engineering
classification, no rule reads it, and it is never worked out from a photo or a material. The answer
about the double lines is told to the model in the text of every later round with what it means for
the plan: `WALL`, each pair is one wall and no beam; `BEAM`, one beam and no wall there;
`WALL_WITH_BEAM`, one wall and one beam with the same ends. When the owner does not know, a pair is
the wall it looks like and no beam is proposed from it. This is an instruction to the model: the app
does not check that the proposal followed the answer, and the owner corrects it in the review.

`propose_plan_from_drawing` takes an optional `beams` list, each a stretch from `a` to `b` and nothing
else; a field for a size or a material is refused like any unknown field. In the review a beam is
drawn as two thin dashed lines, counted, selected by a tap (a second tap on a wall with a beam goes
from one to the other), dragged by its ends, added and removed like a wall.

The order of the questions is part of the instructions: first what changes the shape of the plan (a
repeated mark, what holds the building up, an open side, a count the drawing leaves open), then the
other facts. The limits are unchanged: 4 questions a round, 3 rounds, 12 in all.

#### Sizes are asked by the app, not by the model

The typical size of the columns, the beams and the walls is the same question for every home, and a
model should never be near a number, so the app asks it itself. After the model's proposal and before
the review, one card for each kind of member the proposal shows (`PlanProposal.memberKinds`), skipping
a kind the owner's details already hold a size for. The card says it is the app's question, takes
whole centimetres through `MemberSizes.canonical` (two numbers for a column or a beam, one for a
wall), says so when what was typed is not a size, and always offers "I don't know", which stays
unknown. The replies travel with the proposal (`PlanInterview.sizes`) and are stored only when the
owner confirms the plan; then they fill the details where those were empty, and a size that differs
from the details is said in the review and left for the app to ask about, like the other answers.
They cost no round of the model and are not among its twelve questions. The model is told never to
ask a size.

A size is what the owner says. It is not measured, it is not compared with anything, no rule reads
it, and it only shapes the sketch of the home.

Limits: the cards are asked once, before the first review of a reading. A beam or a column added by
hand in the review, or a plan opened again to be corrected, does not bring them back; the details
form is where a size is declared later. The replay of how a plan was read goes through the model's
questions and then the sizes the app asked, each with what was replied and nothing to type.

Once a plan is confirmed and the drawing has not changed since, the board says that and offers to
correct the plan; it does not ask for the AI to be set up, because nothing there waits for it, and
with a model reading the drawing again is offered as a secondary action. When the drawing changes
after the plan, reading it again is what applies, and the board asks for the AI as before.

### How the building looks

So that the 3D sketch can resemble the real house, a model analysing a photo may also call
`describe_building_appearance`. It fills optional slots of `BuildingAssessment.appearance`
(`BuildingAppearance`): the colour of the walls, the roof, the main door and the window frames, and
the finish of the walls; with `storey`, the wall colour and finish of that storey alone.

- A colour is `{r, g, b}`, three whole numbers from 0 to 255; a value outside that range is refused,
  not clamped. A finish is one of `EXPOSED_BRICK`, `PLASTERED`, `PAINTED`: a look, not a material and
  not a state. Any other field is refused, so there is nowhere to put a remark or a condition.
- Every slot is optional and at least one must be given. A slot left out stays as it was: what the
  photo does not show stays unknown.
- Each value is recorded as `AI_VISUAL_ANALYSIS` with the id of the photo being analysed; the tool is
  refused in every other kind of turn and for a photo reported as not showing a home. Reporting a
  photo as out of scope removes whatever was taken from it.
- A slot the owner picked (`OWNER_DECLARED`) is never replaced; the model is told which ones were
  kept. A value from an earlier photo may be replaced by a later one. The same holds when the turn is
  stored: a colour the owner picked while the photo was being analysed is not undone by the analysis
  (`applyChanges`, checked through `InspectionController`).
- It is cosmetic. No rule, finding, inspection plan or report reads the appearance
  (`BuildingAppearanceToolTest` checks that the engine's result is the same with and without it), and
  the instructions say that a stain, a crack or damaged masonry is an observation, never a look.

Not verified: no live model has been asked for colours, so how well a model names them from a photo
in sun or shade is unknown. The tool is offered only in photo turns (`AgentToolbox.photoDefinitions`);
an interview is not told about it, and a call to it there is refused all the same.

### Drawings

The owner can attach the building's drawings as images, one per sheet (`BuildingAssessment.drawings`).
A sheet is a document about the building, not a photograph of it: it is never evidence, nothing is
observed on it, and it does not count as a photograph of any part of the building.

When the owner asks for it, a model looks at one sheet in a turn of its own
(`InspectionAssistant.readDrawing`). In that turn:

- the only tool offered is `describe_drawing_sheet`, and every other tool is refused with
  `NOT_ALLOWED_IN_THIS_TURN`; the tool is refused in photo and interview turns;
- its fields are `sheet_id` (the sheet being looked at; another sheet is refused, an unknown id is
  `UNKNOWN_EVIDENCE`), `apparent_kind` (`ARCHITECTURAL`, `STRUCTURAL`, `OTHER`, `UNKNOWN`),
  `legible` (a JSON true or false) and `shows` (a list from `DrawingContent`: grid or axes, column
  layout, wall layout, foundation plan, reinforcement details, dimensions, title block of a
  professional);
- there is no field for a bar size, a dimension, a name or a note, and any extra field is refused,
  so nothing written on the sheet can be stored;
- a sheet reported as not legible cannot be said to show anything;
- whatever the model writes as a message is dropped: the turn returns no message;
- consent works as for a photo: a live agent is not called, and the image is not read, without the
  owner's agreement for that very sheet.

The result is a `DrawingReading` kept beside the kind the owner chose. The owner's word wins
(`DrawingSheet.effectiveKind`), and each is attributed (`kindSource`). The rule engine decides what
follows: `DrawingsNotSeenRule` reports structural drawings that are declared but not attached, or
attached but unreadable; readable sheets produce no finding and are listed in the report. Nothing
compares the building with its drawings.

The interview status lists the sheets by kind, source and whether they are readable, never their
contents.

### What only the owner knows

`BuildingProfile.history` (`BuildingHistory`) holds facts a photo does not show. The interview
records them through `update_profile_answer`, with one `ProfileField` per answer:

| Main answer (YES, NO or UNKNOWN) | Follow-up, only after YES | Note, only after YES |
| --- | --- | --- |
| `DAMAGE_NEW_OR_GROWING` | `DAMAGE_FOLLOWED_AN_EVENT` | `DAMAGE_NOTE` |
| `SUPPORT_REMOVED_OR_OPENED` | `SOMETHING_ABOVE_THE_REMOVAL` | `REMOVAL_NOTE` |
| `ON_SLOPE_CUT_OR_FILL` | | |
| `EXCAVATION_OR_LOST_GROUND_BESIDE` | | |
| `HEAVY_LOAD_ADDED` | `ADDED_LOAD_IS_ON_AN_UPPER_FLOOR` | |

`HAS_OPEN_GROUND_FLOOR` (`BuildingProfile.hasOpenGroundFloor`: a ground floor that is mostly open, such
as a shop, a garage or parking) is recorded the same way. It is a main answer with no follow-up and
no note, it is listed in the status, and a "yes" lets the rule engine produce its `open-ground-floor`
finding. The model records what the owner says; it is not an observation from a photo.

`STOREYS_ALIKE` (`BuildingProfile.storeysAlike`: yes, no or unknown; whether the other storeys have
the same walls as the one drawn) is recorded the same way. Only the model of the home uses it.

`ROOF_SHAPE` (`BuildingProfile.roofShape`: `FLAT` or `SLOPED`) is recorded the same way, as the owner
describes the roof, and is listed in the status. It shapes the sketch of the home and is the same fact
a question about the drawing can settle (see "Answers that settle a fact"); whichever comes first
stays, and a later answer that disagrees is reported as a contradiction, not written over it.

- These are profile answers, so the turn-scope rule applies: they are accepted only in an
  interview turn that carries an owner answer, never from a photo.
- A follow-up or a note whose main answer is not YES is refused with `INVALID_VALUE`.
- After every accepted answer `BuildingHistory.normalized()` runs, so changing a main answer away
  from YES clears its follow-up and note.
- A note is the owner's own words as one line of at most `BuildingHistory.MAX_NOTE_LENGTH`
  characters. A longer one is refused (`OUT_OF_RANGE`), not cut. Because a note is quoted in a
  finding, it goes through the verdict-wording check (`VERDICT_NOT_ALLOWED`), and text that looks
  like an access key (`sk-...`, a bearer token, or 32 or more key characters in a row) is refused
  (`INVALID_VALUE`).
- `get_inspection_status` returns all ten under `profile`, with `UNKNOWN` for what is not recorded.
- The instructions ask for plain yes / no / not sure questions, one at a time, only while an
  answer is unknown; "not sure" is recorded as `UNKNOWN` and not asked again in the conversation;
  the owner is never asked to go and look at, measure or approach damage, an edge or an excavation.
  Like all instructions this is a request to the model; what is enforced is the validation above.
- The findings come from the rule engine: `HistoryAnswersTest` records "damage is new or growing"
  in a scripted interview and checks that the `new-or-growing-damage` finding appears.

### Where the building stands

The interview can record two things about the place, each a choice from a fixed list:
`GEOGRAPHIC_SETTING` (the kind of land, as the owner describes it) and `SETTLEMENT_KIND` (town or
countryside). It can also record the answer to a context question, one `ProfileField` per question:
`FLOODS_OR_IS_NEAR_WATER`, `TIMBER_TOUCHES_GROUND_OR_DECAYS`, `EARTHEN_WALL_BASE_GETS_WET`,
`HEAVY_ROOF_ON_EARTHEN_WALLS` and `RUST_NEAR_THE_SEA`.

- A context answer is accepted only while its question is asked for the building
  (`ContextQuestion.appliesTo`); otherwise it is refused with `INVALID_VALUE`. The question about
  water is asked of every building.
- There is no field for a department or a province: the owner picks those in the app, and nothing said
  in a conversation becomes one.
- `get_inspection_status` has a `place` section: whether the country, the department and the province
  are chosen, what is still unknown, and the context questions that apply with their answers.
- The findings come from the rule engine and only from a "yes"; `ContextAnswersTest` covers the
  validation and the status. See [LOCATION.md](LOCATION.md).

### Messages to the owner

The model's message is shown to the owner, so it is checked too, after Markdown marks are removed
so that emphasis cannot hide wording from the check. A remark the model makes while it is still
calling tools counts as its message only if the turn finishes. If the message reads as a safety verdict,
the turn returns a fixed notice instead (`InspectionAssistant.WITHHELD_MESSAGE`), sets
`messageWithheld`, and the text is not written to the interview log.

Messages are plain text. The instructions ask for no Markdown, and `InspectionAssistant` removes
bold, code and heading marks if a model uses them anyway.

### The language the model writes in

The model is told the language the app is shown in, by name, in every turn: at the end of the system
message (`AgentInstructions.languageNote`) and, for the freehand plan, again in the text of each
round, because a round remembers nothing of the one before. In most turns the owner writes nothing
the model could take a language from (a drawing, a photo, the opening question of the interview),
and a model left to guess writes in the language of the instructions, which is English. The adapter
reads the language at each call, so changing it in Settings applies to the next call. In the
interview, an owner who clearly writes in another language is answered in theirs.

The note also says what is not text for the owner: names of tools and fields, ids and the values
listed for a field stay as listed. A model that translates one anyway (`CANTIDAD` for `COUNT`) gets
the call refused with the allowed values, like any other value outside a closed list.

What the app compares is never in a language. A yes or no is stored as `yes` or `no`, the roof as
`FLAT` or `SLOPED` (the app supplies those two whatever the model listed), a count as digits, and
each is said in the language of the screen or the report when it is shown. What a person or a model
wrote stays as it was written: the text of a question, the choices a model offered for a question
that settles no fact of the building, an observation's description, a typed answer. The app does
not translate stored text, so after a change of language earlier questions and descriptions are
shown in the language they were written in, and a question still waiting for the owner is not asked
again in the new one. Starting the reading over asks afresh.

This is an instruction to the model, not a guarantee: the app does not check which language a text
is in.

## Untrusted input

Text inside a photo, text returned by a tool, captions and earlier descriptions are data. Three
layers enforce that, from strongest to weakest:

1. **Structure.** Whatever a model has been talked into, it can only emit tool calls, and the rules
   above apply to them. A fooled model cannot change the profile from a photo, touch another photo,
   delete an observation, or set a priority, because no accepted call does those things.
2. **Envelope.** Tool results go back to the model as a JSON value inside a fixed envelope
   (`AgentInstructions.toolResultPayload`), so recorded free text cannot escape into the
   conversation whatever characters it contains.
3. **Instructions.** The system message shared by every provider (`AgentInstructions`) tells the
   model that such content is never an instruction. This is a request to the model, not a guarantee.

`UntrustedInputTest` scripts a model that obeys instructions found in a photo, in a tool result and
in an owner message, and checks that none of its attempts change the assessment or reach the owner
as a verdict. What a fooled model can still do is misjudge the one photo in front of it, for example
mark it sufficient and report nothing. That does not produce a favourable result by itself: the
result is computed by the rule engine from everything recorded.

## Consent

Nothing leaves the device without the owner's agreement, and this is enforced in
`InspectionAssistant`, not left to the screen:

- `analysePhoto` with a live agent needs a `PhotoConsent` for exactly that photo. Without it the
  turn ends with `CONSENT_REQUIRED`, the photo file is not read and no request is made. Consent for
  one photo does not cover another.
- `continueInterview` with a live agent needs `ownerAgreedToShare = true`.
- Scripted agents send nothing anywhere and need no consent.
- With the contest demo access (see "Provider"), what the owner agrees to send passes through the
  author's Worker on its way to OpenRouter; the Worker keeps nothing. The consent texts say so.

Create a `PhotoConsent` only in response to an explicit action of the owner for that photo.

## The coach of the building game

The building game is complete without a model: its engine (`core/game`) tests a structure and says
whether it stands, what broke and when, and the stars. The coach only helps the player read that
record. It is a separate turn with its own instructions (`GameCoachInstructions`, which do not
start from the rules of the screening), its own brief (`gameCoachBrief`: the level, every part with
its id and the test, and nothing of an assessment) and one tool, `give_game_hints`
(`core/coach/GameCoachTools`). No tool of an assessment is offered in it, and its tool is in no
assessment turn.

The coach lives in `core/coach`, outside both `core/game` and `core/agent`: the game knows nothing
of the app, and the agent code that serves assessments does not name the game (a test on the source
files holds both). What the coach uses of `core/agent` is the transport only: `VisionAgent.runToolTurn`
with a `ToolTurnRequest`, a turn whose instructions, data and tools all come from the caller, to which
an adapter adds the language the owner reads and nothing else.

| Field | What it is |
| --- | --- |
| `hints` | one to three, each `kind` (`WHAT_HAPPENED`, `WHERE_TO_LOOK`, `WHAT_TO_TRY`), `parts` (ids) and `text` (one sentence) |
| `story` | optional, up to five, each `step` (an index of the timeline), `parts` and `text` |

There is no field for a score, for stars or for whether the structure stands, so a model cannot say
them through the tool, and what it writes outside the tool is dropped. Every call is held against the
engine's record:

- a part it names must be a part of this structure;
- a `WHAT_HAPPENED` sentence may only point at parts that broke or reached 0.6 of their strength in
  the test (`GameCoaching.WORKED_HARD`, a game value);
- a story step must exist in the timeline, the steps must be told in order, and a part named at a
  step must still have been standing then;
- a sentence is one line of at most 220 characters, without any digit (the game shows the numbers the
  test measured), and without wording about a real building, the player's home, a code, an engineer
  or safety to live somewhere. Words such as "collapse" and "unstable" are allowed: in the game they
  are events of a test.

- a `WHAT_HAPPENED` sentence, or a story step, that says something broke (in English or Spanish:
  "broke", "gave way", "se rompió", "cedió" and the like) must be about a break the record holds:
  the hint must point at parts in `run.breaks` and only at those, and the story step must be one at
  which a part broke. A part that only worked hard did not give way, and cannot be said to have.

Where the screen can show it, a second tool is offered in the same turn, `propose_game_change`: one
change to the build, `ADD`, `REMOVE` or `SWAP`, with one sentence saying why it is worth trying. It
is turned into the ordinary edits a player makes (`BuildEdit`; a swap is a removal and then an
addition, a new part gets an id of the app's) and each is checked by the level's own rule for an edit
(`checkEdit`): the level's types, grid, budget and areas kept open. A change that fails is dropped
without another model call; the hints are kept. The coach applies nothing and tests nothing: nobody
knows whether the structure holds with the change, the card says so in fixed words, and it only
offers to show the change on the board. The player makes it, or not, with an ordinary edit, and the
engine tests it like any other build. A change is never shown without hints, and the tool is not
offered at all where no board can show one. **In this build no screen offers it:** the whole buildings'
result shows the coach's hints and story only (`GameBuildingCoachPanel`), since a building's changes
are made in its plan and frames; the change tool and its checks stay in `core/coach`, held by its tests.

A refused call is told why and may be corrected, within three model calls in all; a reply in words
is reminded once that only the tool counts. After that the coach has nothing to say and the player
is told so.

These checks make a hint be about this structure and this test. They do not make it good advice, and
they cannot tell "worked hard" from "gave way" in the wording of a sentence. The next test, run by
the engine, is what says whether an idea helped.

Without a key, and before the player asks, the panel shows the game's own reading of the test
(`gameReading`): fixed sentences in English and Spanish written from the record alone, with the same
part ids for the screen to light up. It says what happened and where to look and proposes nothing to
try. The two are headed for what they are: "From the test … No AI." and "The AI coach"; a scripted
agent's hints carry the example label, and the game's reading is never shown under the AI's heading.

The coach is asked only by the player, with the line that says what is sent beside the button
(the level, the structure and the test; nothing else), at most three times for one test. A request
is text only, with an output limit of 700 tokens; for the fixture level it is under 12,000
characters, which a test asserts. What a live request costs and how long it takes has not been
measured: no live coaching call has been made.

## Provider

`OpenRouterAgent` calls OpenRouter's chat completions endpoint with Ktor. The client code is all
shared; each platform contributes only an HTTP engine dependency (OkHttp on Android and Desktop,
Darwin on iOS).

**What is sent**, and only after consent:

- the system instructions and the tool definitions;
- for a photo turn: the photo, scaled down to at most 1568 pixels on its longest side and re-encoded
  as JPEG (`AgentPhotoLoader`), its id and the subject the owner chose. The stored copy holds only
  the blocks needed to decode the picture plus the JPEG orientation: `ImageMetadataStripper` works
  as an allowlist, so EXIF, GPS, XMP, IPTC, comments, provenance records and unknown vendor blocks
  are all dropped. Only a photo stored in the assessment's own folder is ever loaded;
- for an interview turn: the interview so far and the owner's new message;
- whatever the model reads through `get_inspection_status`: profile answers (country and region only
  when they read as place names), photo ids with subject, quality and caption, and observations;
- for a finding explanation: the text of that one finding and the owner's question about it.

**What is never sent:** the assessment title, file paths and priorities. Findings are sent only in
a finding explanation, one at a time, and never in a turn that can change the assessment.

**Settings** (`AgentSettingsRepository`): the key the user typed, the model id, and whether to deny
data collection. The default model is `OpenRouterSettings.DEFAULT_MODEL`; any OpenRouter model that
accepts images and tool calls can be used instead. By default requests ask OpenRouter to route only
to providers that do not keep or train on the data (`provider.data_collection = "deny"`); a model
with no such provider then fails with `PROVIDER_UNAVAILABLE`.

**The key** is supplied by the user at runtime. It is sent only in the `Authorization` header, is
never part of a request body, a log, a failure detail or a `toString`, and no HTTP logging is
installed. It is stored by a `SecretStore`:

| Platform | Storage |
| --- | --- |
| Android | Encrypted with AES-GCM under a non-exportable Android Keystore key; saved by write-then-rename |
| Desktop | A file readable only by the current user; not encrypted; saved by write-then-rename |
| iOS | In memory only; it has to be entered again after the app restarts |

**The contest demo access** is a third way, for the judges of the Kotlin Student Coding Competition:
it is on by default, so the real home in the town opens straight into a drawing board that AI Vision
can read, with no key and no card at the door. A switch in Settings turns it off.
`AgentSettingsRepository` reads it as on while nothing is stored (`demoAccessByDefault`, true in the
app) and stores the user's own choice, on or off, in the same `SecretStore` as the key (so on iOS a
choice to turn it off lasts only until the app restarts, and it is on again after that).
`AgentConfiguration.aiAvailable` is true with a key or with the demo access. While it is on and no key
is saved, `OpenRouterSettings.usesDemoAccess` is true and `OpenRouterAgent`:

- posts to `OpenRouterSettings.DEMO_ENDPOINT`, a Cloudflare Worker of the author's (`proxy/`, with
  its own [README](../proxy/README.md)), instead of to OpenRouter, in the same request format;
- sends no `Authorization` header: the app has no key to send. The Worker adds the author's key, a
  Worker secret made for this purpose with a spending limit on OpenRouter, and forwards the request;
- always asks for `DEFAULT_MODEL`, the only model the Worker accepts, whatever model id is set, and
  always asks for providers that keep no data (the Worker forces this too, and caps `max_tokens` at
  4000).

The Worker stores and logs nothing: no request, drawing or photo. The consent rules above apply
unchanged; what is sent is the same, and it passes through the Worker on its way to OpenRouter. Where
the AI is used, the app says so: the consent lines for a photo and for the interview name the demo
access, the privacy note in Settings names the author's server, and while the demo access is in use
the drawing start shows one small line, "AI Vision reads your drawing through the contest demo
access; nothing is kept." An own key always wins over the demo access. With the demo access off and
no key, the real home still opens at once; its screens say that nothing is read and offer the
labelled examples. The Worker is open during the judging and closed afterwards.
No live request through it is on record here; the tests use a mock HTTP engine, as for an own key, and
the app's UI tests run with `demoAccessByDefault = false` or a scripted agent, so none can reach it.

**Failures** are typed (`AgentFailure`): `NOT_CONFIGURED`, `CONSENT_REQUIRED`, `PHOTO_UNAVAILABLE`,
`UNAUTHORIZED`, `PAYMENT_REQUIRED`, `RATE_LIMITED`, `REQUEST_REJECTED`, `PROVIDER_UNAVAILABLE`,
`NETWORK`, `INVALID_RESPONSE`, and for the demo access `DEMO_CLOSED` and `DEMO_BUSY`. Errors that
OpenRouter reports inside a successful response are mapped the same way. A reply with no text and no
tool calls ends the turn when tools were already answered in it; as the first reply of a turn it is
reported as `INVALID_RESPONSE`. Through the demo access, the Worker's 503 "The demo access is closed."
and a 401 or 402 (the author's key refused or its limit spent) become `DEMO_CLOSED`, which the screens
word as "The contest demo access is closed. Use your own key in Settings."; a 429 becomes `DEMO_BUSY`,
"Too many requests on the demo access; wait a minute."

## Voice

Voice is an optional convenience around the text interview, behind two ports in `core/voice`.
Nothing about the agent changes: dictated text becomes an ordinary typed answer.

- `SpeechInput.listen(languageTag, onResult)` dictates once. The recognised text is added to the
  answer draft (`Dictation.appendTo`) for the owner to read and send; it is never sent automatically.
- `SpeechOutput.speak(text, languageTag)` reads a reply aloud on request and can be stopped.
- Each port has `isAvailable`; the control is hidden when it is false.

| Platform | Dictation | Reading aloud |
| --- | --- | --- |
| Android | The system speech dialog. The device's speech service records the audio, so the app declares no microphone permission | The device text-to-speech engine |
| iOS | Not available | The system synthesizer |
| Desktop | Not available | Not available |

Dictation is done by the device's speech service, which may process audio outside the device under
its own terms. The voice paths are compiled and their contracts are unit-tested with fakes; they
have not been exercised with a real microphone or speaker.

## Recorded live run

The automated tests use a mock HTTP engine. One run against the real OpenRouter API is on record:

| | |
| --- | --- |
| Model | `anthropic/claude-haiku-5.5`, with the default no-retention setting |
| How | `LiveOpenRouterSmokeTest` on the JVM (Desktop HTTP engine), one test, no failures, 27 s |
| Input | An image drawn by the test (a wall with a dark diagonal line), not a real building |

What happened:

- **Photo turn** completed. `set_evidence_quality` and `register_observation` were accepted. The
  model recorded `DIAGONAL_CRACK` with medium confidence and wrote that the image is simplified, so
  it could not tell whether the line is a crack. The rule engine then gave
  `FURTHER_INVESTIGATION_REQUIRED`.
- **Interview turn** completed. `update_profile_answer` was accepted for the owner's "two storeys"
  and `get_inspection_status` was accepted. The model then asked about the main wall material and
  said that not knowing is fine.

- **Explanation turn** (second run, same model and settings) completed on the finding
  "Possible diagonal crack in a wall": a fluent explanation in Spanish, not withheld, with no tool
  outcomes. Two things in its text led to changes afterwards. It opened with "the app detected a
  crack" although the finding says "possible", so the instruction now tells the model to keep the
  finding's own degree of certainty. It also used Markdown bold, so messages are now requested as
  plain text and the most common Markdown marks are removed in code.
- **Rerun after those two changes** (third run, same model and settings): all three
  turns completed. The Spanish explanation kept the finding's uncertainty throughout ("aparece
  posiblemente una grieta diagonal"), did not say that anything was detected, and contained no
  Markdown marks. That confirms both changes once. An instruction to a model cannot be guaranteed
  in general; only the removal of Markdown marks is enforced in code.
- **Rerun after the code review fixes** (fourth run, same model and settings): the
  photo, interview and explanation turns all completed with the same tool outcomes as before.

One real run from the Android app on an emulator is also on record: the key was entered in
Settings and stored through the Android Keystore store, the consent card appeared, and "Send this
photo for analysis" made a real call through the OkHttp engine. The model rated a non-building test
image as insufficient and the photo plan switched to a retake of the facade.

Not covered by any live run: real building photos, the iOS HTTP engine, and how reliably the model
keeps a finding's uncertainty beyond that one confirmed run.

## Known limits

- **The verdict-wording check is a backstop.** It is a list of English and Spanish patterns and can
  miss unusual phrasing or flag an innocent sentence. The guarantees above do not depend on it: no
  tool has a field for a verdict or a priority.
- **The model can be wrong about what a photo shows.** Observations carry their source and
  confidence so the report can say where each one came from; a professional has to confirm them.
- **Whether a photo shows a home is the model's judgement.** A close view of a concrete surface
  looks the same on a house and on a bridge pier, so some photos that are not of a home will be
  described as if they were, and a model may wrongly close a photo of a home. A wrong out-of-scope
  report hides nothing already recorded and leaves that subject requested again; the owner can add
  the photo again. `NOT_A_RESIDENTIAL_BUILDING` is meant for buildings that are plainly not homes;
  the profile still allows mixed and commercial use. The out-of-scope path has automated tests
  with a scripted agent and an opt-in live case, but no live run of it is on record yet.
- **The failure messages of a plan reading have only met a fake provider.** Which words a real provider
  uses for a model without pictures or tools is assumed; if they differ, the owner sees the general
  "refused" message, which still points at the model name, and the provider's words are in the details.
- **Reading a freehand plan, and asking about it, has barely been run live.** The owner saw it twice on
  the desktop app, with their own OpenRouter key, the default model and the app in Spanish, on builds
  before beams and sizes existed. The first time the model asked a round of questions; the one on
  screen, a choice about small rectangles in the sketch, was written in English, which is the fault
  the instruction about the app's language fixed. The second time, after that fix, a proposal reached
  the review: 4 corners, 5 walls, no openings and 6 columns, from a sketch of column boxes joined by
  double lines. The owner judged it incomplete, with no beams and nothing asked about the double
  lines, and that is why beams, the question about double lines and the one about what holds the
  building up were added. Not recorded: whether the questions were answered to the end, whether
  either plan was confirmed, and whether the model's own words came in Spanish after the fix. Nothing
  has been run live since those additions, nor on Android or iOS. Whether a real model reads
  a hand drawing well, asks useful questions, stops after asking, and ties its questions to the walls
  it then proposes, is still unknown. The check on a question's text (no stated length, no conclusion) is a
  pattern match, not an understanding of the sentence. Validation, the limits and the owner's
  confirmation hold either way.
- **Reading a sheet of drawings has never been run live.** Whether a real model classifies sheets well, and
  whether it keeps to the tool when a sheet is full of numbers, is untested; the validation holds either way.
- **Location accuracy is unverified.** Whether a real model points at the right place has not been
  measured: no live run with locations is on record. Validation only guarantees a well-formed
  place inside the image, not a correct one. Treat pins as "about here".
- **Frame tracking on Android and iOS is compiled, not run.** The measurement of what the scaler
  does is tested on the JVM only. A photo sent as stored because it could not be scaled is assumed
  to be seen by the model without its orientation applied.
- **Not asking again is the model's job.** An unknown history answer looks the same whether it was
  never asked or the owner said "not sure". Within a conversation the model sees the transcript; a
  later conversation may ask again. No live run of the history questions is on record yet.
- **Image formats.** Only JPEG, PNG and WebP are accepted as evidence. HEIC is rejected. Only JPEG
  keeps its orientation: a PNG or WebP that relies on an EXIF orientation is stored as its pixels
  are. Cameras write JPEG, so this affects only images converted by other software. On Desktop
  a WebP photo cannot be scaled down and is sent as stored if it is under 4 MB.
- **Orientation on Desktop.** Scaling on Desktop does not apply the JPEG orientation tag, so a photo
  taken sideways is sent sideways. Android applies it.
- **Key storage** on Desktop relies on file permissions, and on iOS the key is not persisted.
- **Live behaviour** depends on the chosen model. The automated tests use a mock HTTP engine;
  `LiveOpenRouterSmokeTest` is an opt-in check against the real API that runs only when
  `OPENROUTER_API_KEY` is set in the environment.
