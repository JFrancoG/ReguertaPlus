import PDFKit
import SwiftUI

struct BylawsPdfSheetView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var document: PDFDocument?

    let pdfURL: URL
    let onOpenFailure: () -> Void

    var body: some View {
        NavigationStack {
            Group {
                if let document {
                    BylawsPdfView(document: document)
                } else {
                    ProgressView()
                }
            }
            .navigationTitle(LocalizedStringKey(AccessL10nKey.bylawsTitle))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                    }
                    .accessibilityLabel(LocalizedStringKey(AccessL10nKey.commonClose))
                }
            }
        }
        .task(id: pdfURL) {
            guard !Task.isCancelled else { return }
            guard let loadedDocument = PDFDocument(url: pdfURL), loadedDocument.pageCount > 0 else {
                onOpenFailure()
                return
            }
            document = loadedDocument
        }
    }
}

#Preview("PDF", traits: .modifier(BylawsPreviewModifier())) {
    BylawsPdfSheetView(pdfURL: BylawsPreviewFixtures.pdfURL) {}
}
