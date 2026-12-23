"""Stage internal-only source copies. Never modify a store target in place."""
from pathlib import Path
import json, os, plistlib, shutil, subprocess
source = Path(__file__).resolve().parent
repo = source.parents[3]
config = Path(os.environ["M"])
out = Path(os.environ["B"]).resolve()
if not out.is_dir() or any(out.is_relative_to(root) for root in (repo, config.resolve())):
    raise ValueError("Choose a private staging directory outside both checkouts")
if any((out / platform).exists() for platform in ("ios", "android")):
    raise FileExistsError("Use a fresh directory, never overlay an existing application")
os.umask(0o077)
def edit(path, old, new):
    data = path.read_text()
    assert data.count(old) == 1, (path, old)
    path.write_text(data.replace(old, new))
def stage(platform):
    dest = out / platform
    subprocess.run(["rsync", "-a", "--exclude=build/", "--exclude=.gradle/", "--exclude=.kotlin/",
                    "--exclude=xcuserdata/", "--exclude=keystore.properties", "--exclude=local.properties",
                    "--exclude=*.keystore", "--exclude=google-services.json", "--exclude=Firebase/",
                    str(repo / platform / "Reguerta") + "/", str(dest) + "/"], check=True)
    return dest
ios = stage("ios")
bundle = "com.plusprojects.Reguerta.w01rc"
proj = ios / "Reguerta.xcodeproj/project.pbxproj"
edit(proj, "PRODUCT_BUNDLE_IDENTIFIER = com.plusprojects.Reguerta;", f"PRODUCT_BUNDLE_IDENTIFIER = {bundle};")
edit(proj, 'INFOPLIST_KEY_CFBundleDisplayName = "La RegÜerta";', 'INFOPLIST_KEY_CFBundleDisplayName = "Regüerta+ W01";')
edit(proj, "Firebase/Release/GoogleService-Info.plist", "Firebase/Internal/GoogleService-Info.plist")
info = ios / "Reguerta/Info.plist"
settings = plistlib.loads(info.read_bytes())
settings.update(FIREBASE_ANALYTICS_COLLECTION_DEACTIVATED=True, FirebaseMessagingAutoInitEnabled=False,
                FirebaseCrashlyticsCollectionEnabled=False, FirebaseDataCollectionDefaultEnabled=False)
info.write_bytes(plistlib.dumps(settings))
options = plistlib.loads((config / "ios/Reguerta/Firebase/Debug/GoogleService-Info.plist").read_bytes())
assert options["PROJECT_ID"] == "reguerta-9f27f" and options["BUNDLE_ID"] == "com.plusprojects.Reguerta.debug"
options.update(BUNDLE_ID=bundle, IS_ANALYTICS_ENABLED=False)
plist = ios / "Firebase/Internal/GoogleService-Info.plist"
plist.parent.mkdir(parents=True, exist_ok=True)
plist.write_bytes(plistlib.dumps(options))
edit(ios / "Reguerta/Data/Firestore/RuntimeSessionEnvironmentStore.swift", "        .production\n", "        .develop\n")
shutil.copyfile(source / "W01App.swift", ios / "Reguerta/ReguertaApp.swift")
android = stage("android")
app = android / "app"
package = "com.reguerta.user.w01rc"
edit(app / "build.gradle.kts", "applicationId = MyConfig.APPLICATION_ID", f'applicationId = "{package}"')
edit(app / "build.gradle.kts", "    alias(libs.plugins.firebase.crashlytics)", "")
edit(app / "src/main/java/com/reguerta/user/data/firestore/ReguertaFirestorePath.kt",
     "            ReguertaFirestoreEnvironment.PRODUCTION", "            ReguertaFirestoreEnvironment.DEVELOP")
