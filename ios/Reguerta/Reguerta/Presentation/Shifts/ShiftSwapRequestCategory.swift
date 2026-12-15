import SwiftUI

struct ShiftSwapRequestCategory<Item, ID: Hashable, Card: View>: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    let title: String
    let items: [Item]
    let id: KeyPath<Item, ID>
    var regularCardWidth: CGFloat = 180
    var equalizesCardHeights = false
    @ViewBuilder let cardContent: (Item) -> Card

    var body: some View {
        if let first = items.first {
            VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                Text(title)
                    .font(tokens.typography.label.weight(.semibold))
                    .foregroundStyle(tokens.colors.actionPrimary)
                    .accessibilityAddTraits(.isHeader)

                if items.count == 1 {
                    card(first)
                } else {
                    ScrollView(.horizontal) {
                        carouselLayout { carouselCards }
                            .scrollTargetLayout()
                    }
                    .scrollIndicators(.hidden)
                    .scrollTargetBehavior(.viewAligned(limitBehavior: .alwaysByOne))
                }
            }
        }
    }

    private var carouselLayout: AnyLayout {
        equalizesCardHeights
            ? AnyLayout(ShiftSwapEqualHeightCardsLayout(spacing: tokens.spacing.md))
            : AnyLayout(HStackLayout(alignment: .top, spacing: tokens.spacing.md))
    }

    private var carouselCards: some View {
        ForEach(items, id: id) { item in
            card(item, fillsHeight: equalizesCardHeights)
                .containerRelativeFrame(.horizontal) { width, _ in cardWidth(in: width) }
        }
    }

    private func cardWidth(in width: CGFloat) -> CGFloat {
        let maximumCardWidth: CGFloat = 320
        if dynamicTypeSize.isAccessibilitySize {
            return min(width, maximumCardWidth)
        }
        return min(width, regularCardWidth)
    }

    private func card(_ item: Item, fillsHeight: Bool = false) -> some View {
        cardContent(item)
            .frame(
                maxWidth: .infinity,
                maxHeight: fillsHeight ? .infinity : nil,
                alignment: fillsHeight ? .topLeading : .leading
            )
            .padding(tokens.spacing.sm)
            .background(tokens.colors.surfaceSecondary, in: RoundedRectangle(cornerRadius: tokens.radius.sm))
            .accessibilityElement(children: .contain)
    }
}

/// Measures each card at its viewport-relative width before stretching it vertically.
private struct ShiftSwapEqualHeightCardsLayout: Layout {
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let sizes = subviews.map { $0.sizeThatFits(.unspecified) }
        return CGSize(
            width: sizes.reduce(0) { $0 + $1.width } + spacing * CGFloat(max(0, sizes.count - 1)),
            height: sizes.map(\.height).max() ?? 0
        )
    }

    func placeSubviews(
        in bounds: CGRect,
        proposal: ProposedViewSize,
        subviews: Subviews,
        cache: inout ()
    ) {
        var leadingX = bounds.minX
        for subview in subviews {
            let width = subview.sizeThatFits(.unspecified).width
            subview.place(
                at: CGPoint(x: leadingX, y: bounds.minY),
                anchor: .topLeading,
                proposal: ProposedViewSize(width: width, height: bounds.height)
            )
            leadingX += width + spacing
        }
    }
}

#Preview("Tus solicitudes", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    let title = l10n(AccessL10nKey.shiftSwapRequestOutgoing)
    ScrollView {
        ShiftSwapRequestCategory(title: title, items: [11, 2], id: \.self) { day in
            VStack(alignment: .leading) {
                Text(day.formatted())
                reguertaButton(LocalizedStringKey(AccessL10nKey.commonActionCancel), variant: .secondary) {}
            }
        }
        .padding()
    }
}
