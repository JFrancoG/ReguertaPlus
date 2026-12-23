import FirebaseAuth
import FirebaseCore
import SwiftUI

#if DEBUG
#error("W01 requires Release")
#endif

@main
struct W01App: App {
    var body: some Scene {
        WindowGroup { W01View() }
    }
}

private struct Login: Decodable {
    let trial: String
    let uid: String
    let email: String
    let member: String
    let eco: String?
    let dark: Bool?
}

private struct TrialRow: Codable, Equatable {
    let product: String
    let units: Int
}

private struct Pending: Codable {
    let trial: String
    let uid: String
    let cartId: String
    let cycle: String
    let cart: [TrialRow]
    let eco: String
    let dark: Bool?
}

private enum TrialFailure: Error {
    case identity
    case evidence
}

@MainActor
private struct W01View: View {
    @State private var message = "Preparando sesión…"
    @State private var graph: ReguertaAppEnvironment?
    @State private var appearance: ColorScheme = .light
    @State private var locked = false
    private let expected = [
        TrialRow(product: "newfarmapple", units: 1),
        TrialRow(product: "w01pear", units: 2),
        TrialRow(product: "w01basket", units: 1)
    ]
    @State private var rejected = false
    @State private var email = ""
    @State private var password = ""
    @State private var credentials: Login?
    @State private var stage = "start"
    @State private var started = false
    private let folder = URL.applicationSupportDirectory
    private var record: URL { folder.appendingPathComponent("w01.json") }
    private var input: URL { URL.temporaryDirectory.appendingPathComponent("w01-input.json") }

    var body: some View {
        let tokens = appearance == .dark ? ReguertaDesignTokens.dark : .light
        ReguertaTheme {
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(tokens.colors.surfacePrimary.ignoresSafeArea())
        }
            .environment(\.colorScheme, appearance)
            .preferredColorScheme(appearance)
    }

    private var content: some View {
        VStack(spacing: 8) {
            if graph != nil, !locked {
                Button("W01 · DEVELOP · Cambiar tema") {
                    appearance = appearance == .dark ? .light : .dark
                }
                .font(.caption)
            } else {
                Text("W01 · DEVELOP").font(.caption)
            }
            if rejected {
                RejectedCartView(productName: "Manzana de ensayo")
            } else if let login = credentials {
                AuthLoginRouteView(
                    email: $email, password: $password, emailErrorKey: nil, passwordErrorKey: nil,
                    isLoading: false,
                    canSubmit: email == login.email &&
                        isValidNormalizedAccessEmailInput(email) && isValidAccessPassword(password),
                    tokens: appearance == .dark ? .dark : .light,
                    onBack: {}, onOpenRecovery: {},
                    onSubmit: {
                        guard credentials != nil, email == login.email else { return }
                        let secret = password
                        credentials = nil
                        password = ""
                        Task { await signIn(login, secret: secret) }
                    }
                )
                .padding()
            } else {
                Text(message).multilineTextAlignment(.center)
            }
            if let graph, !locked {
                HomeShellView(
                    rootViewModel: graph.accessRootViewModel,
                    sessionViewModel: graph.sessionViewModel,
                    tokens: appearance == .dark ? .dark : .light,
                    loadNewsImageData: graph.loadNewsImageData
                )
                .reguertaAppEnvironment(graph)
                .onChange(of: graph.sessionViewModel.mode) { previous, current in
                    graph.accessRootViewModel.handleSessionModeChange(from: previous, to: current)
                }
            }
        }
        .task {
            guard !started else { return }
            started = true
            await start()
        }
    }

    private func show(_ text: String, _ event: String) {
        message = text
        try? Data(event.utf8).write(to: URL.temporaryDirectory.appendingPathComponent("w01-state"), options: .atomic)
    }

