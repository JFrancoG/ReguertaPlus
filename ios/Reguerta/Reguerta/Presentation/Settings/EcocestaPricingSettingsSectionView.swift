import SwiftUI

struct EcocestaPricingSettingsSectionView: View {
    @State private var showsSheet = false
    let tokens: ReguertaDesignTokens
    @Binding var settings: EcocestaPriceSettingsState
    let onLoad: () async -> Void
    let onSave: () async -> Void
    let onDismissNotice: () async -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            Text("settings.ecocesta_price.title")
                .font(tokens.typography.titleCard)
                .foregroundStyle(tokens.colors.textPrimary)
                .accessibilityAddTraits(.isHeader)
            Text("settings.ecocesta_price.instructions")
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
            reguertaButton(
                "settings.ecocesta_price.schedule",
                fullWidth: false,
                horizontalContentPadding: tokens.spacing.lg,
                accessibilityIdentifier: "settings.ecocestaPrice.open"
            ) {
                settings.priceInput = ""
                showsSheet = true
            }
            .frame(maxWidth: .infinity)
        }
        .sheet(isPresented: $showsSheet) {
            EcocestaPricingSettingsView(
                tokens: tokens,
                settings: $settings,
                onLoad: onLoad,
                onSave: onSave,
                onDismissNotice: onDismissNotice
            )
        }
    }
}

extension SettingsRouteView {
    @ViewBuilder
    var settingsEcocestaPriceSection: some View {
        if productsViewModel.canManageEcocestaPrices {
            @Bindable var pricingViewModel = productsViewModel
            EcocestaPricingSettingsSectionView(
                tokens: tokens,
                settings: $pricingViewModel.ecocestaPriceSettings,
                onLoad: productsViewModel.loadEcocestaPriceSettings,
                onSave: productsViewModel.scheduleEcocestaPrice,
                onDismissNotice: productsViewModel.dismissEcocestaPriceNotice
            )
            .id(productsViewModel.sessionIdentityEpoch)
            Divider()
                .overlay(tokens.colors.borderSubtle)
        }
    }
}

#Preview("Precio de la ecocesta", traits: .modifier(ReguertaDesignSystemPreviewModifier(fixture: .inputStates))) {
    @Previewable @Environment(\.reguertaTokens) var tokens
    @Previewable @State var settings = EcocestaPriceSettingsState(weeks: [])
    EcocestaPricingSettingsSectionView(
        tokens: tokens,
        settings: $settings,
        onLoad: {},
        onSave: {},
        onDismissNotice: {}
    )
    .padding(tokens.spacing.lg)
}
