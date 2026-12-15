import AVFoundation
import PhotosUI
import SwiftUI
import UIKit

enum ReguertaImagePickerLayoutContract {
    static let defaultPreviewSize: CGFloat = 112
    static let previewCornerRadius: CGFloat = 24
    static let overlayShadowYOffset: CGFloat = 3

    static func controlSize(requested: CGFloat, minimumTouchTarget: CGFloat) -> CGFloat {
        max(requested, minimumTouchTarget)
    }
}

enum ReguertaImageSource: Equatable {
    case camera, gallery
}

@MainActor
struct ReguertaImageSourceHost {
    let selectedRequestID: UUID?
    let isCurrent: () -> Bool
    let request: () -> Void
    let takeSelection: (UUID) -> ReguertaImageSource?
}

struct ReguertaImagePickerField: View {
    let tokens: ReguertaDesignTokens
    let imageURLString: String
    let isUploading: Bool
    let placeholderSystemImage: String
    var placeholderAssetName: String?
    let subtitleKey: String?
    let onPickImageData: (Data) -> Void
    let onClearImage: () -> Void
    let onImageSelectionFailed: () -> Void
    let onCameraPermissionDenied: () -> Void
    let onCameraUnavailable: () -> Void
    var placesActionsBesideImage = false
    var usesIconControls = false
    var overlaysControlsOnImage = false
    var centersOverlayActions = false
    var centersActionsBelowImage = false
    var previewSize: CGFloat = ReguertaImagePickerLayoutContract.defaultPreviewSize
    var usesFitPreview = false
    var controlSize: CGFloat = 44
    var selectsImageOnPreviewTap = false
    var showsImageControls = true
    var sourceHost: ReguertaImageSourceHost?

    @State private var isSourceDialogPresented = false
    @State private var isPhotoPickerPresented = false
    @State private var selectedPhotoItem: PhotosPickerItem?
    @State private var isCameraPresented = false

    private var resolvedControlSize: CGFloat {
        ReguertaImagePickerLayoutContract.controlSize(
            requested: controlSize,
            minimumTouchTarget: tokens.layout.minimumTouchTarget
        )
    }

    var body: some View {
        Group {
            if overlaysControlsOnImage {
                let centersPair = centersOverlayActions && !imageURLString.isEmpty
                VStack(alignment: .center, spacing: tokens.spacing.sm) {
                    ZStack(alignment: centersPair ? .bottom : .bottomTrailing) {
                        overlayImagePreview
                        if showsImageControls {
                            imageControls
                                .offset(x: centersPair ? 0 : tokens.spacing.sm, y: tokens.spacing.sm)
                        }
                    }
                    subtitleView
                }
                .frame(maxWidth: .infinity)
            } else if placesActionsBesideImage {
                HStack(alignment: .center, spacing: tokens.spacing.md) {
                    interactiveImagePreview
                    VStack(alignment: .leading, spacing: tokens.spacing.sm) {
                        subtitleView
                        if showsImageControls {
                            imageControls
                        }
                    }
                }
            } else {
                VStack(
                    alignment: centersActionsBelowImage ? .center : .leading,
                    spacing: centersActionsBelowImage ? tokens.spacing.sm : tokens.spacing.md
                ) {
                    interactiveImagePreview
                    subtitleView
                    if showsImageControls {
                        imageControls
                    }
                }
                .frame(maxWidth: centersActionsBelowImage ? .infinity : nil)
            }
        }
        .confirmationDialog(
            LocalizedStringKey(AccessL10nKey.imageSourceDialogTitle),
            isPresented: $isSourceDialogPresented,
            titleVisibility: .visible
        ) {
            Button(LocalizedStringKey(AccessL10nKey.imageSourceActionGallery)) {
                isPhotoPickerPresented = true
            }
            Button(LocalizedStringKey(AccessL10nKey.imageSourceActionCamera)) {
                openCameraFlow()
            }
            Button(LocalizedStringKey(AccessL10nKey.commonActionCancel), role: .cancel) { }
        } message: {
            Text(LocalizedStringKey(AccessL10nKey.imageSourceDialogMessage))
        }
        .onChange(of: sourceHost?.selectedRequestID, initial: true) { _, requestID in
            guard let sourceHost, sourceHost.isCurrent(), let requestID,
                  let source = sourceHost.takeSelection(requestID) else { return }
            switch source {
            case .camera:
                openCameraFlow()
            case .gallery:
                isPhotoPickerPresented = true
            }
        }
        .photosPicker(
            isPresented: $isPhotoPickerPresented,
            selection: $selectedPhotoItem,
            matching: .images
        )
        .sheet(isPresented: $isCameraPresented) {
            ReguertaCameraCaptureView { image in
                isCameraPresented = false
                guard sourceHost?.isCurrent() != false, let image else { return }
                guard let data = image.jpegData(compressionQuality: 0.95) else {
                    onImageSelectionFailed()
                    return
                }
                onPickImageData(data)
            }
            .ignoresSafeArea()
        }
        .onChange(of: selectedPhotoItem) { _, newValue in
            guard sourceHost?.isCurrent() != false, let newValue else { return }
            Task { @MainActor in
                let imageData: Data?
                do {
                    imageData = try await newValue.loadTransferable(type: Data.self)
                } catch is CancellationError {
                    if selectedPhotoItem == newValue { selectedPhotoItem = nil }
                    return
                } catch {
                    imageData = nil
                }
                guard selectedPhotoItem == newValue else { return }
                selectedPhotoItem = nil
                guard !Task.isCancelled, sourceHost?.isCurrent() != false else { return }
                if let imageData {
                    onPickImageData(imageData)
                } else {
                    onImageSelectionFailed()
                }
            }
        }
    }

