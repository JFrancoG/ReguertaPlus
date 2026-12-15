import XCTest

final class CoverageRehearsalUITests: XCTestCase {
    @MainActor func testLocalMemberAcceptsCoverage() throws {
        try XCTSkipUnless(
            ProcessInfo.processInfo.environment["COVERAGE_REHEARSAL"] == "1",
            "Opt-in Auth/Firestore rehearsal"
        )
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = [
            "-coverageRehearsal", "-AppleLanguages", "(en)", "-AppleLocale", "en_US",
            "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryL"
        ]
        app.launch()
        let email = app.textFields["coverage.email"]
        XCTAssertTrue(email.waitForExistence(timeout: 10))
        email.tap()
        email.typeText("d@example.test")
        let password = app.secureTextFields["coverage.password"]
        password.tap()
        password.typeText("local-fixture-password")
        let signIn = app.buttons["coverage.signIn"]
        signIn.tap()
        XCTAssertTrue(signIn.waitForNonExistence(timeout: 15), app.debugDescription)
        let row = app.buttons.matching(NSPredicate(
            format: "identifier BEGINSWITH %@",
            "coverage.notification."
        )).firstMatch
        revealFromOverview(row, in: app)
        row.tap()
        app.navigationBars.buttons.element(boundBy: 0).tap()
        let remaining = app.buttons["coverage.case.native-next-delivery"]
        revealFromOverview(remaining, in: app)
        revealFromOverview(row, in: app)
        row.tap()
        let accept = app.buttons["coverage.action.accept"]
        for _ in 0..<6 where !accept.isHittable {
            app.swipeUp()
        }
        XCTAssertTrue(accept.waitForExistence(timeout: 5), app.debugDescription)
        accept.tap()
        app.buttons["coverage.confirm"].tap()
        let accepted = app.staticTexts["coverage.status"]
        expectation(for: NSPredicate(format: "label == %@", "Coverage accepted"), evaluatedWith: accepted)
        waitForExpectations(timeout: 10)
        XCTAssertFalse(app.buttons["coverage.action.accept"].exists)
        XCTAssertFalse(app.staticTexts["coverage.failure"].exists)
        app.navigationBars.buttons.element(boundBy: 0).tap()
        revealFromOverview(remaining, in: app)
    }

    @MainActor func testLocalEarnedCreditAtAccessibilitySize() throws {
        try XCTSkipUnless(
            ProcessInfo.processInfo.environment["COVERAGE_CREDIT_REHEARSAL"] == "1",
            "Opt-in completed delivery fixture"
        )
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = [
            "-coverageRehearsal", "-AppleLanguages", "(en)", "-AppleLocale", "en_US",
            "-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXXXL"
        ]
        app.launch()
        let email = app.textFields["coverage.email"]
        XCTAssertTrue(email.waitForExistence(timeout: 10))
        email.tap()
        email.typeText("e@example.test")
        let password = app.secureTextFields["coverage.password"]
        password.tap()
        password.typeText("local-fixture-password")
        let signIn = app.buttons["coverage.signIn"]
        for _ in 0..<5 where !signIn.isHittable {
            app.swipeUp()
        }
        signIn.tap()
        XCTAssertTrue(signIn.waitForNonExistence(timeout: 15), app.debugDescription)
        let credit = app.staticTexts["Pending credit"]
        for _ in 0..<8 where !credit.isHittable {
            app.swipeUp()
        }
        XCTAssertTrue(credit.isHittable, app.debugDescription)
        let attachment = XCTAttachment(screenshot: app.screenshot())
        attachment.name = "HU084 local earned credit AX5"
        attachment.lifetime = .keepAlways
        add(attachment)

        let back = app.navigationBars.buttons["coverage.signOut"]
        XCTAssertTrue(back.isHittable, app.debugDescription)
        XCTAssertEqual(back.label, "Back to rehearsal sign-in")
        back.tap()
        XCTAssertTrue(email.waitForExistence(timeout: 10), app.debugDescription)
        XCTAssertFalse(credit.exists)
    }

    @MainActor private func revealFromOverview(_ element: XCUIElement, in app: XCUIApplication) {
        for _ in 0..<6 where !element.isHittable {
            app.swipeDown()
        }
        for _ in 0..<6 where !element.isHittable {
            app.swipeUp()
        }
        XCTAssertTrue(element.isHittable, app.debugDescription)
    }
}
