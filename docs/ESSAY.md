# StructLens: the essay

I am in my eighth semester of Systems Engineering at the Universidad Nacional de San Agustín (UNSA) in
Arequipa, Peru. I started programming five years ago, before university, and I have published apps
written in Dart on Google Play and the App Store: RumboApp, Qinty, AIDA Magisterio, ENAMPrep and RemiPrep. Before
programming, I studied structural engineering, so I know how frames carry loads.

Arequipa, where I live, is one of the most seismic cities in Peru. Around me, families build their
homes one storey at a time, often without an engineer, and they do not know what to ask one. StructLens joins my two backgrounds to answer that.

StructLens has two parts. The front door is a building game: you walk a young engineer through a
town, place columns, beams, braces and walls, and press Test. A real plane-frame solver carries the
weight, the people, the wind and an earthquake, so every fall has a reason the game can show. The numbers are game values; the point is to learn why frames work.

The second part is your real home. You draw the plan and add photos, and an AI vision model reads
them. The model decides nothing: it can only add observations through typed tools, and a Kotlin rule
engine produces the findings. The result is a checklist to take to a professional. StructLens never
certifies safety.

I came to Kotlin through the invitation to this contest. The app is Kotlin Multiplatform with Compose
Multiplatform on Android, iOS and desktop, and 98.8% of its production code is shared: the solver,
the levels, the rule engine and every screen. Ktor talks to the model, and more than 1,700 tests run
on every change. Coming from Dart, I learned that sharing code is a design choice
made every day.
