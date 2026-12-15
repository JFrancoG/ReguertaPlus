import XCTest
final class ReguertaUITests: XCTestCase {
    private let enterButtonId = "auth.welcome.enterButton"
    private let registerButtonId = "auth.welcome.registerButton"
    private let authBackButtonId = "auth.header.backButton"
    private let emailFieldId = "auth.login.emailField"
    private let passwordFieldId = "auth.login.passwordField"
    private let recoverPasswordButtonId = "auth.login.recoverPasswordButton"
    private let signInButtonId = "auth.login.signInButton"
    private let registerEmailFieldId = "auth.register.emailField"
    private let registerPasswordFieldId = "auth.register.passwordField"
    private let registerRepeatPasswordFieldId = "auth.register.repeatPasswordField"
    private let registerCreateAccountButtonId = "auth.register.createAccountButton"
    private let recoverEmailFieldId = "auth.recoverPassword.emailField"
    private let recoverSendEmailButtonId = "auth.recoverPassword.sendEmailButton"
    private let menuButtonId = "home.topBar.menuButton"
    private let topBarTitleId = "reguerta.screenHeader.title"
    private let drawerCloseButtonId = "home.drawer.closeButton"
    private let drawerNavigationScrollId = "home.drawer.navigationScroll"
    private let newsDrawerItemId = "home.drawer.item.news"
    private let usersDrawerItemId = "home.drawer.item.users"
    private let myOrderButtonId = "home.module.myOrder"
    private let receivedOrdersButtonId = "home.module.receivedOrders"
    private let myOrderSearchFieldId = "myOrder.searchField"
    private let usersAddButtonId = "users.addButton"
    private let latestNewsTitleIdPrefix = "home.latestNews.article."
    private let latestNewsCardIdPrefix = "home.latestNews.articleCard."
    private let homeDashboardScrollId = "home.dashboard.scroll"
    private let latestNewsOverflowTargetId = "news_ui_testing_overflow_target"
    private let latestNewsExpectedIds = [
        "news_ui_testing_brief",
        "news_ui_testing_medium",
        "news_ui_testing_overflow_target"
    ]
    private let latestNewsMaxScrollAttempts = 4
    private let compactBottomSafetyMargin: CGFloat = 8
    private let deterministicNowMillis = "1778760000000"

    override func setUp() async throws {
        continueAfterFailure = false
        await MainActor.run {
            XCUIApplication().terminate()
        }
    }

    @MainActor func testUnauthorizedUserShowsRestrictedMode() throws {
        let app = configuredApp()
        let emailField = launchAndOpenLogin(app)
        emailField.tap()
        emailField.typeText("unknown@reguerta.app")
        let passwordField = app.secureTextFields[passwordFieldId]
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Password field not found")
        passwordField.tap()
        passwordField.typeText("test1234")
        app.buttons[signInButtonId].tap()
        XCTAssertTrue(app.staticTexts["Unauthorized user email"].waitForExistence(timeout: 5))
        dismissPasswordSavePromptIfNeeded(in: app)
        let signOutButton = app.buttons.matching(identifier: "Sign out").firstMatch
        XCTAssertTrue(signOutButton.waitForExistence(timeout: 5))
        signOutButton.tap()
        XCTAssertTrue(app.buttons["Enter the app"].waitForExistence(timeout: 5))
    }

    @MainActor func testPreAuthorizedProducerEntersHomeWithActionRowEnabled() throws {
        let app = configuredApp()
        let emailField = launchAndOpenLogin(app)
        emailField.tap()
        emailField.typeText("pablo.producer@reguerta.app")
        let passwordField = app.secureTextFields[passwordFieldId]
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Password field not found")
        passwordField.tap()
        passwordField.typeText("test1234")
        app.buttons[signInButtonId].tap()
        dismissPasswordSavePromptIfNeeded(in: app)
        let myOrderButton = app.buttons[myOrderButtonId]
        let receivedOrdersButton = app.buttons[receivedOrdersButtonId]
        XCTAssertTrue(myOrderButton.waitForExistence(timeout: 8), "My order button not found")
        XCTAssertTrue(receivedOrdersButton.waitForExistence(timeout: 3), "Received orders button not found")
        let enabledPredicate = NSPredicate(format: "isEnabled == true")
        expectation(for: enabledPredicate, evaluatedWith: myOrderButton)
        expectation(for: enabledPredicate, evaluatedWith: receivedOrdersButton)
        waitForExpectations(timeout: 5)

        XCTAssertTrue(myOrderButton.isEnabled, "My order should be enabled")
        XCTAssertTrue(receivedOrdersButton.isEnabled, "Received orders should be enabled")
    }

