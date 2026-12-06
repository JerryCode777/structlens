# StructLens: the essay

I am a student of Systems Engineering at the Universidad Nacional de San Agustín (UNSA) in Arequipa, Peru.
Arequipa is a city of earthquakes, and many homes around me were built
one storey at a time, often without an engineer. Owners rarely get an engineer's look,
and many do not know what to ask when they finally do.

StructLens has two parts. The front door is a building game. You place columns, beams and slabs, then
press Test: the floors are loaded, the wind blows and the ground shakes. A real plane-frame solver
carries the loads, so a building stands or falls for a reason the game can show, with "Why?" and a
short lesson after each level. The numbers are game values; the point is to learn why frames work.

The second part is a professional mode for a real home. The owner draws the plan and adds photos, and
an AI vision model reads them. The model decides nothing: it can only add observations through typed
tools, and a Kotlin rule engine produces the findings. The result is a checklist to take to a
professional. StructLens never certifies safety.

The app is Kotlin Multiplatform with Compose Multiplatform, on Android, iOS and desktop. 98.8% of the
production Kotlin is shared code in `commonMain`: the solver, the levels, the rule engine and every
screen. Ktor talks to an OpenRouter vision model, and kotlinx.serialization stores assessments and reads
every tool call. For the judges, a Cloudflare Worker gives demo access to the AI without a key,
behind a spending limit. 1719 tests run on the JVM.

I learned that sharing code is a design choice made every day, not a setting.