    private func signIn(_ login: Login, secret: String) async {
        do {
            show("Verificando la sesión…", "auth")
            let provider = FirebaseAuthSessionProvider()
            guard case .success(let user) = await provider.signIn(email: login.email, password: secret),
                  user.uid == login.uid, Auth.auth().currentUser?.isEmailVerified == true,
                  let app = FirebaseApp.app(),
                  let url = URL(string: "https://europe-west1-reguerta-9f27f.cloudfunctions.net") else {
                throw TrialFailure.identity
            }
            stage = "authorization"
            let repository = FirestoreMemberRepository(firebaseAppName: app.name)
            let client = AuthenticatedFirebaseFunctionsClient(baseURL: url, tokenProvider: provider)
            let resolver = ResolveAuthorizedSessionUseCase(
                repository: repository, resolver: FirebaseAuthorizedMemberResolver(client: client)
            )
            let result = try await resolver.execute(authPrincipal: user, requestedEnvironment: .develop)
            guard case .authorized(let member, .develop) = result, member.id == login.member,
                  member.roles.contains(.member) else { throw TrialFailure.identity }
            stage = "directory"
            let members = try await repository.members(visibleTo: member, environment: .develop)
            let byID = Dictionary(members.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
            stage = "catalog"
            let products = try await FirestoreProductRepository(firebaseAppName: app.name)
                .allProducts(environment: .develop)
            let parity = producerParityForISOWeek(nowMillis: 1_799_496_000_000)
            let catalog = products.filter {
                $0.isVisibleInOrdering && byID[$0.vendorId].isVisibleForOrdering &&
                    $0.matchesCurrentProducerWeek(membersById: byID, currentWeekParity: parity)
            }
            guard !catalog.isEmpty, !members.isEmpty,
                  !products.contains(where: { ["newfarmapple", "w01pear", "w01basket", "w01visual"].contains($0.id) }),
                  Auth.auth().currentUser?.uid == login.uid else { throw TrialFailure.evidence }
            mountCart(login: login, member: member, members: members, catalog: catalog)
            show("Socio · \(catalog.count) productos · Ensayo de ecocesta", "catalog \(catalog.count)")
        } catch {
            FirebaseAuthSessionProvider().signOut()
            if stage == "start" { credentials = login }
            show("Acceso detenido. No se ha enviado ninguna compra.", "blocked " + stage)
        }
    }

    private func mountCart(
        login: Login,
        member: Member,
        members: [Member],
        catalog: [Product]
    ) {
        guard let uid = member.authUid else { return }
        let choice = login.eco ?? "pickup"
        let items = [
            trialProduct(expected[0], name: "Manzana de ensayo", price: 2.5),
            trialProduct(expected[1], name: "Pera de ensayo", price: 1.25),
            trialProduct(expected[2], name: "Ecocesta de ensayo", price: 12),
            trialProduct(TrialRow(product: "w01visual", units: 1), name: "Uva de ensayo", price: 1)
        ]
        let clock = DevelopmentTimeMachine(defaults: nil, initialOverrideNowMillis: 1_799_496_000_000)
        let environment = ReguertaAppEnvironment.preview(
            developmentTimeMachine: clock,
            trialMembers: members.map { $0.id == member.id ? member : $0 },
            trialProducts: items + catalog
        )
        let session = environment.sessionViewModel
        session.mode = .authorized(AuthorizedSession(
            principal: AuthPrincipal(uid: uid, email: email), authenticatedMember: member,
            member: member, members: members, environment: .develop
        ))
        let root = environment.accessRootViewModel
        root.handleSessionModeChange(from: .signedOut, to: session.mode)
        let model = root.myOrderViewModel
        model.developCheckout = { request in
            guard !locked else { return }
            let quantities = Dictionary(uniqueKeysWithValues: expected.map { ($0.product, $0.units) })
            guard request.selectedQuantities["w01visual"] == nil else {
                show("Retira la uva de ensayo antes de finalizar.", "preview")
                return
            }
            guard request.currentMember?.authUid == uid, request.weekKey == "2027-W01",
                  request.selectedQuantities == quantities,
                  request.selectedEcoBasketOptions == ["w01basket": choice] else {
                let option = choice == "no_pickup" ? "No recoger" : "Recoger"
                show("Añade una manzana, dos peras y una ecocesta con «\(option)»", "invalid")
                return
            }
            locked = true
            let order = Pending(
                trial: login.trial, uid: uid, cartId: UUID().uuidString,
                cycle: request.weekKey, cart: expected, eco: choice, dark: appearance == .dark
            )
            Task { await submit(order) }
        }
        graph = environment
    }

    private func trialProduct(_ row: TrialRow, name: String, price: Double) -> Product {
        Product(
            id: row.product, vendorId: "farm", companyName: "00 · Ensayo",
            name: name, description: "", productImageUrl: nil, price: price, pricingMode: .fixed,
            unitName: "unidad", unitAbbreviation: "ud", unitPlural: "unidades", unitQty: 1,
            packContainerName: nil, packContainerAbbreviation: nil, packContainerPlural: nil,
            packContainerQty: nil, isAvailable: true, stockMode: .finite, stockQty: Double(row.units),
            isEcoBasket: row.product == "w01basket", isCommonPurchase: false, commonPurchaseType: nil,
            archived: false, createdAtMillis: 0, updatedAtMillis: 0
        )
    }

    private func start() async {
        guard Bundle.main.bundleIdentifier == "com.plusprojects.Reguerta.w01rc",
              SessionEnvironment.applicationBase == .develop else { return }
        if FirebaseApp.app() == nil { FirebaseApp.configure() }
        guard FirebaseApp.app()?.options.projectID == "reguerta-9f27f" else { return }
        let provider = FirebaseAuthSessionProvider()
        do {
            try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            if FileManager.default.fileExists(atPath: record.path) {
                let order = try JSONDecoder().decode(Pending.self, from: Data(contentsOf: record))
                appearance = (order.dark ?? (order.eco == "no_pickup")) ? .dark : .light
                show("Recuperando tu compra…", "restore")
                guard case .active(let user) = await provider.refreshCurrentSession(), user.uid == order.uid else {
                    throw TrialFailure.identity
                }
                guard order.cycle == "2027-W01", order.cart == expected,
                      ["pickup", "no_pickup"].contains(order.eco) else {
                    throw TrialFailure.evidence
                }
                try await request(order, lookup: true)
                return
            }
            let data = try Data(contentsOf: input)
            try FileManager.default.removeItem(at: input)
            let login = try JSONDecoder().decode(Login.self, from: data)
            guard ["pickup", "no_pickup"].contains(login.eco ?? "pickup"),
                  login.uid.wholeMatch(of: /[A-Za-z0-9_-]{1,100}/) != nil,
                  login.trial.wholeMatch(of: /trial-[a-f0-9]{32}/) != nil else { throw TrialFailure.identity }
            appearance = (login.dark ?? (login.eco == "no_pickup")) ? .dark : .light
            email = login.email
            credentials = login
            show("Acceso de ensayo", "login")
        } catch {
            show("Sin confirmar. No repitas el pedido.", "blocked")
        }
    }

    /// Save before sending. Subsequent launches can only read this cart.
    private func submit(_ order: Pending) async {
        do {
            guard !FileManager.default.fileExists(atPath: record.path) else { throw TrialFailure.evidence }
            try JSONEncoder().encode(order).write(to: record, options: [.atomic, .completeFileProtection])
            show("Enviando compra…", "submitting")
            try await request(order, lookup: false)
        } catch {
            show("Compra pendiente de confirmación", "unconfirmed")
        }
    }

    private func request(_ order: Pending, lookup: Bool) async throws {
        let operation = lookup ? "lookupW01Develop" : "checkoutW01Develop"
        let base = "https://europe-west1-reguerta-9f27f.cloudfunctions.net/"
        guard let url = URL(string: base + operation) else { throw TrialFailure.evidence }
        let provider = FirebaseAuthSessionProvider()
        let token = try await provider.validIDToken(forcingRefresh: true)
        guard let current = Auth.auth().currentUser, current.uid == order.uid,
              current.isEmailVerified else { throw TrialFailure.identity }
        var body: [String: Any] = ["trial": order.trial, "cartId": order.cartId]
        if !lookup {
            body["cart"] = order.cart.map { ["product": $0.product, "units": $0.units] as [String: Any] }
            body["eco"] = order.eco
        }
        var call = URLRequest(url: url, cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 25)
        call.httpMethod = "POST"
        call.setValue("Bearer " + token, forHTTPHeaderField: "Authorization")
        call.setValue("application/json", forHTTPHeaderField: "Content-Type")
        call.httpBody = try JSONSerialization.data(withJSONObject: body)
        let client = URLSession(configuration: .ephemeral)
        defer { client.finishTasksAndInvalidate() }
        let (bytes, response) = try await client.data(for: call)
        guard let http = response as? HTTPURLResponse, Auth.auth().currentUser?.uid == order.uid else {
            throw TrialFailure.identity
        }
        if http.statusCode == 202 {
            show("Compra pendiente de confirmación", operation + " 202 " + order.cartId)
            if lookup {
                try await Task.sleep(for: .seconds(4))
                try await request(order, lookup: true)
            }
            return
        }
        guard lookup, http.statusCode == 200 else {
            show("Sin confirmar. No repitas el pedido.", operation + " " + String(http.statusCode))
            return
        }
        try finish(order, bytes: bytes, provider: provider)
    }
}

private extension W01View {
    func finish(_ order: Pending, bytes: Data, provider: FirebaseAuthSessionProvider) throws {
        let answer = try JSONDecoder().decode([String: String].self, from: bytes)
        let waiver = order.eco == "no_pickup"
        let recipe = waiver ? "w01-waiver-v1" : "w01-pickup-v1"
        guard answer["trial"] == order.trial, answer["cartId"] == order.cartId,
              answer["cycle"] == "2027-W01", answer["buyer"] == "buyerios",
              let verdict = answer["outcome"], ["sold-out", "accepted"].contains(verdict),
              answer["recipe"] == recipe, answer["eco"] == order.eco,
              answer["totalCents"] == (verdict == "accepted" ? "1700" : "0") else {
            throw TrialFailure.evidence
        }
        guard provider.signOut() else { throw TrialFailure.identity }
        try FileManager.default.removeItem(at: record)
        rejected = verdict == "sold-out"
        graph = nil
        let basket = waiver ? "Ecocesta sin recoger · 12,00 € incluidos" : "1 ecocesta"
        let text = rejected ? "" : "Compra confirmada · 17,00 € · 1 manzana, 2 peras · \(basket)"
        show(text, "lookupW01Develop 200 " + order.cartId + " " + verdict + " " + order.eco + " signed-out")
    }
}
