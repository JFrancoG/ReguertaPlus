package com.reguerta.user.presentation.shifts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.reguerta.user.domain.calendar.DeliveryCalendarOverride
import com.reguerta.user.domain.shifts.ShiftAssignment
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun rememberShiftRequestNowMillis(
    nowMillis: Long,
    requestShifts: List<ShiftAssignment>,
    deliveryCalendarOverrides: List<DeliveryCalendarOverride>,
    tracksWallClock: Boolean,
    readNowMillis: () -> Long,
): Long {
    if (!tracksWallClock || requestShifts.isEmpty()) return nowMillis

    // The Activity can be destroyed before the flow finishes unregistering its receiver.
    val context = LocalContext.current.applicationContext
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val readCurrentTime by rememberUpdatedState(readNowMillis)
    var requestNowMillis by remember(nowMillis) { mutableLongStateOf(nowMillis) }
    LaunchedEffect(context, lifecycle, nowMillis, requestShifts, deliveryCalendarOverrides) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            context.clockChanges().collectLatest {
                var now = readCurrentTime()
                requestNowMillis = now
                val starts = requestShifts.map { it.effectiveDateMillis(deliveryCalendarOverrides) }.distinct().sorted()
                for (start in starts) {
                    while (now < start) {
                        delay(start - now)
                        now = readCurrentTime()
                        requestNowMillis = now
                    }
                }
            }
        }
    }
    return requestNowMillis
}

private fun Context.clockChanges() = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    val filter = IntentFilter(Intent.ACTION_TIME_CHANGED).apply {
        addAction(Intent.ACTION_TIMEZONE_CHANGED)
    }
    ContextCompat.registerReceiver(this@clockChanges, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    trySend(Unit)
    awaitClose { this@clockChanges.unregisterReceiver(receiver) }
}