    @MainActor func testHomeShowsLatestNewsWithoutBottomObstruction() throws {
        let app = configuredApp()
        signInAsProducer(in: app)
        let homeDashboardScroll = app.scrollViews[homeDashboardScrollId]
        XCTAssertTrue(homeDashboardScroll.waitForExistence(timeout: 8), "Home dashboard scroll not found")
        for articleId in latestNewsExpectedIds {
            let title = app.staticTexts[latestNewsTitleId(for: articleId)]
            let card = app.otherElements[latestNewsCardId(for: articleId)]
            var materializationAttempts = 0
            while !title.exists || !card.exists, materializationAttempts < latestNewsMaxScrollAttempts {
                homeDashboardScroll.swipeUp()
                materializationAttempts += 1
            }
            XCTAssertTrue(title.exists, "Expected deterministic latest-news title \(articleId)")
            XCTAssertTrue(card.exists, "Expected deterministic latest-news card \(articleId)")
        }
        let targetTitle = app.staticTexts[latestNewsTitleId(for: latestNewsOverflowTargetId)]
        let targetCard = app.otherElements[latestNewsCardId(for: latestNewsOverflowTargetId)]
        XCTAssertTrue(targetTitle.waitForExistence(timeout: 3), "Overflow target title not found")
        XCTAssertTrue(targetCard.waitForExistence(timeout: 3), "Overflow target card not found")
        var scrollAttempts = 0
        var keepsBottomBreathingRoom = targetCard.frame.maxY <= app.frame.maxY - compactBottomSafetyMargin
        while !targetTitle.isHittable || !keepsBottomBreathingRoom,
              scrollAttempts < latestNewsMaxScrollAttempts {
            homeDashboardScroll.swipeUp()
            scrollAttempts += 1
            keepsBottomBreathingRoom = targetCard.frame.maxY <= app.frame.maxY - compactBottomSafetyMargin
        }

        if !targetTitle.isHittable || !keepsBottomBreathingRoom {
            let screenshot = XCTAttachment(screenshot: app.screenshot())
            screenshot.name = "P1-06 latest news overflow"
            screenshot.lifetime = .keepAlways
            add(screenshot)
            print(app.debugDescription)
        }

        XCTAssertTrue(targetTitle.isHittable, "Latest news overflow target should be visible and hittable")
        XCTAssertLessThanOrEqual(
            targetCard.frame.maxY,
            app.frame.maxY - compactBottomSafetyMargin,
            "Latest news overflow target should keep visible bottom breathing room"
        )
    }

    @MainActor func testMyOrderSearchBarStaysAboveBottomSafeArea() throws {
        let app = configuredApp()
        signInAsProducer(in: app)

        let myOrderButton = app.buttons[myOrderButtonId]
        let homeDashboardScroll = app.scrollViews[homeDashboardScrollId]
        XCTAssertTrue(waitForHittable(homeDashboardScroll, timeout: 5), "Home dashboard scroll not hittable")
        var scrollAttempts = 0
        while !myOrderButton.isHittable && scrollAttempts < latestNewsMaxScrollAttempts {
            homeDashboardScroll.swipeUp()
            scrollAttempts += 1
        }
        XCTAssertTrue(waitForHittable(myOrderButton, timeout: 5), "My order button not hittable")
        XCTAssertTrue(waitForEnabled(myOrderButton, timeout: 5), "My order button not enabled")
        myOrderButton.tap()

        let searchField = app.textFields[myOrderSearchFieldId]
        XCTAssertTrue(searchField.waitForExistence(timeout: 8), "My order search field not found")
        XCTAssertTrue(waitForHittable(searchField, timeout: 5), "My order search field not hittable")
        XCTAssertLessThanOrEqual(
            searchField.frame.maxY,
            app.frame.maxY - compactBottomSafetyMargin,
            "My order search field should not be covered by the bottom edge"
        )

        let product = app.staticTexts["Tomatoes"]
        XCTAssertTrue(product.waitForExistence(timeout: 5), "The search test needs a populated catalogue")

        searchField.tap()
        searchField.typeText("milk")
        let noMatches = app.staticTexts["No products match your search."]
        XCTAssertTrue(noMatches.waitForExistence(timeout: 5))
        XCTAssertLessThan(noMatches.frame.maxY, searchField.frame.minY)
        XCTAssertTrue(waitForNonExistence(product, timeout: 5))
        let clearButton = app.buttons["myOrder.searchClearButton"]
        XCTAssertTrue(clearButton.waitForExistence(timeout: 5), "My order clear-search button not found")
        XCTAssertGreaterThanOrEqual(clearButton.frame.width, 44, "Clear-search button must be at least 44 points wide")
        XCTAssertGreaterThanOrEqual(clearButton.frame.height, 44, "Clear-search button must be at least 44 points high")
        clearButton.tap()
        XCTAssertTrue(product.waitForExistence(timeout: 5), "Clearing search should restore the catalogue")
        XCTAssertTrue(waitForNonExistence(noMatches, timeout: 5))
    }

