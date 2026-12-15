import CryptoKit
import Foundation

struct MemberDraft: Equatable {
    var displayName = ""
    var email = ""
    var companyName = ""
    var phoneNumber = ""
    var isMember = true
    var isProducer = false
    var isAdmin = false
    var isCommonPurchaseManager = false
    var isActive = true
}

enum MemberDraftValidationError: Error, Equatable {
    case insufficientPermission
    case displayNameEmailRequired
    case selectRole
    case producerCompanyRequired
    case memberExists

    @MainActor var feedbackKey: String {
        switch self {
        case .insufficientPermission:
            AccessL10nKey.feedbackOnlyAdminCreate
        case .displayNameEmailRequired:
            AccessL10nKey.feedbackDisplayNameEmailRequired
        case .selectRole:
            AccessL10nKey.feedbackSelectRole
        case .producerCompanyRequired:
            AccessL10nKey.feedbackProducerCompanyRequired
        case .memberExists:
            AccessL10nKey.feedbackMemberExists
        }
    }
}

struct MemberDraftValidation: Equatable {
    let normalizedEmail: String
    let roles: Set<MemberRole>
}

extension MemberDraft {
    mutating func setProducerSelection(_ isSelected: Bool) {
        isProducer = isSelected
        if !isSelected {
            isCommonPurchaseManager = false
            companyName = ""
        }
    }

    mutating func setCommonPurchaseManagerSelection(_ isSelected: Bool, commonPurchasesCompanyName: String) {
        isCommonPurchaseManager = isSelected
        if isSelected {
            isProducer = true
            companyName = commonPurchasesCompanyName
        }
    }

    var trimmedDisplayName: String {
        displayName.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    var builtRoles: Set<MemberRole> {
        var roles: Set<MemberRole> = []
        if isMember { roles.insert(.member) }
        if isProducer { roles.insert(.producer) }
        if isAdmin { roles.insert(.admin) }
        return roles
    }

    func normalizedCompanyName(roles: Set<MemberRole>) -> String? {
        guard roles.contains(.producer) else { return nil }
        let trimmed = companyName.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    var normalizedPhoneNumber: String? {
        let trimmed = phoneNumber.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }

    var hasRequiredFields: Bool {
        requiredFieldsError(normalizedEmail: normalizeMemberEmail(email), roles: builtRoles) == nil
    }

    func validated(
        editingMemberId: String?,
        members: [Member],
        canManageMembers: Bool
    ) -> Result<MemberDraftValidation, MemberDraftValidationError> {
        guard canManageMembers else {
            return .failure(.insufficientPermission)
        }

        let normalizedEmail = normalizeMemberEmail(email)
        let roles = builtRoles
        if let error = requiredFieldsError(normalizedEmail: normalizedEmail, roles: roles) {
            return .failure(error)
        }

        guard !members.contains(where: { $0.normalizedEmail == normalizedEmail && $0.id != editingMemberId }) else {
            return .failure(.memberExists)
        }

        return .success(MemberDraftValidation(normalizedEmail: normalizedEmail, roles: roles))
    }

    private func requiredFieldsError(normalizedEmail: String, roles: Set<MemberRole>) -> MemberDraftValidationError? {
        if trimmedDisplayName.isEmpty || normalizedEmail.isEmpty {
            return .displayNameEmailRequired
        }
        if roles.isEmpty {
            return .selectRole
        }
        if roles.contains(.producer), normalizedCompanyName(roles: roles) == nil {
            return .producerCompanyRequired
        }
        return nil
    }
}

extension Member {
    func toDraft() -> MemberDraft {
        MemberDraft(
            displayName: displayName,
            email: normalizedEmail,
            companyName: companyName ?? "",
            phoneNumber: phoneNumber ?? "",
            isMember: roles.contains(.member),
            isProducer: roles.contains(.producer),
            isAdmin: roles.contains(.admin),
            isCommonPurchaseManager: isCommonPurchaseManager,
            isActive: isActive
        )
    }
}

func buildMemberId(from normalizedEmail: String) -> String {
    let canonicalEmail = normalizeMemberEmail(normalizedEmail)
    let sanitized = canonicalEmail
        .replacingOccurrences(of: "[^a-z0-9]+", with: "_", options: .regularExpression)
        .trimmingCharacters(in: CharacterSet(charactersIn: "_"))
    let suffix = sanitized.isEmpty ? "member" : String(sanitized.prefix(40))
    let digest = SHA256.hash(data: Data(canonicalEmail.utf8))
        .map { String(format: "%02x", $0) }
        .joined()
    return "member_\(suffix)_\(digest.prefix(10))"
}

func normalizeMemberEmail(_ email: String) -> String {
    email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
}

extension Member {
    func replacing(
        displayName: String? = nil,
        companyName: String?? = nil,
        phoneNumber: String?? = nil,
        normalizedEmail: String? = nil,
        roles: Set<MemberRole>? = nil,
        isActive: Bool? = nil,
        isCommonPurchaseManager: Bool? = nil
    ) -> Member {
        Member(
            id: id,
            displayName: displayName ?? self.displayName,
            companyName: companyName ?? self.companyName,
            phoneNumber: phoneNumber ?? self.phoneNumber,
            normalizedEmail: normalizedEmail ?? self.normalizedEmail,
            authUid: authUid,
            roles: roles ?? self.roles,
            isActive: isActive ?? self.isActive,
            producerCatalogEnabled: producerCatalogEnabled,
            isCommonPurchaseManager: isCommonPurchaseManager ?? self.isCommonPurchaseManager,
            producerParity: producerParity,
            ecoCommitmentMode: ecoCommitmentMode,
            ecoCommitmentParity: ecoCommitmentParity
        )
    }
}
