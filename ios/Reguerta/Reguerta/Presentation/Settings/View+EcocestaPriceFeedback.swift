import SwiftUI

extension View {
    @MainActor
    func ecocestaPriceFeedback(
        _ notice: EcocestaPriceSettingsState.Notice?,
        onAcknowledge: @escaping (EcocestaPriceSettingsState.Notice) async -> Void
    ) -> some View {
        modifier(EcocestaPriceFeedbackModifier(notice: notice, onAcknowledge: onAcknowledge))
    }
}

private struct EcocestaPriceFeedbackModifier: ViewModifier {
    typealias Notice = EcocestaPriceSettingsState.Notice

    let notice: Notice?
    let onAcknowledge: (Notice) async -> Void
    @State private var acknowledgedNotice: Notice?

    func body(content: Content) -> some View {
        content
            .allowsHitTesting(notice == nil)
            .disabled(notice != nil)
            .accessibilityHidden(notice != nil)
            .fullScreenCover(isPresented: isPresented, onDismiss: finishAcknowledgment) {
                if let notice {
                    reguertaDialog(
                        type: notice.type,
                        title: l10n(notice.title),
                        message: notice.message,
                        primaryAction: ReguertaDialogAction(title: l10n(AccessL10nKey.commonAccept)) {
                            guard acknowledgedNotice == nil else { return }
                            acknowledgedNotice = notice
                        },
                        keepsContentInsideSafeArea: true
                    )
                    .presentationBackground(.clear)
                    .interactiveDismissDisabled()
                }
            }
    }

    private var isPresented: Binding<Bool> {
        Binding(get: { notice != nil && acknowledgedNotice == nil }, set: { _ in })
    }

    private func finishAcknowledgment() {
        guard let acknowledgedNotice else { return }
        Task {
            await onAcknowledge(acknowledgedNotice)
            self.acknowledgedNotice = nil
        }
    }
}

private extension EcocestaPriceSettingsState.Notice {
    var type: ReguertaDialogType {
        switch self {
        case .saved: .info
        case .failed: .error
        }
    }

    var title: String {
        switch self {
        case .saved: "settings.ecocesta_price.saved"
        case .failed: "settings.ecocesta_price.save_failed"
        }
    }

    var message: String {
        switch self {
        case .saved(let change):
            l10n(
                "settings.ecocesta_price.saved_message",
                (Double(change.priceCents) / 100).euroCurrencyText(locale: reguertaPresentationLocale()),
                ecocestaWeekLabel(change.weekKey)
            )
        case .failed(.weekAlreadyOpen):
            l10n("settings.ecocesta_price.week_open")
        case .failed(.incompatibleLegacyPrices):
            l10n("settings.ecocesta_price.conflicting_prices")
        case .failed(.invalidSchedule), .failed(.unavailable):
            l10n(AccessL10nKey.productsFailureRetryMessage)
        }
    }
}

func ecocestaWeekLabel(_ weekKey: String) -> String {
    guard let year = Int(weekKey.prefix(4)), let week = Int(weekKey.suffix(2)) else { return weekKey }
    return l10n("settings.ecocesta_price.week_label", week, String(year))
}
