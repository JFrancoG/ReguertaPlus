import SwiftUI

struct CoverageLoginSection: View {
    @Environment(\.reguertaTokens) private var tokens
    @Bindable var model: CoverageRehearsalViewModel

    var body: some View {
        Group {
            Section {
                TextField(CoverageCopy.text("email"), text: $model.email)
                    .textContentType(.username)
                    .keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .accessibilityIdentifier("coverage.email")
                SecureField(CoverageCopy.text("password"), text: $model.password)
                    .textContentType(.password)
                    .accessibilityIdentifier("coverage.password")
            }
            .listRowBackground(tokens.colors.surfaceSecondary)

            Section {
                reguertaButton(
                    "coverage.sign_in",
                    isEnabled: model.canSignIn,
                    horizontalContentPadding: tokens.spacing.lg,
                    accessibilityIdentifier: "coverage.signIn"
                ) {
                    Task { await model.signIn() }
                }
                .multilineTextAlignment(.center)
                .containerRelativeFrame(.horizontal) { width, _ in width * 0.5 }
                .frame(maxWidth: .infinity)
                .listRowBackground(Color.clear)
                if model.isSigningIn {
                    ProgressView(CoverageCopy.text("loading"))
                        .listRowBackground(tokens.colors.surfaceSecondary)
                }
                if model.loginFailed {
                    Text(CoverageCopy.text("login_failed"))
                        .listRowBackground(tokens.colors.surfaceSecondary)
                }
            }
        }
        .font(tokens.typography.body)
        .foregroundStyle(tokens.colors.textPrimary)
    }
}

#if DEBUG
#Preview("Ensayo local", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    @Previewable @State var model = CoveragePreviewAccess.model()
    List { CoverageLoginSection(model: model) }
}
#endif
