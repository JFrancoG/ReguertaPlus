import SwiftUI

struct ReguertaCardConfiguration {
    let maxWidth: CGFloat?
    let alignment: Alignment
    let usesSecondarySurface: Bool

    static let `default` = ReguertaCardConfiguration(
        maxWidth: .infinity,
        alignment: .leading,
        usesSecondarySurface: false
    )

    static let secondary = ReguertaCardConfiguration(
        maxWidth: .infinity,
        alignment: .leading,
        usesSecondarySurface: true
    )
}

@MainActor
@ViewBuilder
func reguertaCard<Content: View>(
    configuration: ReguertaCardConfiguration = .default,
    @ViewBuilder content: @escaping () -> Content
) -> some View {
    ReguertaCardView(configuration: configuration, content: content)
}
