# Demo script

A screencast of three to five minutes that a judge without an engineering background can follow. It uses
only features that exist in the app today.

Each step lists the screen, the action and one line of narration. The **Status** column says how far that
step has been verified:

- **Seen running**: watched on a simulator, an emulator or in the headless UI tests.
- **Recorded once**: done once and written down in `docs/AI_AGENT.md`, not repeated.
- **Not seen running**: the code exists and its logic is tested, but nobody has watched this exact step in
  the app. Rehearse it before recording and drop it if it does not work.

Record on one phone-sized screen (Android emulator or iOS simulator) and switch to the desktop app for
steps 8 and 9. Use the app in English. Before recording, delete leftover test assessments in Settings so
the list shows only the demo case.

## Before you record

- Steps 5 and 6 need your own OpenRouter key, saved in Settings, and a photo of a real wall or column that
  you are allowed to show. Keep the Settings screen out of the recording once the key is typed.
- Step 4 needs one photo in the device's photo library.
- Step 8 needs the desktop app running (`./gradlew :desktopApp:run`) and a way to move one file from the
  phone to the computer.
- While an analysis is running, the profile cannot be edited and "Delete all" is disabled; wait for it
  to finish before moving on, so the recording does not show a greyed-out form.
- Do not say or imply that StructLens tells whether a house is safe. Use the words "what to verify" and
  "what a professional should check first".

## Script

| # | Time | Screen | Action | Narration | Status |
| --- | --- | --- | --- | --- | --- |
| 1 | 0:00 | Welcome | Hold on the welcome screen. | "Many families build and extend their homes without ever talking to a structural engineer. StructLens does not tell you if a house is safe. It tells you what a professional should look at first, and what is still unknown." | Seen running |
| 2 | 0:20 | Welcome, then Findings | Tap **Explore the demo case**. | "This is a built-in example, clearly labelled as synthetic: a two-storey home where the second floor was added later without an engineer." | Seen running |
| 3 | 0:35 | Findings | Point at the overall priority, the "Demo data" line and the building sketch with its numbered markers. | "The top line is a review priority, not a safety score. The sketch only shows where each finding is; it is not a survey." | Seen running |
| 3b | 0:50 | Findings, first finding | Scroll to the first finding: "Possible explanations", "What we do not know", then the trace at the bottom. | "Every finding lists several possible explanations and what is unknown. The trace shows where it came from: your answers, then a rule in the rule engine, then the finding. No AI model decided this priority." | Seen running |
| 4 | 1:15 | Assessments, Profile, Inspection | Go back to the list, tap **New assessment**, name the building, answer "Yes" to floors added later and "No" to the engineer question, tap **Continue to photos**, then **Choose a photo** and pick one. | "Now a real case. Every question accepts 'Not sure', and the app never guesses. The app asks for one photo at a time. When a photo is added, its location and camera data are removed before it is stored." | Seen running on the iOS simulator with a library photo. The camera button was not exercised. |
| 5 | 2:00 | Inspection, consent card | Show the "PHOTO NOT REVIEWED" card, read its first sentence, then tap **Send this photo for analysis** and wait for the assistant's note. | "Nothing has left the device yet. A photo is sent only when I choose to send that photo. The model can only propose observations; it cannot write a finding or a priority." | **Needs the owner's key and a real photo.** Recorded once from the Android app on an emulator with a test image that was not a building. Not seen with a real building photo, and not seen on iOS or Desktop. |
| 6 | 2:35 | Findings, a finding, then "Ask about this finding" | Tap **Findings**, open a finding, tap **Ask about this finding**, then **Explain this finding**. | "I can ask the assistant to explain a finding in plain words, in my language. It explains what the rule engine recorded. It cannot change it." | **Needs the owner's key.** The explanation turn was recorded twice through the JVM test, answered in Spanish. Not seen running from this screen in the app. |
| 7 | 3:05 | Report | Tap **Report**. Scroll through next steps, "What is still unknown" and "Limits of this report". Tap **Export report** and save the file. | "The report is what I would hand to an engineer: what to verify, in order, what is still unknown, and the limits of this screening. It exports as a page I can print or save as PDF." | The report screen: seen running. **Export report: not seen running**; the file content is covered by tests, the save dialog was not exercised. |
| 8 | 3:30 | Report on the phone, then the desktop app | On the phone tap **Save assessment file**. Move the file to the computer. In the desktop app's list choose **Import assessment file** and open it. | "The same assessment, with its photos, moves to the computer as one file. This is the same Kotlin code and the same rule engine, so the findings are identical." | **Not seen running.** The file format is covered by tests; the save and open dialogs, and the desktop window itself, were not exercised by the author of this script. Rehearse first. |
| 9 | 4:00 | Desktop app, wide layout, then a slide or the README table | Show the navigation rail and the findings on the wide layout. Cut to the shared-code table in the README. | "One codebase runs on Android, iOS and Desktop. About 96 percent of the Kotlin in this project is shared: the model, the rules, the AI agent, the storage and every screen. The platforms add only the launcher, the camera and photo picker, voice, and key storage." | The figure is measured (96.1% at the last measurement; re-run the command in the README before recording). Android and iOS: seen running. Desktop: the app starts and the wide layout passes the headless UI tests; the window was not watched. |
| 10 | 4:20 | Welcome | Return to the welcome screen and hold on the disclaimer line. | "StructLens is a preliminary screening and a guide. It does not certify safety and does not replace an on-site evaluation by a structural engineer." | Seen running |

## If something cannot be shown

- **No key or no network:** skip steps 5 and 6. After step 4 the app says that no assistant is set up and
  that the photo was stored without being reviewed; show that message and the finding "Photographs waiting
  for review" instead. It demonstrates that missing information never turns into a clean result.
- **Export or import does not work in rehearsal:** skip steps 7 (export only) and 8, and show the desktop
  app with its own demo case for step 9.
- **Short on time:** drop step 3b's scrolling through explanations and keep the trace.

## What not to show

- The Settings screen with a key visible.
- Any real person's home, address or face without permission.
- Voice dictation and read-aloud: the code is compiled but has not been tried on a device.
