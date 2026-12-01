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
5. The inspection plan lists which photographs are still missing or need to be retaken.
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
| No concerning indicators | No rule produced a finding. This is **not** a statement that the building is safe. |

"Insufficient information" is deliberately placed above "no concerning indicators": while anything
required is missing, the screening cannot end with "no concerning indicators".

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
| Soft storey | An observed storey that looks much more open than those above | High | That the storey is actually weaker or more flexible. Hidden walls or frames may provide stiffness. |
| Short column | An observed column that seems restrained over part of its height | High | That the wall really restrains the column, or that the column is inadequate. |
| Vertical discontinuity | An observed column or wall that seems not to continue to the ground | High | That the load path is interrupted. The element may continue out of view or be properly supported. |
| Unconfined masonry | Observed masonry that seems to lack confining columns and beams | High | That confinement is absent. It is often hidden under plaster. |
| Differential settlement | Observed signs compatible with uneven settlement | High | That the foundation is moving, or that movement is ongoing. The signs have other possible causes. |
| Cracking | An observed diagonal, vertical or horizontal crack | Further investigation | The cause of the crack, or whether it is structural. |
| Plan irregularity | An observed irregular plan shape or unbalanced wall layout | Further investigation | That the building will twist in an earthquake. Interior walls and joints are not visible. |
| Pounding gap | Observed little or no separation from a neighbouring building | Further investigation | The actual separation, or anything about the neighbouring building. |
| Non-structural hazard | An observed element that could fall, such as a parapet or roof tank | Further investigation | That the element is unanchored. Fixings are rarely visible. |
| Unknown foundation | No foundation information is confirmed | Insufficient information | Anything about the foundation, good or bad. |
| Missing evidence | The screening has no photographs | Insufficient information | Anything about the visible condition of the building. |
| Evidence quality | Photographs reviewed as unclear or insufficient | Insufficient information | Anything about the part of the building shown in those photographs. |
| Unreviewed evidence | Photographs that nobody has reviewed yet | Insufficient information | Anything about what those photographs show. |
| Incomplete photo coverage | Parts of the building the inspection plan asks for that have no photograph | Insufficient information | Anything about the parts that were not photographed. |

In addition, the engine itself adds a limitation to any finding that relies on an observation backed only
by unclear or insufficient photographs.

Rules for a specific country or region can be added later through a regional strategy. When the location
of the building is unknown, no regional rule is applied.

## Safety behaviour

- **Possible immediate danger.** If any observation reports leaning, partial collapse or rapidly growing
  cracks, the screening is interrupted. The finding advises staying in or moving to a safe place without
  taking risks, not re-entering the building, and contacting local emergency services or a qualified
  structural engineer. The inspection plan is suspended, so the owner is not asked to take more
  photographs.
- **Photographs only from safe places.** Every photograph request says to take it from a safe, accessible
  place. StructLens never asks the owner to climb, to open up finishes or to approach damaged elements.
- **Low-quality evidence.** Unclear or insufficient photographs lead to a request to retake them. Nothing
  is concluded from them.
- **Synthetic demo data.** The built-in demo case is flagged as synthetic in its data and its title, and
  its report says so. It does not describe a real building or a live AI analysis.

## Limitations

- Photographs show surfaces only. Reinforcement, material strength, foundations and soil cannot be seen.
- Crack width, depth and activity cannot be measured from a photograph.
- The absence of a finding does not mean the absence of a problem. Only what was photographed and declared
  can be screened.
- Owner answers are not verified.
- AI observations can be wrong: a model can miss a sign that is present or report one that is not.
- The rule set is small and generic. It does not cover every structural system, material or hazard, and it
  does not implement any building code or standard.

## References

Some findings point to published documents as background reading: FEMA P-154 and FEMA E-74 (Federal
Emergency Management Agency), ISO 13822 (International Organization for Standardization) and ASCE/SEI 41
(American Society of Civil Engineers). They are identified by title and publisher only. StructLens does
not quote them, does not cite their clauses and does not apply their procedures.
