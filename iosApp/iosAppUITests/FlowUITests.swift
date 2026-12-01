import XCTest

/// Drives the shared Compose UI on a simulator. Elements are found by the English text a user
/// reads, which Compose Multiplatform exposes to iOS as accessibility labels.
///
/// Each run creates assessments named "Untitled building" in the simulator app's documents.
final class FlowUITests: XCTestCase {
    private let app = XCUIApplication()
    private let timeout: TimeInterval = 15
    private let maxSwipes = 12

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

    /// Welcome, list, profile, then the inspection of a new assessment.
    private func openInspectionOfNewAssessment() {
        expect("A first look at the structure")
        tap("My assessments")
        tap("New assessment", expecting: "Tell us about the building")
        tap("Continue to photos", expecting: "NEXT PHOTO · FACADE")
    }

    func testDemoCaseShowsFindingsAndItsReadOnlyInspection() {
        expect("A first look at the structure")
        tap("Explore the demo case")
        expect("OVERALL REVIEW PRIORITY")

        tap("Back")
        expect("The demo case is read-only")
        expect("STILL NEEDED")

        // The demo card is always first in the list; "New assessment" may be below the fold.
        tap("Back")
        expect("DEMO DATA")
        expect("Two-storey family home (synthetic demo)")
    }

    func testNewAssessmentReachesTheInspectionWithoutAnAssistant() {
        openInspectionOfNewAssessment()

        expect("No AI assistant is set up")
        expect("STILL NEEDED")
    }

    /// The photo-first start: one tap on the welcome screen creates the assessment and opens the library.
    func testChoosingAPhotoOnWelcomeOpensThePickerWithoutAnyForm() {
        expect("A first look at the structure")
        expect("Get a list of what a professional should check")

        tap("Choose a photo")
        XCTAssertTrue(app.buttons["Cancel"].waitForExistence(timeout: timeout), "The system photo picker did not open")

        // Cancelling leaves the owner on the inspection of the new assessment, never on a form.
        app.buttons["Cancel"].tap()
        expect("NEXT PHOTO · FACADE")
    }

    func testLibraryPhotoIsImportedUnreviewedAndOpensInTheViewer() throws {
        openInspectionOfNewAssessment()

        tap("Choose a photo")
        XCTAssertTrue(app.buttons["Cancel"].waitForExistence(timeout: timeout), "The system photo picker did not open")

        let firstPhoto = app.images.firstMatch
        guard firstPhoto.waitForExistence(timeout: 8) else {
            throw XCTSkip(
                "The photo picker opened, but this simulator's photo library is empty, so the import " +
                    "was not exercised. Add a photo (for example by dragging one onto the simulator) and run again."
            )
        }
        firstPhoto.tap()

        expect("1 / 7")
        expect("has not been reviewed")
        expect("NEXT PHOTO · COLUMN")

        element(containing: "Facade").tap()
        expect("WHAT WAS OBSERVED")
        expect("Photo quality: not reviewed yet")
    }
}
