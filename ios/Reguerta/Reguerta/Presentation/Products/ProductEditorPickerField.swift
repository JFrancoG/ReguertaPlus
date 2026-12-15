import SwiftUI

struct ProductEditorPickerOption {
    let value: String
    let label: String
}

struct ProductEditorPickerField: View {
    @Environment(\.reguertaTokens) private var tokens
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var showsOptions = false

    let titleKey: String
    let promptKey: String
    @Binding var selection: String
    let options: [ProductEditorPickerOption]
    var popoverIdealWidth: CGFloat = 240
    var wrapsValue = false

    var body: some View {
        let title = LocalizedStringKey(titleKey)
        let prompt = LocalizedStringKey(promptKey)

        Button {
            showsOptions = true
        } label: {
            reguertaInputField(
                title,
                text: .constant(displayedValue),
                placeholder: prompt,
                isReadOnly: true,
                trailingIcon: Image(systemName: "chevron.down"),
                isMultiline: wrapsValue
            )
            .accessibilityHidden(true)
            .allowsHitTesting(false)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(Text(title))
        .accessibilityValue(displayedValue.isEmpty ? Text(prompt) : Text(displayedValue))
        .popover(isPresented: $showsOptions) {
            ViewThatFits(in: .vertical) {
                rows
                ScrollView { rows }
            }
            .frame(idealWidth: dynamicTypeSize.isAccessibilitySize ? 360 : popoverIdealWidth)
            .presentationCompactAdaptation(.popover)
            .presentationBackground(tokens.colors.surfacePrimary)
            .accessibilityAction(.escape) { showsOptions = false }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var displayedValue: String {
        options.first(where: { $0.value == selection })?.label ?? ""
    }

    private var rows: some View {
        VStack(alignment: .leading, spacing: 0) {
            optionRow(value: "", title: Text(LocalizedStringKey(promptKey)))
            ForEach(options, id: \.value) { option in
                optionRow(value: option.value, title: Text(option.label))
            }
        }
        .padding(.vertical, tokens.spacing.sm)
    }

    private func optionRow(value: String, title: Text) -> some View {
        let isSelected = selection == value

        return Button {
            selection = value
            showsOptions = false
        } label: {
            HStack(spacing: tokens.spacing.sm) {
                Image(systemName: "checkmark")
                    .font(.footnote.weight(.semibold))
                    .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
                    .foregroundStyle(tokens.colors.actionPrimary)
                    .opacity(isSelected ? 1 : 0)
                    .accessibilityHidden(true)

                title
                    .font(tokens.typography.body)
                    .foregroundStyle(tokens.colors.textPrimary)
                    .fixedSize(horizontal: false, vertical: true)
                    .multilineTextAlignment(.leading)
            }
            .padding(.horizontal, tokens.spacing.lg)
            .frame(maxWidth: .infinity, minHeight: tokens.layout.minimumTouchTarget, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