    @MainActor func testUsersAddButtonStaysAboveBottomSafeArea() throws {
        let app = configuredApp()
        signInAsAdmin(in: app)

        openDrawer(in: app)
        let usersDrawerItem = app.buttons[usersDrawerItemId]
        let drawerNavigationScroll = app.scrollViews[drawerNavigationScrollId]
        XCTAssertTrue(waitForHittable(drawerNavigationScroll, timeout: 5), "Drawer navigation scroll not hittable")
        var scrollAttempts = 0
        while !usersDrawerItem.isHittable && scrollAttempts < latestNewsMaxScrollAttempts {
            drawerNavigationScroll.swipeUp()
            scrollAttempts += 1
        }
        XCTAssertTrue(usersDrawerItem.exists, "Users drawer item not found")
        XCTAssertTrue(waitForHittable(usersDrawerItem, timeout: 5), "Users drawer item not hittable")
        usersDrawerItem.tap()

        let addButton = app.buttons[usersAddButtonId]
        XCTAssertTrue(addButton.waitForExistence(timeout: 8), "Users add button not found")
        XCTAssertTrue(waitForHittable(addButton, timeout: 5), "Users add button not hittable")
        XCTAssertLessThanOrEqual(
            addButton.frame.maxY,
            app.frame.maxY - compactBottomSafetyMargin,
            "Users add button should not be covered by the bottom edge"
        )
    }

    @MainActor func testDrawerNavigationOpensSelectedRoute() throws {
        let app = configuredApp()
        let emailField = launchAndOpenLogin(app)
        emailField.tap()
        emailField.typeText("pablo.producer@reguerta.app")

        let passwordField = app.secureTextFields[passwordFieldId]
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Password field not found")
        passwordField.tap()
        passwordField.typeText("test1234")

        app.buttons[signInButtonId].tap()
        dismissPasswordSavePromptIfNeeded(in: app)

        let menuButton = app.buttons[menuButtonId]
        XCTAssertTrue(menuButton.waitForExistence(timeout: 8), "Menu button not found")
        dismissPasswordSavePromptIfNeeded(in: app, timeout: 1)
        XCTAssertTrue(waitForHittable(menuButton, timeout: 5), "Menu button not hittable")
        menuButton.tap()

        let newsDrawerItem = app.buttons[newsDrawerItemId]
        XCTAssertTrue(newsDrawerItem.waitForExistence(timeout: 5), "News drawer item not found")
        XCTAssertTrue(waitForHittable(newsDrawerItem, timeout: 5), "News drawer item not hittable")
        newsDrawerItem.tap()

        let title = app.staticTexts[topBarTitleId]
        XCTAssertTrue(title.waitForExistence(timeout: 3), "Top bar title not found")
        XCTAssertEqual(title.label, "News")
    }

    @MainActor func testInvalidCredentialsShowsInlineErrorWithoutCrash() throws {
        let app = configuredApp()
        let emailField = launchAndOpenLogin(app)

        emailField.tap()
        emailField.typeText("ana.admin@reguerta.app")

        let passwordField = app.secureTextFields[passwordFieldId]
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Password field not found")
        passwordField.tap()
        passwordField.typeText("wrong123")
        let passwordValueBeforeSubmission = String(describing: passwordField.value)

        let signInButton = app.buttons[signInButtonId]
        XCTAssertTrue(waitForEnabled(signInButton, timeout: 3), "Sign in button was not enabled before submission")
        signInButton.tap()

        // The exact copy and VoiceOver custom content are covered by unit/AX contracts. XCUI waits for the
        // disabled submit state so this journey still proves that the invalid-credentials result reached the form.
        XCTAssertTrue(
            waitForDisabled(signInButton, label: "Sign in", timeout: 5),
            "Invalid credentials should disable the completed sign-in form"
        )
        XCTAssertEqual(emailField.value as? String, "ana.admin@reguerta.app", "Email input should remain visible")
        XCTAssertEqual(
            String(describing: passwordField.value),
            passwordValueBeforeSubmission,
            "Password input should remain visible"
        )
        XCTAssertTrue(signInButton.exists, "App should remain alive on invalid credentials")
    }