    private var imagePreview: some View {
        imagePreviewSurface
            .overlay {
                if let imageURL = URL(string: imageURLString), !imageURLString.isEmpty {
                    AsyncImage(url: imageURL) { phase in
                        if let image = phase.image {
                            let resizableImage = image.resizable()
                            if usesFitPreview {
                                resizableImage.scaledToFit()
                            } else {
                                resizableImage.scaledToFill()
                            }
                        } else {
                            placeholderPreview
                        }
                    }
                    .frame(width: previewSize, height: previewSize)
                    .clipShape(RoundedRectangle(cornerRadius: ReguertaImagePickerLayoutContract.previewCornerRadius))
                } else {
                    placeholderPreview
                }
            }
            .accessibilityHidden(true)
    }

    @ViewBuilder
    private var placeholderPreview: some View {
        if let placeholderAssetName, !placeholderAssetName.isEmpty {
            Image(placeholderAssetName)
                .resizable()
                .scaledToFill()
                .frame(width: previewSize, height: previewSize)
                .clipShape(RoundedRectangle(cornerRadius: ReguertaImagePickerLayoutContract.previewCornerRadius))
        } else {
            Image(systemName: placeholderSystemImage)
                .font(.system(size: previewSize * 0.3))
                .foregroundStyle(tokens.colors.textSecondary)
        }
    }

    @ViewBuilder
    private var interactiveImagePreview: some View {
        if selectsImageOnPreviewTap {
            Button {
                requestImageSource()
            } label: {
                imagePreview
                    .overlay {
                        if isUploading && !showsImageControls {
                            ProgressView()
                                .tint(tokens.colors.actionPrimary)
                        }
                    }
            }
            .buttonStyle(.plain)
            .disabled(isUploading)
            .accessibilityLabel(Text(LocalizedStringKey(AccessL10nKey.commonActionSelect)))
            .accessibilityHidden((usesIconControls && showsImageControls) || (overlaysControlsOnImage && isUploading))
        } else {
            imagePreview
        }
    }

    @ViewBuilder
    private var subtitleView: some View {
        if let subtitleKey, !subtitleKey.isEmpty {
            Text(LocalizedStringKey(subtitleKey))
                .font(tokens.typography.bodySecondary)
                .foregroundStyle(tokens.colors.textSecondary)
        }
    }

