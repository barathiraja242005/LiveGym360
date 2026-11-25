package com.barathiraja.jk.steps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController

/** Whether JK may read the step counter (activity recognition; always allowed before Android 10). */
fun Context.canCountSteps(): Boolean = Build.VERSION.SDK_INT < 29 ||
    ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

/**
 * Step counting as screen state. [granted]: steps are being counted one way or another. [allDay]: from Health
 * Connect. [canAskAllDay]: Health Connect is on the phone but not allowed yet. [ask] asks for the best way available
 * (Health Connect first), [askAllDay] for Health Connect only.
 */
class StepPermission(val granted: Boolean, val allDay: Boolean, val canAskAllDay: Boolean, val ask: () -> Unit, val askAllDay: () -> Unit)

/** Remembers how steps can be counted; [onGranted] runs when the person allows a way (start counting then). */
@Composable
fun rememberStepPermission(onGranted: () -> Unit): StepPermission {
    val context = LocalContext.current
    val health = remember { HealthSteps(context.applicationContext) }
    var status by remember { mutableStateOf<HealthSteps.Status?>(null) }
    var sensor by remember { mutableStateOf(context.canCountSteps()) }
    var asked by remember { mutableStateOf(0) }
    LaunchedEffect(asked) { status = health.status() }

    val healthLauncher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.containsAll(HealthSteps.PERMISSIONS)) onGranted()
        asked++
    }
    val sensorLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        sensor = ok
        if (ok) onGranted()
    }
    val allDay = status == HealthSteps.Status.READY
    val canAskAllDay = status == HealthSteps.Status.NEEDS_PERMISSION
    val askAllDay = { healthLauncher.launch(HealthSteps.PERMISSIONS) }
    return StepPermission(
        granted = allDay || sensor, allDay = allDay, canAskAllDay = canAskAllDay,
        ask = { if (canAskAllDay) askAllDay() else sensorLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
        askAllDay = askAllDay,
    )
}
