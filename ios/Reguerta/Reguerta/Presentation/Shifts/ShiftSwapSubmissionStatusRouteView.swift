import SwiftUI

struct ShiftSwapSubmissionStatusRouteView: View {
    @Environment(\.reguertaTokens) private var tokens

    let shiftLabel: String
    let reason: String?
    let status: ShiftSwapSubmissionStatus?
    let canCheck: Bool
    let onCheck: () -> Void

    var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(alignment: .leading, spacing: tokens.spacing.md) {
                Text(shiftLabel)
                    .font(tokens.typography.bodySecondary)
                if let reason {
                    Text(reason)
                        .font(tokens.typography.bodySecondary)
                }
                if let status {
                    ShiftSwapSubmissionStatusCard(status: status, canCheck: canCheck, onCheck: onCheck)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.bottom, tokens.spacing.sm)
        }
    }
}

#Preview("Estado de la solicitud", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ShiftSwapSubmissionStatusRouteView(
        shiftLabel: "Turno: 11 sept 2027",
        reason: "Motivo: Compromiso personal",
        status: .unconfirmed,
        canCheck: true,
        onCheck: {}
    )
    .padding()
}
