import SwiftUI

struct CoverageAccountingSection: View {
    @Environment(\.reguertaTokens) private var tokens

    let snapshot: ShiftCoverageSnapshot

    var body: some View {
        Group {
            Section {
                groupHeading("credits_heading")
                if snapshot.credits.isEmpty {
                    Text(CoverageCopy.text("no_credits"))
                }
                ForEach(snapshot.credits, id: \.creditId) { credit in
                    entry(credit.type, status: CoverageCopy.creditState(credit.state))
                }
            } header: {
                Text(CoverageCopy.text("accounting"))
                    .font(tokens.typography.titleSection)
                    .textCase(nil)
            }
            .listRowBackground(tokens.colors.surfaceSecondary)

            Section {
                groupHeading("reserves_heading")
                if snapshot.reserves.isEmpty {
                    Text(CoverageCopy.text("no_reserves"))
                }
                ForEach(snapshot.reserves, id: \.type) { reserve in
                    let status: LocalizedStringResource = reserve.active
                        ? "coverage.reserve_active" : "coverage.reserve_inactive"
                    entry(reserve.type, status: status)
                }
            }
            .listRowBackground(tokens.colors.surfaceSecondary)
        }
        .font(tokens.typography.body)
        .foregroundStyle(tokens.colors.textPrimary)
    }

    private func groupHeading(_ key: String) -> some View {
        Text(CoverageCopy.text(key))
            .font(tokens.typography.titleCard)
            .accessibilityAddTraits(.isHeader)
    }

    private func entry(_ kind: ShiftCoverageSnapshot.Kind, status: LocalizedStringResource) -> some View {
        VStack(alignment: .leading, spacing: tokens.spacing.xs) {
            Text(CoverageCopy.text(kind.rawValue)).font(tokens.typography.body.bold())
            Text(status)
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
        }
        .accessibilityElement(children: .combine)
    }
}

#if DEBUG
#Preview("Ensayo local", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    List { CoverageAccountingSection(snapshot: CoveragePreviewAccess().snapshot) }
}
#endif
