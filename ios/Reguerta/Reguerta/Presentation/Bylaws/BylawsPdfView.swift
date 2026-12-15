import PDFKit
import SwiftUI

struct BylawsPdfView: UIViewRepresentable {
    let document: PDFDocument

    func makeUIView(context _: Context) -> PDFView {
        let pdfView = PDFView()
        pdfView.autoScales = true
        pdfView.displayMode = .singlePageContinuous
        pdfView.displayDirection = .vertical
        pdfView.document = document
        return pdfView
    }

    func updateUIView(_ uiView: PDFView, context _: Context) {
        if uiView.document !== document {
            uiView.document = document
        }
    }
}

#Preview("Visor PDF", traits: .modifier(BylawsPreviewModifier())) {
    if let document = PDFDocument(url: BylawsPreviewFixtures.pdfURL) {
        BylawsPdfView(document: document)
    }
}
