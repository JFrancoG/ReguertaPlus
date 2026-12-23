"""Compile the native date and cart predicates without linking Firebase or UI frameworks."""
import os
import subprocess as sp
from datetime import datetime, timedelta
from pathlib import Path
from zoneinfo import ZoneInfo

lab = Path(os.environ["LAB"])
legacy_ios = Path(os.environ["LEGACY_IOS"])
legacy_android = Path(os.environ["LEGACY_ANDROID"])
ios = Path("../ios/Reguerta/Reguerta")
android = Path("../android/Reguerta/app/src/main/java/com/reguerta/user")
parts = (lab / "calendar.txt").read_text().split()
millis = list(map(int, parts[:4]))
before, changed, restored = parts[4:]
delivery = {"TUE": 5, "THU": 7}[changed]
zone = ZoneInfo("Europe/Madrid")
cases = []


def add(date, legacy, override, home=None):
    now = datetime.fromisoformat("2027-01-" + date).replace(tzinfo=zone)
    home = datetime.fromisoformat("2027-01-" + home).replace(tzinfo=zone) if home else now
    cases.append((round(now.timestamp()*1000), legacy, int(override), int(home.timestamp()*1000)))


for day in range(1, 19):
    for hour in ("00:00:00", "12:00:00", "23:59:59.999"):
        add(f"{day:02}T{hour}", before if day <= 3 else changed if day <= 10 else restored, True)
add(f"{delivery+1:02}T10:00:00", before, False)  # stale config or early global rollback
add(f"{delivery+1:02}T10:00:00", changed, True, f"{delivery:02}T22:00:00")  # Android home retained across midnight
add(f"{delivery+2:02}T00:00:00", changed, True, f"{delivery+1:02}T22:00:00")
add("15T10:00:00", changed, True)  # global rollback not received
inputs = "".join(" ".join(map(str, row)) + "\n" for row in cases)


def section(text, start, end):
    pos = text.index(start)
    return text[pos:text.index(end, pos)] + "\n"


def block(text, start, indent=""):
    return section(text, start, "\n" + indent + "}") + "\n}\n"


def execute(cmd):
    return sp.check_output(cmd, input=inputs, text=True).splitlines()


def swift():
    orders = ios / "Presentation/Orders"
    derived = (orders / "MyOrderRouteViewModel+DerivedState.swift").read_text()
    old = legacy_ios / "App/Main"
    reserved = block((old / "MainVM.swift").read_text(), "func isTodayReservedDay()", "    ")
    consult = block((old / "SideMenuFunctions/Products/ProductsVM.swift").read_text(),
                    "func isMondayToDeliveryDay()", "    ")
    source = """import Foundation
struct ShiftAssignment {}
struct Delivery { let day: WeekDay; func execute() -> WeekDay { day } }
struct Legacy {
    let getDeliveryDayUseCase: Delivery
    let now: Date
""" + (reserved+consult).replace("Date()", "now") + "}\n"
    source += "extension Date {\n" + block((legacy_ios/"Common/Extensions/Extensions.swift").read_text(),
                                            "var dayOfWeek: DayOfWeek", "    ") + "}\n"
    source += block((ios/"Domain/Orders/MyOrderModels.swift").read_text(), "struct MyOrderConsultaWindow")
    source += """struct Cart {
    let consultaWindow: MyOrderConsultaWindow
    var isConsultaPhase: Bool { consultaWindow.isConsultaPhase }
    let hasConfirmedOrder = false, hasPendingConfirmedEdits = false, isViewingConfirmedOrder = false
    let isSubmittingCheckout = false, selectedUnits = 1, previousOrderState = Previous()
    struct Previous { let isLoaded = false }
"""
    for name in ("isReadOnlyConfirmedView", "shouldShowDatabaseOrderSummary", "isReadOnlyMode", "canSubmitCheckout"):
        source += block(derived, "var " + name + ":", "    ")
    source += """}
let special = DeliveryCalendarOverride.weeklyException(weekKey:"2027-W01",weekday:.thursday,
    updatedByUserId:"demo", updatedAtMillis:0)!
precondition([special.deliveryDateMillis,special.ordersBlockedDateMillis,special.ordersOpenAtMillis,
    special.ordersCloseAtMillis] == EXPECTED)
while let line = readLine() {
    let a = line.split(separator:" ")
    let now = Date(timeIntervalSince1970:Double(a[0])! / 1000)
    let old = Legacy(getDeliveryDayUseCase:Delivery(day:WeekDay(rawValue:String(a[1]))!), now:now)
    let window = resolveMyOrderConsultaWindow(defaultDeliveryDayOfWeek:.wednesday,
        deliveryCalendarOverrides:a[2]=="1" ? [special] : [], shifts:[], now:now)
    let cart = Cart(consultaWindow:window)
    precondition(window.allowsCheckout(for: window.currentWeekKey) == cart.canSubmitCheckout)
    precondition(!window.allowsCheckout(for: window.previousWeekKey))
    print(old.isTodayReservedDay() ? "reserved" : old.isMondayToDeliveryDay() ? "previous" : "open",
          cart.canSubmitCheckout ? "open" : window.isProducerDay ? "reserved" : "previous",window.previousWeekKey)
}
""".replace("EXPECTED", str(millis))
    if changed == "TUE":
        source = source.replace("weekday:.thursday", "weekday:.tuesday")
    (lab/"main.swift").write_text(source)
    sp.run(["swiftc", lab/"main.swift", legacy_ios/"Domain/Enums/WeekDay.swift",
            legacy_ios/"Domain/Enums/DayOfWeek.swift", ios/"Domain/Calendar/BusinessCalendar.swift",
            ios/"Domain/Calendar/DeliveryCalendarOverride.swift",ios/"Domain/Orders/OrderConsultationWindowPolicy.swift",
            "-o",lab/"ios"], check=True)
    return execute([lab/"ios"])


