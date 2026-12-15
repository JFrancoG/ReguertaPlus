#if DEBUG
import Foundation
import Testing
@testable import Reguerta

struct DevelopAccessDiagnosticTests {
    @Test func storesOnlyRecognizedErrorCodesAndReplacesThePreviousAttempt() throws {
        let directory = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: false)
        defer { try? FileManager.default.removeItem(at: directory) }
        let url = directory.appending(path: "develop-access-diagnostic.json")
        let diagnostic = DevelopAccessDiagnostic(directory: directory)
        let first = UUID()
        let second = UUID()
        let failingURL = try #require(URL(string: "https://private.invalid/token"))
        let raw = NSError(domain: "FIRAuthErrorDomain", code: 17020, userInfo: [
            NSLocalizedDescriptionKey: "private@example.org",
            NSUnderlyingErrorKey: NSError(domain: "FIRAuthInternalErrorDomain", code: 3, userInfo: [
                NSUnderlyingErrorKey: NSError(domain: NSURLErrorDomain, code: -1009, userInfo: [
                    NSURLErrorFailingURLErrorKey: failingURL
                ])
            ])
        ])

        diagnostic.begin(first)
        diagnostic.record(.authenticationFailed, error: raw, attempt: first)
        let original = try String(contentsOf: url, encoding: .utf8)
        let relaunched = DevelopAccessDiagnostic(directory: directory)
        relaunched.recordVersionDecision(.versionTimedOut)
        relaunched.recordVersion(.versionLoaded)
        #expect(try String(contentsOf: url, encoding: .utf8) == original)
        let versionURL = directory.appending(path: "develop-version-diagnostic.json")
        let version = try String(contentsOf: versionURL, encoding: .utf8)
        #expect(version.contains("versionTimedOut") && version.contains("versionLoaded"))
        for expected in ["FIRAuthErrorDomain", "17020", "FIRAuthInternalErrorDomain", "NSURLErrorDomain", "-1009"] {
            #expect(original.contains(expected))
        }
        #expect(!original.contains("private"))
        diagnostic.begin(second)
        diagnostic.record(.authenticationFailed, error: raw, attempt: first)
        let unknown = NSError(domain: "private@example.org", code: 54321)
        diagnostic.record(.resolutionFailed, error: unknown, attempt: second)
        let replacement = try String(contentsOf: url, encoding: .utf8)
        #expect(replacement.contains("resolutionFailed"))
        for excluded in ["authenticationFailed", "17020", "-1009", "private", "54321"] {
            #expect(!replacement.contains(excluded))
        }
    }
}
#endif
