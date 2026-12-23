import XCTest

final class RejectedCartUITests: XCTestCase {
    @MainActor
    func testRejection() {
        let app = XCUIApplication()
        app.launch()
        let rejection = app.descendants(matching: .any)["myOrder.rejected"]
        XCTAssertTrue(rejection.waitForExistence(timeout: 10))
        XCTAssertTrue(rejection.label.contains("Compra rechazada"))
        XCTAssertTrue(rejection.label.contains("0,00 €"))
        XCTAssertFalse(app.debugDescription.contains("2,50"))
        XCTAssertFalse(app.buttons["myOrder.checkoutButton"].exists)
    }
}