def kotlin():
    cache = Path(os.environ["GRADLE_CACHE"])
    def jar(group, artifact, version):
        return next((cache/group/artifact/version).glob("*/*.jar"))
    jars = [jar("org.jetbrains.kotlin", "kotlin-"+a, "2.3.21") for a in
            ["stdlib","compiler-embeddable","script-runtime","reflect","daemon-embeddable"]]
    jars += [jar("org.jetbrains.kotlinx","kotlinx-coroutines-core-jvm","1.10.2"),
             jar("org.jetbrains","annotations","13.0")]
    route = (android/"presentation/orders/ReguertaRootMyOrderRoute.kt").read_text()
    config = (android/"presentation/root/SessionViewModelSupport.kt").read_text()
    old = legacy_android/"presentation/src/main/java/com/reguerta/presentation/screen"
    vm = (old/"new_order/NewOrderViewModel.kt").read_text()
    assert "state.currentDay.toWeekDay().isReservedDayFor(state.deliveryDay)" in (old/"home/HomeScreen.kt").read_text()
    source = """import java.time.*
import java.time.temporal.WeekFields
import java.util.Locale
import com.reguerta.domain.enums.*
import com.reguerta.user.domain.calendar.*
class ShiftAssignment
sealed interface MyOrderPreviousOrderState {
    object Empty: MyOrderPreviousOrderState
    class Loaded: MyOrderPreviousOrderState
}
"""
    source += block(vm, "private fun isNewOrderBranch(", "    ")
    source += section(config, "internal fun buildDeliveryCalendarOverride(", "internal fun DeliveryWeekday.toDayOfWeek")
    source += block(config, "internal fun DeliveryWeekday.toDayOfWeek")
    source += block(route, "internal data class MyOrderConsultaWindow(")
    source += section(route,"private fun resolveMyOrderConsultaWindow(", "private suspend fun fetchPreviousWeekOrderSnapshot")
    source += block(route,"private fun LocalDate.toIsoWeekKey()")
    source += """fun main(){
    val special = buildDeliveryCalendarOverride("2027-W01",DeliveryWeekday.THURSDAY,"demo",0L)!!
    check(listOf(special.deliveryDateMillis,special.ordersBlockedDateMillis,special.ordersOpenAtMillis,
        special.ordersCloseAtMillis)==listOf(EXPECTED))
    generateSequence(::readLine).forEach { line ->
    val a = line.split(" ")
    val now = Instant.ofEpochMilli(a[0].toLong())
    val today = now.atZone(ZoneId.systemDefault()).dayOfWeek
    val currentDay = Instant.ofEpochMilli(a[3].toLong()).atZone(ZoneId.systemDefault()).dayOfWeek
    val deliveryDay = parseDeliveryDay(a[1])
    val old = if(currentDay.toWeekDay().isReservedDayFor(deliveryDay)) "reserved"
        else if(isNewOrderBranch(today,deliveryDay)) "open" else "previous"
    val result = resolveMyOrderConsultaWindow(DeliveryWeekday.WEDNESDAY,
        if(a[2]=="1") listOf(special) else emptyList(),emptyList(),now)
    val consultaWindow = result
    val isConsultaPhase = result.isConsultaPhase
    val hasConfirmedOrder=false
    val hasPendingConfirmedEdits=false
    val previousOrderState:MyOrderPreviousOrderState=MyOrderPreviousOrderState.Empty
    val isReadOnlyConfirmedView=false
    val isSubmittingCheckout=false
    val checkoutLocked=false
    val selectedUnits=1
""".replace("EXPECTED", ",".join(str(i)+"L" for i in millis))
    source += section(route,"val shouldShowDatabaseOrderSummary =", "LaunchedEffect(isReadOnlyMode)")
    source += section(route,"val canSubmitOrder =", "val cartTotal =")
    source += """    check(result.allowsCheckout(result.currentWeekKey) == canSubmitOrder)
    check(!result.allowsCheckout(result.previousWeekKey))
    println(old+" "+(if(canSubmitOrder) "open" else if(result.isProducerDay) "reserved" else "previous")+" "+result.previousWeekKey)
    }
}
"""
    if changed == "TUE":
        source = source.replace("DeliveryWeekday.THURSDAY,\"demo", "DeliveryWeekday.TUESDAY,\"demo")
    (lab/"Probe.kt").write_text(source)
    sp.run(["java","-cp",os.pathsep.join(map(str,jars)),"org.jetbrains.kotlin.cli.jvm.K2JVMCompiler",
            "-no-stdlib","-no-reflect","-cp",jars[0],"-d",lab/"probe.jar",lab/"Probe.kt",
            android/"domain/calendar/DeliveryCalendarOverride.kt",
            legacy_android/"domain/src/main/java/com/reguerta/domain/enums/WeekDay.kt"],check=True)
    return execute(["java","-Duser.timezone=Europe/Madrid","-cp",str(lab/"probe.jar")+":"+str(jars[0]),"ProbeKt"])


