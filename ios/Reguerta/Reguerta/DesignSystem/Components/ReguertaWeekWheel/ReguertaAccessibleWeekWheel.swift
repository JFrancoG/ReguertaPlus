import SwiftUI
import UIKit

struct ReguertaAccessibleWeekWheel: UIViewRepresentable {
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @Environment(\.reguertaTokens) private var tokens
    let options: [Option]
    let title: String
    @Binding var selection: String
    let isEnabled: Bool
    let accessibilityIdentifier: String

    struct Option: Equatable {
        let id: String
        let label: String
    }

    func makeCoordinator() -> Coordinator { Coordinator(wheel: self) }

    func makeUIView(context: Context) -> UIPickerView {
        let picker = UIPickerView()
        picker.dataSource = context.coordinator
        picker.delegate = context.coordinator
        picker.clipsToBounds = true
        picker.accessibilityIdentifier = accessibilityIdentifier
        return picker
    }

    func updateUIView(_ picker: UIPickerView, context: Context) {
        let coordinator = context.coordinator
        let oldWheel = coordinator.wheel
        let needsReload = oldWheel.options != options || oldWheel.dynamicTypeSize != dynamicTypeSize
        coordinator.wheel = self
        if needsReload {
            coordinator.updateLayout(width: coordinator.width, in: picker, force: true)
        }
        coordinator.selectCurrentRow(in: picker)
        picker.isUserInteractionEnabled = isEnabled
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView: UIPickerView, context: Context) -> CGSize? {
        guard let width = proposal.width, width > 0, width.isFinite else { return nil }
        context.coordinator.updateLayout(width: width, in: uiView)
        return CGSize(width: width, height: max(180, context.coordinator.rowHeight * 3))
    }

    @MainActor
    final class Coordinator: NSObject, UIPickerViewDataSource, UIPickerViewAccessibilityDelegate {
        var wheel: ReguertaAccessibleWeekWheel
        private(set) var width: CGFloat = 0
        private(set) var rowHeight: CGFloat = 44

        init(wheel: ReguertaAccessibleWeekWheel) {
            self.wheel = wheel
        }

        private var font: UIFont {
            let name = ReguertaDesignTokens.Typography.bodyFontName
            let size = ReguertaDesignTokens.Typography.bodyFontSize
            let baseFont = UIFont(name: name, size: size) ?? .systemFont(ofSize: size)
            let traits = UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(wheel.dynamicTypeSize))
            return UIFontMetrics(forTextStyle: .body).scaledFont(for: baseFont, compatibleWith: traits)
        }

        private var labelWidth: CGFloat { max(1, width - 2 * wheel.tokens.spacing.md) }

        func updateLayout(width: CGFloat, in picker: UIPickerView, force: Bool = false) {
            guard force || width != self.width else { return }
            self.width = width
            let measuredFont = font
            let bounds = CGSize(width: labelWidth, height: .greatestFiniteMagnitude)
            let largestLabel = wheel.options.map { option in
                (option.label as NSString).boundingRect(
                    with: bounds,
                    options: [.usesLineFragmentOrigin, .usesFontLeading],
                    attributes: [.font: measuredFont],
                    context: nil
                ).height
            }.max() ?? measuredFont.lineHeight
            rowHeight = max(wheel.tokens.layout.minimumTouchTarget, ceil(largestLabel) + 2 * wheel.tokens.spacing.xs)
            picker.reloadAllComponents()
            selectCurrentRow(in: picker)
        }

        func selectCurrentRow(in picker: UIPickerView) {
            guard let row = wheel.options.firstIndex(where: { $0.id == wheel.selection }),
                  picker.selectedRow(inComponent: 0) != row else { return }
            picker.selectRow(row, inComponent: 0, animated: false)
        }

        func numberOfComponents(in _: UIPickerView) -> Int { 1 }

        func pickerView(_: UIPickerView, numberOfRowsInComponent _: Int) -> Int { wheel.options.count }

        func pickerView(_: UIPickerView, rowHeightForComponent _: Int) -> CGFloat { rowHeight }

        func pickerView(_: UIPickerView, titleForRow row: Int, forComponent _: Int) -> String? {
            wheel.options[row].label
        }

        func pickerView(_: UIPickerView, accessibilityLabelForComponent _: Int) -> String? { wheel.title }

        func pickerView(
            _: UIPickerView,
            viewForRow row: Int,
            forComponent _: Int,
            reusing view: UIView?
        ) -> UIView {
            let label = (view as? UILabel) ?? UILabel()
            label.frame.size = CGSize(width: labelWidth, height: rowHeight)
            label.font = font
            label.text = wheel.options[row].label
            label.textAlignment = .center
            label.textColor = UIColor(wheel.tokens.colors.textPrimary)
            label.numberOfLines = 0
            label.lineBreakMode = .byWordWrapping
            return label
        }

        func pickerView(_: UIPickerView, didSelectRow row: Int, inComponent _: Int) {
            guard wheel.isEnabled, wheel.options.indices.contains(row) else { return }
            let id = wheel.options[row].id
            guard wheel.selection != id else { return }
            wheel.selection = id
        }
    }
}

#if DEBUG
#Preview("Rueda de semanas accesible", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var selection = "2027-W36"
    ReguertaAccessibleWeekWheel(
        options: [
            .init(id: "2027-W36", label: "2027-W36 · 8 sept 2027"),
            .init(id: "2027-W37", label: "2027-W37 · 15 sept 2027")
        ],
        title: "Semana",
        selection: $selection,
        isEnabled: true,
        accessibilityIdentifier: "preview.week"
    )
    .dynamicTypeSize(.accessibility5)
    .padding()
}
#endif
