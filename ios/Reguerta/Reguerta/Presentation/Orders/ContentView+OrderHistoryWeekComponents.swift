import SwiftUI

struct OrderHistoryWeekPresentation: Equatable {
    let rangeLabel: String
    let title: String
    let shortYearWeekLabel: String
    let pickerLabel: String
}

func orderHistoryWeekPresentation(
    _ week: OrderHistoryWeekOption,
    locale: Locale,
    weekLabel: String,
    shortWeekLabel: String
) -> OrderHistoryWeekPresentation {
    let rangeLabel = orderHistoryWeekOption(weekKey: week.weekKey, locale: locale)?.rangeLabel ?? week.rangeLabel
    let title = "\(week.weekYear) \(weekLabel) \(week.weekNumber)"
    let shortYearWeekLabel = "\(week.weekYear) \(shortWeekLabel) \(week.weekNumber)"
    return OrderHistoryWeekPresentation(
        rangeLabel: rangeLabel,
        title: title,
        shortYearWeekLabel: shortYearWeekLabel,
        pickerLabel: "\(rangeLabel) · \(shortYearWeekLabel)"
    )
}

func localizedGenericOrderHistoryQuantityLabel(
    _ rawLabel: String,
    singleLabel: String,
    pluralFormat: String
) -> String {
    let pattern = #"^\s*(\d+)\s+ud(?:s|\(s\))?\.?\s*$"#
    guard let expression = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else {
        return rawLabel
    }
    let fullRange = NSRange(rawLabel.startIndex..<rawLabel.endIndex, in: rawLabel)
    guard let match = expression.firstMatch(in: rawLabel, range: fullRange),
          let quantityRange = Range(match.range(at: 1), in: rawLabel),
          let quantity = Int64(rawLabel[quantityRange]) else {
        return rawLabel
    }
    return quantity == 1 ? singleLabel : String(format: pluralFormat, quantity)
}

struct OrderHistoryWeekHeader: View {
    let tokens: ReguertaDesignTokens
    let selectedWeek: OrderHistoryWeekOption?
    let canGoPrevious: Bool
    let canGoNext: Bool
    let onPrevious: () -> Void
    let onNext: () -> Void
    let onPickWeek: () -> Void

    @Environment(\.locale) private var locale

    private var presentationLocale: Locale {
        reguertaPresentationLocale(fallback: locale)
    }

    private var selectedWeekPresentation: OrderHistoryWeekPresentation? {
        selectedWeek.map {
            orderHistoryWeekPresentation(
                $0,
                locale: presentationLocale,
                weekLabel: l10n(AccessL10nKey.orderHistoryWeek),
                shortWeekLabel: l10n(AccessL10nKey.orderHistoryWeekShort)
            )
        }
    }

    var body: some View {
        let week = selectedWeekPresentation
        VStack(alignment: .leading, spacing: tokens.spacing.md) {
            if let week {
                Text(week.rangeLabel)
                    .font(tokens.typography.bodySecondary)
                    .foregroundStyle(tokens.colors.textSecondary)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityIdentifier("orderHistory.weekRange")
            }

            HStack(spacing: tokens.spacing.sm) {
                GlassWeekNavigationButton(
                    tokens: tokens,
                    systemImageName: "chevron.left",
                    isEnabled: canGoPrevious,
                    accessibilityLabel: l10n(AccessL10nKey.orderHistoryPreviousWeek),
                    action: onPrevious
                )

                GlassWeekPickerButton(
                    tokens: tokens,
                    title: week?.title ?? l10n(AccessL10nKey.orderHistoryWeek),
                    action: onPickWeek
                )

                GlassWeekNavigationButton(
                    tokens: tokens,
                    systemImageName: "chevron.right",
                    isEnabled: canGoNext,
                    accessibilityLabel: l10n(AccessL10nKey.orderHistoryNextWeek),
                    action: onNext
                )
            }
            .frame(maxWidth: .infinity)
        }
    }
}

struct OrderHistoryWeekPickerSheet: View {
    private static let compactWheelHeight: CGFloat = 156

    let tokens: ReguertaDesignTokens
    let weeks: [OrderHistoryWeekOption]
    @Binding var selection: String
    let onCancel: () -> Void
    let onDone: () -> Void

    @Environment(\.locale) private var locale
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize

    private var presentationLocale: Locale {
        reguertaPresentationLocale(fallback: locale)
    }

    var body: some View {
        VStack(spacing: tokens.spacing.sm) {
            pickerHeader

            if dynamicTypeSize.isAccessibilitySize {
                accessibleWeekPicker
            } else {
                weekPicker.frame(height: Self.compactWheelHeight)
            }
        }
        .frame(maxHeight: dynamicTypeSize.isAccessibilitySize ? .infinity : nil, alignment: .top)
        .presentationDetents(weekPickerDetents)
        .presentationBackground(tokens.colors.surfacePrimary)
    }

    private var weekPickerDetents: Set<PresentationDetent> {
        let compactHeight = Self.compactWheelHeight
            + tokens.layout.minimumTouchTarget + tokens.spacing.md * 2 + tokens.spacing.sm
        return dynamicTypeSize.isAccessibilitySize ? [.large] : [.height(compactHeight)]
    }

    private var accessibleWeekPicker: some View {
        ReguertaAccessibleWeekWheel(
            options: weeks.map { .init(id: $0.weekKey, label: weekPresentation($0).pickerLabel) },
            title: l10n(AccessL10nKey.orderHistoryWeek),
            selection: $selection,
            isEnabled: true,
            accessibilityIdentifier: "orderHistory.weekPicker"
        )
        .padding(.horizontal, tokens.spacing.sm)
    }

