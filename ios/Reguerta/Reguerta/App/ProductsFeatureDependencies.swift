import FirebaseFirestore
import Foundation

struct ProductsFeatureDependencies {
    let productRepository: any ProductRepository
    let ecocestaPricingRepository: any EcocestaPricingRepository
    let ecocestaPricingAdministration: (any EcocestaPricingAdministrationRepository)?
    let memberRepository: any MemberRepository
    let seasonalCommitmentRepository: any SeasonalCommitmentRepository
    let imagePipelineManager: any ImagePipelineManager
    let nowMillisProvider: @MainActor () -> Int64

    static func live(
        configuration: ReguertaAppConfiguration,
        db: Firestore,
        functionsClient: AuthenticatedFirebaseFunctionsClient,
        imagePipelineManager: any ImagePipelineManager,
        nowMillisProvider: @escaping @MainActor () -> Int64
    ) -> ProductsFeatureDependencies {
        if configuration.productData == .mock {
            return ProductsFeatureDependencies(
                productRepository: InMemoryProductRepository(items: mockProductData),
                ecocestaPricingRepository: UnscheduledEcocestaPricingRepository(),
                ecocestaPricingAdministration: nil,
                memberRepository: InMemoryMemberRepository(),
                seasonalCommitmentRepository: InMemorySeasonalCommitmentRepository(),
                imagePipelineManager: imagePipelineManager,
                nowMillisProvider: nowMillisProvider
            )
        }

        return ProductsFeatureDependencies(
            productRepository: FirestoreProductRepository(firebaseAppName: db.app.name),
            ecocestaPricingRepository: FirestoreEcocestaPricingRepository(firebaseAppName: db.app.name),
            ecocestaPricingAdministration: FirebaseEcocestaPricingAdministrationRepository(client: functionsClient),
            memberRepository: FirestoreMemberRepository(firebaseAppName: db.app.name),
            seasonalCommitmentRepository: FirestoreSeasonalCommitmentRepository(firebaseAppName: db.app.name),
            imagePipelineManager: imagePipelineManager,
            nowMillisProvider: nowMillisProvider
        )
    }

    static func preview(
        productRepository: InMemoryProductRepository = InMemoryProductRepository(),
        memberRepository: InMemoryMemberRepository = InMemoryMemberRepository(),
        seasonalCommitmentRepository: InMemorySeasonalCommitmentRepository = InMemorySeasonalCommitmentRepository(),
        imagePipelineManager: any ImagePipelineManager = NoOpImagePipelineManager(),
        nowMillisProvider: @escaping @MainActor () -> Int64 = { 0 }
    ) -> ProductsFeatureDependencies {
        ProductsFeatureDependencies(
            productRepository: productRepository,
            ecocestaPricingRepository: UnscheduledEcocestaPricingRepository(),
            ecocestaPricingAdministration: nil,
            memberRepository: memberRepository,
            seasonalCommitmentRepository: seasonalCommitmentRepository,
            imagePipelineManager: imagePipelineManager,
            nowMillisProvider: nowMillisProvider
        )
    }

    static func uiTesting(
        memberRepository: InMemoryMemberRepository,
        nowMillisProvider: @escaping @MainActor () -> Int64
    ) -> ProductsFeatureDependencies {
        ProductsFeatureDependencies(
            productRepository: InMemoryProductRepository(
                items: mockProductData
            ),
            ecocestaPricingRepository: UnscheduledEcocestaPricingRepository(),
            ecocestaPricingAdministration: nil,
            memberRepository: memberRepository,
            seasonalCommitmentRepository: InMemorySeasonalCommitmentRepository(),
            imagePipelineManager: NoOpImagePipelineManager(),
            nowMillisProvider: nowMillisProvider
        )
    }

    private static let mockProductData: [Product] = [
        Product(
            id: "mock_tomatoes",
            vendorId: "member_producer_001",
            companyName: "Riscos Altos",
            name: "Tomatoes",
            description: "Mock ordering product for UI tests.",
            productImageUrl: nil,
            price: 2.50,
            pricingMode: .fixed,
            unitName: "unit",
            unitAbbreviation: "ud",
            unitPlural: "units",
            unitQty: 1,
            packContainerName: nil,
            packContainerAbbreviation: nil,
            packContainerPlural: nil,
            packContainerQty: nil,
            isAvailable: true,
            stockMode: .infinite,
            stockQty: nil,
            isEcoBasket: false,
            isCommonPurchase: false,
            commonPurchaseType: nil,
            archived: false,
            createdAtMillis: 1_000,
            updatedAtMillis: 1_000
        )
    ]
}