ios_rows, android_rows = swift(), kotlin()
assert len(ios_rows)==len(android_rows)==len(cases)
for i, ((stamp,day,override,home),s,k) in enumerate(zip(cases,ios_rows,android_rows)):
    now = datetime.fromtimestamp(stamp/1000,zone)
    previous = (now-timedelta(days=7)).strftime("%G-W%V")
    assert s.split()[2]==k.split()[2]==previous
    if i%3==0 or i>=54:
        print(now.isoformat(),day,override,s,k)
    # Characterize both the intended calendar and observed discrepancies separately.
    if i < 54:
        expected = "open" if now.day in (1,2,3,15,16,17) or delivery+2 <= now.day <= 10 else (
            "reserved" if now.day in (delivery+1,14) else "previous")
        assert s == k, (now,s,k)
        assert s.split()[:2] == [expected,expected], (now,s,k,expected)

# Without an exception the default calendar applies. A cached legacy home may lag behind.
stale = "open open" if changed == "THU" else "previous previous"
assert ios_rows[-4].startswith(stale) and android_rows[-4].startswith(stale)
for rows in (ios_rows, android_rows):
    assert [r.split()[1] for r in rows[-3:]] == ["reserved", "open", "open"]
if changed == "THU":
    assert android_rows[-3].startswith("open ")
    assert android_rows[-2].startswith("reserved ")
    assert all(r[-1].startswith("reserved open") for r in (ios_rows, android_rows))
print("PASS", changed, len(cases), "cases per platform including producer day and Wednesday return")