    private var imageControls: some View {
        HStack(spacing: centersActionsBelowImage ? tokens.spacing.md : tokens.spacing.sm) {
            if usesIconControls {
                ReguertaListActionIconButton(
                    systemImageName: "pencil",
                    accessibilityLabel: l10n(AccessL10nKey.commonActionSelect),
                    backgroundColor: tokens.colors.actionPrimary,
                    foregroundColor: tokens.colors.actionOnPrimary,
                    size: resolvedControlSize,
                    isEnabled: !isUploading
                ) {
                    requestImageSource()
                }

                if !imageURLString.isEmpty {
                    ReguertaListActionIconButton(
                        systemImageName: "trash",
                        accessibilityLabel: l10n(AccessL10nKey.commonClear),
                        backgroundColor: tokens.colors.feedbackError,
                        foregroundColor: tokens.colors.feedbackOnError,
                        size: resolvedControlSize,
                        isEnabled: !isUploading,
                        action: onClearImage
                    )
                }
            } else {
                reguertaButton(
                    LocalizedStringKey(AccessL10nKey.commonActionSelect),
                    variant: .secondary,
                    isEnabled: !isUploading,
                    fullWidth: false
                ) {
                    requestImageSource()
                }

                if !imageURLString.isEmpty {
                    reguertaButton(
                        LocalizedStringKey(AccessL10nKey.commonClear),
                        variant: .text,
                        isEnabled: !isUploading,
                        fullWidth: false,
                        action: onClearImage
                    )
                }
            }

            if isUploading && !overlaysControlsOnImage {
                ProgressView()
                    .tint(tokens.colors.actionPrimary)
            }
        }
        .shadow(
            color: tokens.colors.textPrimary.opacity(overlaysControlsOnImage ? 0.22 : 0),
            radius: overlaysControlsOnImage ? tokens.spacing.sm : 0,
            x: 0,
            y: overlaysControlsOnImage ? ReguertaImagePickerLayoutContract.overlayShadowYOffset : 0
        )
    }

    private func requestImageSource() {
        if let sourceHost {
            sourceHost.request()
        } else {
            isSourceDialogPresented = true
        }
    }

    private func openCameraFlow() {
        guard UIImagePickerController.isSourceTypeAvailable(.camera) else {
            onCameraUnavailable()
            return
        }

        switch AVCaptureDevice.authorizationStatus(for: .video) {
        case .authorized:
            isCameraPresented = true
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { granted in
                DispatchQueue.main.async {
                    guard sourceHost?.isCurrent() != false else { return }
                    if granted {
                        isCameraPresented = true
                    } else {
                        onCameraPermissionDenied()
                    }
                }
            }
        case .denied, .restricted:
            onCameraPermissionDenied()
        @unknown default:
            onCameraPermissionDenied()
        }
    }
}

private extension ReguertaImagePickerField {
    var imagePreviewSurface: some View {
        RoundedRectangle(cornerRadius: ReguertaImagePickerLayoutContract.previewCornerRadius)
            .fill(tokens.colors.surfaceSecondary)
            .frame(width: previewSize, height: previewSize)
    }

    var overlayImagePreview: some View {
        ZStack {
            interactiveImagePreview
                .opacity(isUploading ? 0 : 1)
            if isUploading {
                imagePreviewSurface
                    .overlay {
                        ProgressView()
                            .tint(tokens.colors.actionPrimary)
                            .accessibilityLabel(Text(LocalizedStringKey(AccessL10nKey.imageUploading)))
                    }
            }
        }
    }
}

#Preview("Image picker icon controls", traits: .modifier(ReguertaDesignSystemPreviewModifier())) {
    ReguertaImagePickerField(
        tokens: .light,
        imageURLString: "",
        isUploading: false,
        placeholderSystemImage: "person.fill",
        subtitleKey: nil,
        onPickImageData: { _ in },
        onClearImage: {},
        onImageSelectionFailed: {},
        onCameraPermissionDenied: {},
        onCameraUnavailable: {},
        usesIconControls: true,
        overlaysControlsOnImage: true,
        previewSize: 160,
        usesFitPreview: true,
        controlSize: 38
    )
}

private struct ReguertaCameraCaptureView: UIViewControllerRepresentable {
    let onCapture: (UIImage?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let picker = UIImagePickerController()
        picker.sourceType = .camera
        picker.cameraCaptureMode = .photo
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIImagePickerController, context: Context) {}

    func makeCoordinator() -> Coordinator { Coordinator(onCapture: onCapture) }

    final class Coordinator: NSObject, UINavigationControllerDelegate, UIImagePickerControllerDelegate {
        private let onCapture: (UIImage?) -> Void

        init(
            onCapture: @escaping (UIImage?) -> Void
        ) {
            self.onCapture = onCapture
        }

        func imagePickerController(
            _ picker: UIImagePickerController,
            didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]
        ) {
            let image = info[.originalImage] as? UIImage
            onCapture(image)
        }

        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) {
            onCapture(nil)
        }
    }
}
