import SwiftUI

struct PersonalOrderSummaryLineContent: Identifiable {
    let id: String
    let productName: String
    let packagingLine: String
    let quantityText: String
    let subtotalText: String
    var skipsEcoBasketPickup = false

    func displayedPackagingLine(singleUnitLabel: String) -> String {
        let legacySingleUnit = "1 \(ProductMeasureOption.unit.abbreviation)"
        if packagingLine == legacySingleUnit {
            return singleUnitLabel
        }
        let suffix = " " + legacySingleUnit
        guard packagingLine.hasSuffix(suffix) else { return packagingLine }
        return String(packagingLine.dropLast(suffix.count)) + " " + singleUnitLabel
    }
}

struct PersonalOrderSummaryProducerCard: View {
    let tokens: ReguertaDesignTokens
    let companyName: String
    let statusText: String?
    let lines: [PersonalOrderSummaryLineContent]
    let totalText: String
    var cardConfiguration: ReguertaCardConfiguration = .default

    var body: some View {
        reguertaCard(configuration: cardConfiguration) {
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                HStack(spacing: tokens.spacing.sm) {
                    Text(companyName)
                        .font(tokens.typography.titleCard.weight(.semibold))
                        .foregroundStyle(tokens.colors.actionPrimary)
                        .frame(maxWidth: .infinity, alignment: .leading)

                    if let statusText {
                        Text(statusText)
                            .font(tokens.typography.label.weight(.semibold))
                            .foregroundStyle(tokens.colors.textSecondary)
                    }
                }

                summaryDivider

                ForEach(lines) { line in
                    PersonalOrderSummaryLineRow(
                        tokens: tokens,
                        line: line
                    )
                }

                summaryDivider

                Text(totalText)
                    .font(tokens.typography.body.weight(.semibold))
                    .foregroundStyle(subtotalColor)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
    }

    private var subtotalColor: Color {
        cardConfiguration.usesSecondarySurface ? tokens.colors.feedbackError : Color(red: 0.78, green: 0.38, blue: 0.36)
    }

    private var summaryDivider: some View {
        Divider()
            .overlay(tokens.colors.borderSubtle)
            .accessibilityHidden(true)
    }
}

private struct PersonalOrderSummaryLineRow: View {
    let tokens: ReguertaDesignTokens
    let line: PersonalOrderSummaryLineContent

    @ScaledMetric(relativeTo: .body) private var productColumnIdealWidth: CGFloat = 160

    var body: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            ViewThatFits(in: .horizontal) {
                wideSummaryRow
                compactSummaryRow
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            if line.skipsEcoBasketPickup {
                Text(LocalizedStringKey(AccessL10nKey.myOrderSummaryNoPickup))
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
            }
        }
        .accessibilityElement(children: .combine)
    }

    private var wideSummaryRow: some View {
        HStack(alignment: .firstTextBaseline, spacing: tokens.spacing.md) {
            productDescription
                .frame(idealWidth: productColumnIdealWidth, maxWidth: .infinity, alignment: .leading)
            quantityAndSubtotal
                .fixedSize(horizontal: true, vertical: false)
        }
    }

    private var compactSummaryRow: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.sm) {
            productDescription
            quantityAndSubtotal
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    private var productDescription: some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(line.productName)
                .font(tokens.typography.body.weight(.semibold))
                .foregroundStyle(tokens.colors.textPrimary)
            Text(line.displayedPackagingLine(singleUnitLabel: l10n(AccessL10nKey.myOrderQuantitySingle)))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
        }
        .fixedSize(horizontal: false, vertical: true)
    }

    private var quantityAndSubtotal: some View {
        VStack(alignment: .trailing, spacing: tokens.spacing.xs) {
            Text(line.quantityText)
            Text(line.subtotalText)
        }
        .font(tokens.typography.body.weight(.semibold))
        .foregroundStyle(tokens.colors.textPrimary)
        .multilineTextAlignment(.trailing)
        .fixedSize(horizontal: false, vertical: true)
    }
}
