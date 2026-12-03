import XCTest

/// Drives the shared Compose UI on a simulator. Elements are found by the English text a user
/// reads, which Compose Multiplatform exposes to iOS as accessibility labels, so the simulator has
/// to be set to English. The texts are the ones in the shared string resources.
///
/// These tests were rewritten for the app that starts on a drawing board. They compile; they have
/// not been run. A run that draws leaves an assessment named "Untitled building" in the simulator
/// app's documents, and no test needs or sets a provider key.
final class FlowUITests: XCTestCase {
    private let app = XCUIApplication()
    private let timeout: TimeInterval = 15
    private let maxSwipes = 12

    private let shopExample = "Two-storey home over a shop (synthetic demo)"
    private let readMyDrawing = "Have the AI read my drawing"

    override func setUp() {
        continueAfterFailure = false
        app.launch()
    }

    private func element(labelled label: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", label)).firstMatch
    }

    private func element(containing text: String) -> XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", text)).firstMatch
    }

    private func expect(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(
            element(containing: text).waitForExistence(timeout: timeout),
            "Expected to see \"\(text)\"",
            file: file,
            line: line
        )
    }

    private func expectNot(_ text: String, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertFalse(
            element(containing: text).exists,
            "Did not expect to see \"\(text)\"",
            file: file,
            line: line
        )
    }

    private func tap(_ label: String, file: StaticString = #filePath, line: UInt = #line) {
        let target = element(labelled: label)
        // Lists are lazy: a control below the fold does not exist until it is scrolled into view.
        var swipes = 0
        while !target.waitForExistence(timeout: swipes == 0 ? timeout : 2), swipes < maxSwipes {
            app.swipeUp()
            swipes += 1
        }
        XCTAssertTrue(
            target.exists,
            "Expected a control labelled \"\(label)\"",
            file: file,
            line: line
        )
        // A control can exist while still under the edge of the screen or while the list is moving.
        while !target.isHittable, swipes < maxSwipes {
            app.swipeUp()
            swipes += 1
        }
        sleep(1)
        target.tap()
    }

    /// Taps [label] and checks that [text] appears. Right after a scroll the reported position of a
    /// control can lag behind the screen, so one tap may miss; it is repeated once before failing.
    private func tap(_ label: String, expecting text: String, file: StaticString = #filePath, line: UInt = #line) {
        tap(label, file: file, line: line)
        if !element(containing: text).waitForExistence(timeout: 6) {
            sleep(2)
            tap(label, file: file, line: line)
        }
        expect(text, file: file, line: line)
    }

    /// One stroke across the middle of the screen, where the board is on the start. The board is
    /// reached by its place on the screen and not by a label: it is a canvas, and whether its test
    /// tag reaches iOS as an identifier has not been checked.
    private func drawAStrokeOnTheBoard() {
        let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.45))
        let to = app.coordinate(withNormalizedOffset: CGVector(dx: 0.7, dy: 0.52))
        from.press(forDuration: 0.1, thenDragTo: to)
    }

    /// The start: a board and an invitation, nothing to fill in, and nothing that leads on until
    /// something is drawn.
    func testTheAppStartsOnABoardThatAsksForADrawing() {
        expect("Draw your house")
        expect("Draw the outline of your house here, then its walls.")
        expect("Preliminary screening and guidance. Not a safety certificate.")
        expectNot(readMyDrawing)

        drawAStrokeOnTheBoard()
        expect(readMyDrawing)
    }

    /// Without a provider key the board says so and keeps the drawing. The key is never stored on
    /// iOS, so a freshly launched app has none.
    func testWithoutAKeyTheBoardSaysThatReadingNeedsTheAiAndKeepsTheDrawing() {
        expect("Draw your house")
        drawAStrokeOnTheBoard()

        tap(readMyDrawing, expecting: "Reading your drawing needs the AI, which is not set up. Your drawing is kept.")
        expect("Open Settings")
    }

    /// The example offered on the start shows a drawing being read, labelled as synthetic.
    func testTheExampleBeingReadIsLabelledAsSynthetic() {
        expect("Draw your house")
        drawAStrokeOnTheBoard()
        expect(readMyDrawing)

        tap("See an example being read", expecting: "The demo case is read-only: its photos and answers are synthetic.")
        tap(
            "See how this plan was read",
            expecting: "EXAMPLE · synthetic questions and answers, not a live AI analysis"
        )
        expect("Is the front of the shop open from side to side, with no wall?")
    }

    /// An example from its place in the list through its model, its findings and its report.
    func testAnExampleIsWalkedFromTheListToItsModelItsFindingsAndItsReport() {
        expect("Draw your house")
        tap("See examples")
        expect("EXAMPLE ASSESSMENTS")
        expect("DEMO DATA")

        tap(shopExample)
        expect("SUMMARY")
        expect("Continue:")

        tap("Your model", expecting: "Your home, as far as it is known")
        expect("SYNTHETIC DEMO")

        tap("Findings", expecting: "OVERALL REVIEW PRIORITY")
        expect("Example: read-only")

        tap("Report", expecting: "What to verify with a professional")
        // What was asked about the drawing and what the owner declared, both synthetic here.
        expect("The drawn plan: questions and declared lengths")
        expect("8 m · typed on a measure line of the drawing")
    }

    /// The other way in: one tap on the start creates the assessment and opens the photo library.
    func testChoosingAPhotoOnTheStartOpensThePickerWithoutAnyForm() {
        expect("Draw your house")

        tap("Choose a photo")
        XCTAssertTrue(app.buttons["Cancel"].waitForExistence(timeout: timeout), "The system photo picker did not open")

        // Cancelling leaves the owner on the photos of the new assessment, never on a form.
        app.buttons["Cancel"].tap()
        expect("NEXT PHOTO · FACADE")
    }
}