    @MainActor func testRegistrationRouteExposesStableControlsAndResetsDraftOnBack() throws {
        let app = configuredApp()
        app.launch()

        let registerButton = app.buttons[registerButtonId]
        XCTAssertTrue(registerButton.waitForExistence(timeout: 8), "Registration entry not found")
        registerButton.tap()

        let emailField = app.textFields[registerEmailFieldId]
        XCTAssertTrue(emailField.waitForExistence(timeout: 5), "Registration email field not found")
        XCTAssertTrue(app.secureTextFields[registerPasswordFieldId].exists, "Registration password field not found")
        XCTAssertTrue(
            app.secureTextFields[registerRepeatPasswordFieldId].exists,
            "Registration repeated-password field not found"
        )
        XCTAssertTrue(app.buttons[registerCreateAccountButtonId].exists, "Create-account button not found")

        let draftEmail = "draft.registration@example.com"
        emailField.tap()
        emailField.typeText(draftEmail)
        XCTAssertEqual(emailField.value as? String, draftEmail, "Registration draft was not entered")
        dismissKeyboardBeforeSubmitting(in: app)
        app.buttons[authBackButtonId].tap()

        XCTAssertTrue(registerButton.waitForExistence(timeout: 5), "Welcome registration entry did not return")
        registerButton.tap()
        let resetEmailField = app.textFields[registerEmailFieldId]
        XCTAssertTrue(resetEmailField.waitForExistence(timeout: 5), "Registration email field did not return")
        XCTAssertFalse(
            String(describing: resetEmailField.value).contains(draftEmail),
            "Registration draft was not reset"
        )
    }

    @MainActor func testRecoveryRouteExposesStableControlsAndResetsDraftOnBack() throws {
        let app = configuredApp()
        _ = launchAndOpenLogin(app)

        let recoverButton = app.buttons[recoverPasswordButtonId]
        XCTAssertTrue(recoverButton.waitForExistence(timeout: 5), "Password-recovery entry not found")
        recoverButton.tap()

        let emailField = app.textFields[recoverEmailFieldId]
        XCTAssertTrue(emailField.waitForExistence(timeout: 5), "Recovery email field not found")
        XCTAssertTrue(app.buttons[recoverSendEmailButtonId].exists, "Recovery send-email button not found")

        let draftEmail = "draft.recovery@example.com"
        emailField.tap()
        emailField.typeText(draftEmail)
        XCTAssertEqual(emailField.value as? String, draftEmail, "Recovery draft was not entered")
        dismissKeyboardBeforeSubmitting(in: app)
        app.buttons[authBackButtonId].tap()

        XCTAssertTrue(recoverButton.waitForExistence(timeout: 5), "Login recovery entry did not return")
        recoverButton.tap()
        let resetEmailField = app.textFields[recoverEmailFieldId]
        XCTAssertTrue(resetEmailField.waitForExistence(timeout: 5), "Recovery email field did not return")
        XCTAssertFalse(String(describing: resetEmailField.value).contains(draftEmail), "Recovery draft was not reset")
    }

    @MainActor func testLaunchPerformance() throws {
        measure(metrics: [XCTApplicationLaunchMetric()]) {
            configuredApp().launch()
        }
    }
}

