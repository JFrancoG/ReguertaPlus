"""Wire the application navigation in disposable Release copies only."""
from pathlib import Path


def stage_ios(ios, edit):
    env = ios / "Reguerta/App/ReguertaAppEnvironment.swift"
    edit(env, "configuration: ReguertaAppConfiguration = .preview,\n        developmentTimeMachine injectedDevelopmentTimeMachine: DevelopmentTimeMachine? = nil",
         """configuration: ReguertaAppConfiguration = .preview,
        developmentTimeMachine injectedDevelopmentTimeMachine: DevelopmentTimeMachine? = nil,
        trialMembers: [Member]? = nil,
        trialProducts: [Product] = []""")
    edit(env, 'let memberRepository = InMemoryMemberRepository()\n        let notificationRepository = InMemoryNotificationRepository()',
         'let memberRepository = InMemoryMemberRepository(items: trialMembers)\n        let notificationRepository = InMemoryNotificationRepository()')
    edit(env, 'products: .preview(nowMillisProvider: nowMillisProvider),',
         '''products: .preview(
                        productRepository: InMemoryProductRepository(items: trialProducts),
                        memberRepository: memberRepository,
                        nowMillisProvider: nowMillisProvider
                    ),''')
    edit(env, 'let freshnessDependencies = MyOrderFreshnessFeatureDependencies.preview(\n            nowProvider: nowMillisProvider\n        )',
         'let freshnessDependencies = makeUITestingFreshnessDependencies(nowProvider: nowMillisProvider)')


def stage_android(java, edit):
    home = java / "presentation/home/ReguertaRootHomeRoute.kt"
    edit(home, '    installedVersion: String,\n) {\n    val context = LocalContext.current',
         '''    installedVersion: String,
    trialSubmit: ((String, com.reguerta.user.presentation.orders.MyOrderCartSnapshot) -> Unit)? = null,
) {
    val context = LocalContext.current''')
    edit(home, '        val previousDestination = currentDestination', '''        if (trialSubmit != null && destination !in setOf(HomeDestination.DASHBOARD, HomeDestination.MY_ORDER)) return
        val previousDestination = currentDestination''')
    edit(home, '                    routeEntryRequests = myOrderRouteEntryRequests,',
         '''                    routeEntryRequests = myOrderRouteEntryRequests,
                    developCheckout = trialSubmit,''')