options = json.loads((config / "android/Reguerta/app/google-services.json").read_text())
assert options["project_info"]["project_id"] == "reguerta-9f27f"
client, = [c for c in options["client"] if c["client_info"]["android_client_info"]["package_name"] == "com.reguerta.user.debug"]
client["client_info"]["android_client_info"]["package_name"] = package
options["client"] = [client]
(app / "google-services.json").write_text(json.dumps(options))
shutil.copyfile(source / "AndroidManifest.xml", app / "src/main/AndroidManifest.xml")
shutil.copyfile(source / "W01Activity.kt", app / "src/main/java/com/reguerta/user/MainActivity.kt")
# The internal bundle has no push entitlement or device registration.
(ios / "Reguerta/Reguerta.entitlements").write_bytes(plistlib.dumps({}))
proj.write_text(proj.read_text().replace("CODE_SIGN_ENTITLEMENTS = Reguerta/Reguerta.entitlements;", 'CODE_SIGN_ENTITLEMENTS = "";'))
for dep in ["analytics", "crashlytics"]:
    edit(app / "build.gradle.kts", f"    implementation(libs.firebase.{dep})\n", "")
# Keep Gradle's separate debug-only unit and lint lanes resolvable.
client["client_info"]["android_client_info"]["package_name"] = package + ".debug"
(app / "src/debug/google-services.json").write_text(json.dumps(options))
java = app / "src/main/java/com/reguerta/user"
# Only public profiles are needed even when the approved tester is also an admin.
edit(java / "data/access/FirestoreMemberRepository.kt",
     "val canReadPrivateMembers = member.canManageMembers", "val canReadPrivateMembers = false")
edit(ios / "Reguerta/Data/Access/FirestoreMemberRepository.swift",
     "if member.canManageMembers {", "if environment != .develop && member.canManageMembers {")
# Never fetch remote images or enable purchases for the shared catalog.
edit(java / "data/products/FirestoreProductRepository.kt",
     'productImageUrl = data.optionalString("productImageUrl"),', 'productImageUrl = null,')
edit(ios / "Reguerta/Data/Products/FirestoreProductRepository.swift",
     'productImageUrl: try optionalString(data, field: "productImageUrl"),', 'productImageUrl: nil,')
edit(java / "presentation/orders/ReguertaRootMyOrderRoute.kt",
     'isEditable = !checkoutLocked && !isReadOnlyMode,',
     'isEditable = !checkoutLocked && !isReadOnlyMode && product.id in setOf("newfarmapple", "w01pear", "w01basket", "w01visual"),')
edit(ios / "Reguerta/Presentation/Orders/MyOrderRouteViewModel+Actions.swift",
     '    func canIncrease(product: Product, currentQuantity: Int) -> Bool {',
     '    func canIncrease(product: Product, currentQuantity: Int) -> Bool {\n        guard ["newfarmapple", "w01pear", "w01basket", "w01visual"].contains(product.id) else { return false }')
edit(ios / "Reguerta/Data/Access/FirebaseAuthorizedMemberResolver.swift",
     'guard response.authorized else {',
     'guard response.authorized, requestedEnvironment == .develop, response.environment == .develop else {')
# The shared catalog is browse-only. Only the private inventory belongs to the trial order.
# Never apply this selection to a normal order or change the shared commitment policy.
def trial_inventory(path, anchor, old, new):
    data = path.read_text()
    assert data.count(anchor) == 1
    head, tail = data.split(anchor)
    assert old in tail.split(")", 1)[0]
    path.write_text(head + anchor + tail.replace(old, new, 1))
trial_inventory(java / "presentation/orders/ReguertaRootMyOrderRoute.kt",
                "val validationResult = validateMyOrderCheckout(", "products = products,",
                'products = products.filter { it.id in setOf("newfarmapple", "w01pear", "w01basket", "w01visual") },')
trial_inventory(ios / "Reguerta/Presentation/Orders/MyOrderRouteViewModel+Actions.swift",
                "let validation = validateMyOrderCheckout(", "products: products,",
                'products: products.filter { ["newfarmapple", "w01pear", "w01basket", "w01visual"].contains($0.id) },')

from shell import stage_android, stage_ios
stage_ios(ios, edit)
stage_android(java, edit)