    private var weekPicker: some View {
        Picker(l10n(AccessL10nKey.orderHistoryWeek), selection: $selection) {
            ForEach(weeks) { week in
                OrderHistoryWeekPickerLabel(tokens: tokens, presentation: weekPresentation(week))
                    .tag(week.weekKey)
            }
        }
        .pickerStyle(.wheel)
        .frame(maxWidth: .infinity)
    }

    private func weekPresentation(_ week: OrderHistoryWeekOption) -> OrderHistoryWeekPresentation {
        orderHistoryWeekPresentation(
            week,
            locale: presentationLocale,
            weekLabel: l10n(AccessL10nKey.orderHistoryWeek),
            shortWeekLabel: l10n(AccessL10nKey.orderHistoryWeekShort)
        )
    }

    private var pickerHeader: some View {
        HStack {
            compactAction("xmark", label: AccessL10nKey.commonActionCancel, isPrimary: false, action: onCancel)
            Text(LocalizedStringKey(AccessL10nKey.orderHistoryChooseWeek))
                .font(tokens.typography.titleDialog)
                .foregroundStyle(tokens.colors.textPrimary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .frame(maxWidth: .infinity)
                .accessibilityAddTraits(.isHeader)
            compactAction("checkmark", label: AccessL10nKey.orderHistorySelect, isPrimary: true, action: onDone)
        }
        .padding(.horizontal, tokens.spacing.lg)
        .padding(.top, tokens.spacing.md)
    }

    private func compactAction(
        _ symbolName: String,
        label: String,
        isPrimary: Bool,
        action: @escaping () -> Void
    ) -> some View {
        let touchTarget = tokens.layout.minimumTouchTarget
        return Button(action: action) {
            Image(systemName: symbolName)
                .font(.system(size: tokens.icons.standard, weight: .semibold))
                .foregroundStyle(isPrimary ? tokens.colors.actionOnPrimary : tokens.colors.textPrimary)
                .frame(width: touchTarget, height: touchTarget)
                .background(isPrimary ? tokens.colors.actionPrimary : tokens.colors.surfaceSecondary, in: Circle())
                .contentShape(Rectangle())
        }
        .buttonStyle(ReguertaContrastPreservingButtonStyle())
        .accessibilityLabel(LocalizedStringKey(label))
    }
}

private struct GlassWeekNavigationButton: View {
    let tokens: ReguertaDesignTokens
    let systemImageName: String
    let isEnabled: Bool
    let accessibilityLabel: String
    let action: () -> Void

    var body: some View {
        Button {
            action()
        } label: {
            Image(systemName: systemImageName)
                .font(.system(size: tokens.icons.standard, weight: .bold))
                .frame(
                    minWidth: tokens.layout.minimumTouchTarget,
                    minHeight: tokens.layout.minimumTouchTarget
                )
        }
        .buttonStyle(.plain)
        .foregroundStyle(isEnabled ? tokens.colors.actionPrimary : tokens.colors.textSecondary.opacity(0.45))
        .disabled(!isEnabled)
        .accessibilityLabel(accessibilityLabel)
        .weekGlassBackground(tokens: tokens, shape: Circle(), isEnabled: isEnabled)
    }
}

private struct GlassWeekPickerButton: View {
    let tokens: ReguertaDesignTokens
    let title: String
    let action: () -> Void

    var body: some View {
        Button {
            action()
        } label: {
            Text(title)
                .font(tokens.typography.body.weight(.semibold))
                .foregroundStyle(tokens.colors.actionPrimary)
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.horizontal, tokens.spacing.lg)
                .frame(minHeight: tokens.layout.minimumTouchTarget)
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("orderHistory.weekPickerButton")
        .weekGlassBackground(tokens: tokens, shape: Capsule(), isEnabled: true)
    }
}

private struct OrderHistoryWeekPickerLabel: View {
    let tokens: ReguertaDesignTokens
    let presentation: OrderHistoryWeekPresentation

    var body: some View {
        HStack(spacing: 0) {
            Text(presentation.rangeLabel)
                .font(tokens.typography.titleCard.weight(.semibold))
            Text(" · \(presentation.shortYearWeekLabel)")
                .font(tokens.typography.bodySecondary.weight(.semibold))
        }
        .frame(maxWidth: .infinity, alignment: .center)
        .foregroundStyle(tokens.colors.textPrimary)
    }
}

private extension View {
    @ViewBuilder
    func weekGlassBackground<S: Shape>(
        tokens: ReguertaDesignTokens,
        shape: S,
        isEnabled: Bool
    ) -> some View {
        if #available(iOS 26.0, *) {
            if isEnabled {
                self
                    .background(tokens.colors.surfacePrimary, in: shape)
                    .glassEffect(
                        .regular.tint(
                            tokens.colors.actionPrimary.opacity(
                                ReguertaContrastContract.maximumActionTintOpacity
                            )
                        ).interactive(),
                        in: shape
                    )
            } else {
                self
                    .background(tokens.colors.surfacePrimary, in: shape)
                    .glassEffect(
                        .regular.tint(tokens.colors.actionPrimary.opacity(0.05)),
                        in: shape
                    )
            }
        } else {
            self
                .background(tokens.colors.actionPrimary.opacity(isEnabled ? 0.14 : 0.06), in: shape)
                .background(tokens.colors.surfacePrimary, in: shape)
                .overlay(
                    shape.stroke(tokens.colors.borderSubtle.opacity(isEnabled ? 0.75 : 0.35), lineWidth: 1)
                )
        }
    }
}

#Preview("Week header", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @Environment(\.reguertaTokens) var tokens

    OrderHistoryWeekHeader(
        tokens: tokens,
        selectedWeek: nil,
        canGoPrevious: true,
        canGoNext: false,
        onPrevious: {},
        onNext: {},
        onPickWeek: {}
    )
    .padding()
}