extension ReguertaUITests {
    @MainActor func configuredApp() -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments += [
            "-AppleLanguages", "(en)",
            "-AppleLocale", "en_US",
            "-skipSplash",
            "-useMockAuth",
            "-useMockProductData",
            "-reguerta_dev_time_machine.override_now_millis", deterministicNowMillis
        ]
        return app
    }

    func latestNewsTitleId(for articleId: String) -> String {
        "\(latestNewsTitleIdPrefix)\(articleId).title"
    }

    func latestNewsCardId(for articleId: String) -> String {
        "\(latestNewsCardIdPrefix)\(articleId)"
    }

    @MainActor func signInAsProducer(in app: XCUIApplication) {
        signIn(email: "pablo.producer@reguerta.app", in: app)
        XCTAssertTrue(app.buttons[menuButtonId].waitForExistence(timeout: 8), "Home did not load")
    }

    @MainActor func signInAsAdmin(in app: XCUIApplication) {
        signIn(email: "ana.admin@reguerta.app", in: app)
        XCTAssertTrue(app.buttons[menuButtonId].waitForExistence(timeout: 8), "Home did not load")
    }

    @MainActor func signIn(email: String, in app: XCUIApplication) {
        let emailField = launchAndOpenLogin(app)
        emailField.tap()
        emailField.typeText(email)

        let passwordField = app.secureTextFields[passwordFieldId]
        XCTAssertTrue(passwordField.waitForExistence(timeout: 5), "Password field not found")
        passwordField.tap()
        passwordField.typeText("test1234")

        tapSignInButton(in: app)
        dismissPasswordSavePromptIfNeeded(in: app)
    }

    @MainActor func tapSignInButton(in app: XCUIApplication) {
        dismissKeyboardBeforeSubmitting(in: app)
        let signInButton = app.buttons[signInButtonId]
        if !waitForHittable(signInButton, timeout: 1) {
            app.scrollViews.firstMatch.swipeUp()
        }
        XCTAssertTrue(waitForHittable(signInButton, timeout: 5), "Sign in button not hittable")
        signInButton.tap()
    }

    @MainActor func dismissKeyboardBeforeSubmitting(in app: XCUIApplication) {
        let keyboard = app.keyboards.firstMatch
        guard keyboard.exists else { return }

        let returnKey = keyboard.buttons["Return"]
        if returnKey.exists {
            returnKey.tap()
        } else {
            keyboard.swipeDown()
        }
        XCTAssertTrue(waitForNonExistence(keyboard, timeout: 3), "Keyboard did not dismiss before sign in")
    }

    @MainActor func openDrawer(in app: XCUIApplication) {
        let menuButton = app.buttons[menuButtonId]
        XCTAssertTrue(menuButton.waitForExistence(timeout: 8), "Menu button not found")
        dismissPasswordSavePromptIfNeeded(in: app, timeout: 1)
        XCTAssertTrue(waitForHittable(menuButton, timeout: 5), "Menu button not hittable")
        menuButton.tap()

        let closeButton = app.buttons[drawerCloseButtonId]
        if !waitForHittable(closeButton, timeout: 2) {
            dismissPasswordSavePromptIfNeeded(in: app, timeout: 1)
            XCTAssertTrue(waitForHittable(menuButton, timeout: 3), "Menu button not hittable after prompt dismissal")
            menuButton.tap()
        }
        XCTAssertTrue(waitForHittable(closeButton, timeout: 5), "Drawer did not open")
    }

    @MainActor func waitForHittable(_ element: XCUIElement, timeout: TimeInterval) -> Bool {
        let predicate = NSPredicate(format: "isHittable == true")
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element)
        return XCTWaiter.wait(for: [expectation], timeout: timeout) == .completed
    }

    @MainActor func waitForEnabled(_ element: XCUIElement, timeout: TimeInterval) -> Bool {
        let predicate = NSPredicate(format: "isEnabled == true")
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element)
        return XCTWaiter.wait(for: [expectation], timeout: timeout) == .completed
    }

    @MainActor func waitForDisabled(_ element: XCUIElement, label: String, timeout: TimeInterval) -> Bool {
        let predicate = NSPredicate(format: "isEnabled == false AND label == %@", label)
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element)
        return XCTWaiter.wait(for: [expectation], timeout: timeout) == .completed
    }

    @MainActor func waitForNonExistence(_ element: XCUIElement, timeout: TimeInterval) -> Bool {
        let predicate = NSPredicate(format: "exists == false")
        let expectation = XCTNSPredicateExpectation(predicate: predicate, object: element)
        return XCTWaiter.wait(for: [expectation], timeout: timeout) == .completed
    }

    @MainActor func dismissPasswordSavePromptIfNeeded(in app: XCUIApplication, timeout: TimeInterval = 2) {
        for title in ["Not Now", "Ahora no"] {
            let button = app.buttons[title]
            if button.waitForExistence(timeout: timeout) {
                button.tap()
                return
            }
        }

        let springboard = XCUIApplication(bundleIdentifier: "com.apple.springboard")
        for title in ["Not Now", "Ahora no"] {
            let button = springboard.buttons[title]
            if button.waitForExistence(timeout: timeout) {
                button.tap()
                return
            }
        }
    }

    @MainActor func launchAndOpenLogin(_ app: XCUIApplication) -> XCUIElement {
        app.launch()

        let enterButton = app.buttons[enterButtonId]
        if enterButton.waitForExistence(timeout: 8) {
            enterButton.tap()
        }

        let emailField = app.textFields[emailFieldId]
        XCTAssertTrue(emailField.waitForExistence(timeout: 12), "Email field not found")
        return emailField
    }
}
