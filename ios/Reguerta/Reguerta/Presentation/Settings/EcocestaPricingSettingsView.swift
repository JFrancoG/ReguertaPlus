import SwiftUI

struct EcocestaPricingSettingsView: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.locale) private var locale
    @ScaledMetric(relativeTo: .body) private var compactSheetHeight: CGFloat = 216
    @ScaledMetric(relativeTo: .body) private var emptySheetHeight: CGFloat = 152
    let tokens: ReguertaDesignTokens
    @Binding var settings: EcocestaPriceSettingsState
    let onLoad: () async -> Void
    let onSave: () async -> Void
    let onDismissNotice: () async -> Void

    var body: some View {
        VStack(spacing: 0) {
            sheetHeader
            ScrollView {
                VStack(alignment: .leading, spacing: tokens.spacing.md) {
                    formContent
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, tokens.spacing.lg)
                .padding(.vertical, tokens.spacing.sm)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
        }
        .presentationDetents(sheetDetents)
        .presentationBackground(tokens.colors.surfacePrimary)
        .interactiveDismissDisabled(settings.isSaving || settings.notice != nil)
        .ecocestaPriceFeedback(settings.notice) { notice in
            await onDismissNotice()
            if case .saved = notice {
                dismiss()
            }
        }
        .task {
            await onLoad()
        }
    }

    private var sheetDetents: Set<PresentationDetent> {
        if dynamicTypeSize.isAccessibilitySize {
            return [.large]
        }
        if settings.notice != nil {
            return [.medium, .large]
        }
        if settings.isLoading || settings.loadFailure != nil || settings.weeks == nil {
            return [.height(compactSheetHeight), .large]
        }
        if settings.weeks?.isEmpty == true {
            return [.height(emptySheetHeight), .large]
        }
        return [.medium, .large]
    }

    private var sheetHeader: some View {
        let layout = dynamicTypeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: tokens.spacing.xs))
            : AnyLayout(HStackLayout(spacing: tokens.spacing.sm))
        let closeAction = ReguertaHeaderAction(
            systemImageName: "xmark",
            accessibilityLabel: .localized(AccessL10nKey.commonActionClose),
            accessibilityIdentifier: "settings.ecocestaPrice.close"
        ) {
            dismiss()
        }
        return layout {
            ReguertaGlassIconButton(iconAction: closeAction)
                .disabled(settings.isSaving)
            Text("settings.ecocesta_price.title")
                .font(tokens.typography.titleDialog)
                .foregroundStyle(tokens.colors.textPrimary)
                .fixedSize(horizontal: false, vertical: true)
                .accessibilityAddTraits(.isHeader)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, tokens.spacing.lg)
        .padding(.top, tokens.spacing.xs)
    }

    @ViewBuilder
    private var formContent: some View {
        if settings.isLoading {
            ProgressView {
                Text("settings.ecocesta_price.loading")
                    .font(tokens.typography.bodySecondary)
            }
        } else if let failure = settings.loadFailure {
            statusCard(
                failure == .incompatibleLegacyPrices
                    ? "settings.ecocesta_price.conflicting_prices"
                    : "settings.ecocesta_price.load_failed",
                showsRetry: true
            )
        } else if let weeks = settings.weeks {
            if weeks.isEmpty {
                statusCard("settings.ecocesta_price.no_weeks")
            } else {
                priceForm(weeks)
            }
        } else if settings.notice == nil {
            retryButton
        }
    }

    private func statusCard(_ message: LocalizedStringKey, showsRetry: Bool = false) -> some View {
        reguertaCard(configuration: .secondary) {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                Text(message)
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                if showsRetry {
                    retryButton
                }
            }
        }
    }

    @ViewBuilder
    private func priceForm(_ weeks: [EcocestaPricingWeek]) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            ProductEditorPickerField(
                titleKey: "settings.ecocesta_price.week",
                promptKey: "settings.ecocesta_price.choose_week",
                selection: $settings.selectedWeekKey,
                options: pickerOptions(weeks),
                popoverIdealWidth: 352,
                wrapsValue: true
            )
            if let week = settings.selectedWeek {
                weekDetails(week)
            }
            reguertaInputField(
                "settings.ecocesta_price.amount",
                text: $settings.priceInput,
                showsClearAction: true,
                keyboardType: .decimalPad,
                accessibilityIdentifier: "settings.ecocestaPrice.amount"
            )
        }
        .disabled(settings.isSaving || settings.isLoading)

        reguertaButton(
            "settings.ecocesta_price.schedule",
            isEnabled: settings.pendingChange != nil && !settings.isLoading,
            isLoading: settings.isSaving,
            fullWidth: false,
            horizontalContentPadding: tokens.spacing.lg,
            accessibilityIdentifier: "settings.ecocestaPrice.schedule"
        ) {
            UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
            Task { await onSave() }
        }
        .frame(maxWidth: .infinity)
    }

    @ViewBuilder
    private func weekDetails(_ week: EcocestaPricingWeek) -> some View {
        let opening = Date(timeIntervalSince1970: TimeInterval(week.ordersOpenAtMillis) / 1_000)
        let openingFormat = Date.FormatStyle(
            date: .abbreviated,
            time: .omitted,
            locale: locale,
            timeZone: BusinessCalendar.timeZone
        )
        Text(l10n("settings.ecocesta_price.opens_at", opening.formatted(openingFormat)))
            .font(tokens.typography.bodySecondary)
            .foregroundStyle(tokens.colors.textSecondary)
        if let priceCents = week.priceCents {
            Text(
                l10n(
                    week.scheduledPriceCents == nil
                        ? "settings.ecocesta_price.inherited"
                        : "settings.ecocesta_price.scheduled_for_week",
                    (Double(priceCents) / 100).euroCurrencyText(locale: locale)
                )
            )
            .font(tokens.typography.bodySecondary)
            .foregroundStyle(tokens.colors.textSecondary)
        }
    }

    private func pickerOptions(_ weeks: [EcocestaPricingWeek]) -> [ProductEditorPickerOption] {
        let presentationLocale = reguertaPresentationLocale(fallback: locale)
        return weeks.map { week in
            let title = ecocestaWeekLabel(week.weekKey)
            guard let option = orderHistoryWeekOption(
                weekKey: week.weekKey,
                timeZone: BusinessCalendar.timeZone,
                locale: presentationLocale
            ) else {
                return ProductEditorPickerOption(value: week.weekKey, label: title)
            }
            let range = option.rangeLabel.replacingOccurrences(of: " - ", with: " – ")
            return ProductEditorPickerOption(value: week.weekKey, label: "\(title) · \(range)")
        }
    }

    @ViewBuilder
    private var retryButton: some View {
        let button = reguertaButton(
            LocalizedStringKey(AccessL10nKey.productsListRetry),
            horizontalContentPadding: tokens.spacing.sm,
            cornerRadius: dynamicTypeSize.isAccessibilitySize ? tokens.radius.lg : nil
        ) {
            Task { await onLoad() }
        }
        .multilineTextAlignment(.center)
        if dynamicTypeSize.isAccessibilitySize {
            button
        } else {
            button
                .containerRelativeFrame(.horizontal) { width, _ in width * 0.5 }
                .frame(maxWidth: .infinity)
        }
    }
}

#Preview("Programar precio", traits: .modifier(ReguertaDesignSystemPreviewModifier(fixture: .inputStates))) {
    @Previewable @Environment(\.reguertaTokens) var tokens
    @Previewable @State var settings = EcocestaPriceSettingsState(
        weeks: [
            EcocestaPricingWeek(
                weekKey: "2027-W01",
                ordersOpenAtMillis: 1_799_366_400_000,
                priceCents: 1200,
                scheduledPriceCents: nil
            )
        ],
        selectedWeekKey: "2027-W01",
        priceInput: "13"
    )
    EcocestaPricingSettingsView(
        tokens: tokens,
        settings: $settings,
        onLoad: {},
        onSave: {},
        onDismissNotice: {}
    )
}
