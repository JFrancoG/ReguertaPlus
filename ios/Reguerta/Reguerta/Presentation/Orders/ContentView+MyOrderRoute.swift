import SwiftUI

struct MyOrderProducerGroup: Identifiable {
    let vendorId: String
    let companyName: String
    let products: [Product]
    let hasCommonPurchase: Bool
    let isCommittedEcoBasketProducer: Bool
    let isCommonPurchasesGroup: Bool

    var id: String { vendorId }

    var sortPriority: Int {
        if isCommittedEcoBasketProducer { return 0 }
        if isCommonPurchasesGroup { return 1 }
        if hasCommonPurchase { return 2 }
        return 3
    }
}

enum MyOrderCheckoutAlert: Identifiable {
    case missingCommitments([String])
    case exceededCommitments([String])
    case incompatibleCommitments([String])
    case ecoBasketPriceMismatch
    case submitFailed
    case readyToSubmit(total: Double, noPickupEcoBaskets: Int)

    var id: String {
        switch self {
        case .missingCommitments(let names):
            return "missing:\(names.joined(separator: ","))"
        case .exceededCommitments(let names):
            return "exceeded:\(names.joined(separator: ","))"
        case .incompatibleCommitments(let names):
            return "incompatible:\(names.joined(separator: ","))"
        case .ecoBasketPriceMismatch:
            return "ecoBasketPriceMismatch"
        case .submitFailed:
            return "submitFailed"
        case .readyToSubmit(let total, let noPickupEcoBaskets):
            return "ready:\(total):\(noPickupEcoBaskets)"
        }
    }
}

enum MyOrderPreviousOrderState: Equatable, Sendable {
    case loading
    case loaded(MyOrderPreviousOrderSnapshot)
    case empty
    case error

    var isLoaded: Bool {
        if case .loaded = self {
            return true
        }
        return false
    }
}

struct MyOrderRouteView: View {
    let tokens: ReguertaDesignTokens
    let viewModel: MyOrderRouteViewModel
    let context: MyOrderRouteContext
    let cartOpenRequests: Int
    let onCartUnitsChange: (Int) -> Void
    let onReadOnlyModeChange: (Bool) -> Void
    let onCheckoutSuccessAcknowledge: () -> Void

    @Environment(\.locale) var locale
    @Environment(\.reguertaMotionPolicy) var motionPolicy

    var presentationLocale: Locale {
        reguertaPresentationLocale(fallback: locale)
    }

    var body: some View {
        GeometryReader { proxy in
            let bottomInset = proxy.safeAreaInsets.bottom
            routeContent
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if shouldShowSearchOverlay {
                        searchOverlay.padding(.bottom, bottomInset)
                    }
                }
                .overlay {
                    cartOverlayLayer(bottomInset: bottomInset)
                }
                .ignoresSafeArea(.container, edges: viewModel.isReadOnlyMode ? [] : .bottom)
        }
        .task(id: context.identity) {
            var current = context
            while !Task.isCancelled {
                current.nowMillis = viewModel.nowMillisProvider()
                let now = Date(timeIntervalSince1970: TimeInterval(current.nowMillis) / 1_000)
                guard let day = BusinessCalendar.make().dateInterval(of: .day, for: now) else { return }
                await viewModel.appear(context: current)
                guard !Task.isCancelled else { return }
                onCartUnitsChange(viewModel.selectedUnits)
                onReadOnlyModeChange(viewModel.isReadOnlyMode)
                let updated = Date(timeIntervalSince1970: TimeInterval(viewModel.nowMillisProvider()) / 1_000)
                try? await Task.sleep(for: .seconds(max(0, day.end.timeIntervalSince(updated))))
            }
        }
        .onChange(of: viewModel.selectedUnits) { _, units in
            onCartUnitsChange(units)
        }
        .onChange(of: viewModel.isReadOnlyMode) { _, isReadOnly in
            onReadOnlyModeChange(isReadOnly)
        }
        .onChange(of: cartOpenRequests) { _, newValue in
            withAnimation(myOrderCartOverlayAnimation) {
                viewModel.handleCartOpenRequest(newValue)
            }
        }
        .onDisappear {
            viewModel.resetCartOverlayForRouteEntry()
        }
    }
}

extension MyOrderRouteView {
    var myOrderCartOverlayAnimation: Animation? {
        motionPolicy.materialAnimation(.easeInOut(duration: tokens.motion.standardDuration))
    }
}

private extension MyOrderRouteView {
    var shouldShowSearchOverlay: Bool {
        !viewModel.isReadOnlyMode && !viewModel.isCartVisible && !viewModel.context.isLoading
    }

    @ViewBuilder
    var routeContent: some View {
        if viewModel.consultaWindow.isProducerDay {
            Text(LocalizedStringKey(AccessL10nKey.myOrderProducerDay))
                .multilineTextAlignment(.center)
                .padding()
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if viewModel.isReadOnlyMode {
            readOnlyOrderContent
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        } else {
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                if viewModel.context.isLoading {
                    loadingState
                } else if viewModel.groupedProducts.isEmpty {
                    emptyState
                } else {
                    productsList
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
    }

    @ViewBuilder
    func cartOverlayLayer(bottomInset: CGFloat) -> some View {
        let isCartVisible = viewModel.isCartVisible
        let hiddenCartOverlayPadding = tokens.spacing.xxl

        if !viewModel.isReadOnlyMode {
            ZStack(alignment: .bottom) {
                Color.black.opacity(viewModel.isCartVisible ? 0.22 : 0)
                    .ignoresSafeArea()
                    .onTapGesture {
                        withAnimation(myOrderCartOverlayAnimation) {
                            viewModel.closeCartOverlay()
                        }
                    }

                cartOverlay(bottomInset: bottomInset)
                    .visualEffect { content, geometry in
                        content.offset(
                            x: isCartVisible ? 0 : geometry.size.width + hiddenCartOverlayPadding
                        )
                    }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottom)
            .allowsHitTesting(viewModel.isCartVisible)
            .accessibilityHidden(!viewModel.isCartVisible)
            .animation(myOrderCartOverlayAnimation, value: viewModel.isCartVisible)
        }
    }
}
