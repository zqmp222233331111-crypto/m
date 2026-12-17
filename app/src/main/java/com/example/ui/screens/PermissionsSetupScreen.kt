package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.PermissionStatusSnapshot
import com.example.data.PhoneControlEngine
import com.example.ui.components.LiaIconTile
import com.example.ui.theme.LocalLiaColors

private data class PermissionStepItem(
    val number: Int,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val isGranted: Boolean,
    val testTag: String,
    val onRequest: () -> Unit
)

@Composable
fun PermissionsSetupScreen(
    assistantName: String,
    phoneControlEngine: PhoneControlEngine,
    onContinueToApp: () -> Unit
) {
    val liaColors = LocalLiaColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var snapshot by remember { mutableStateOf(phoneControlEngine.getPermissionSnapshot()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                snapshot = phoneControlEngine.getPermissionSnapshot()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val singlePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        snapshot = phoneControlEngine.getPermissionSnapshot()
    }

    val openAppPermissionSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { context.startActivity(intent) }
    }

    val openAccessibilitySettings: () -> Unit = {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    val steps = buildPermissionSteps(
        snapshot = snapshot,
        requestRuntime = { perm -> singlePermLauncher.launch(perm) },
        openAppSettings = openAppPermissionSettings,
        openAccessibility = openAccessibilitySettings
    )

    val nextStep = steps.firstOrNull { !it.isGranted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        liaColors.background,
                        Color(0xFF130B2B),
                        liaColors.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.Center)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(liaColors.accentPurple.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = liaColors.accentViolet,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${assistantName.uppercase()} Permissions Setup",
                        style = MaterialTheme.typography.titleLarge,
                        color = liaColors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${snapshot.grantedCount} of 6 permissions enabled",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (snapshot.allGranted) liaColors.readyTeal else liaColors.accentGold
                    )
                }
            }

            LinearProgressIndicator(
                progress = { snapshot.grantedCount / 6f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (snapshot.allGranted) liaColors.readyTeal else liaColors.accentViolet,
                trackColor = liaColors.surfaceElevated
            )

            Text(
                text = "Allow these permissions one by one so $assistantName can run continuous live calls, place phone calls, and control your phone A-to-Z.",
                style = MaterialTheme.typography.bodyMedium,
                color = liaColors.textSecondary
            )

            steps.forEach { step ->
                val isCurrentTarget = nextStep?.number == step.number
                PermissionStepCard(
                    step = step,
                    isHighlighted = isCurrentTarget
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (nextStep != null) {
                Button(
                    onClick = nextStep.onRequest,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = liaColors.accentPurple,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("permissions_allow_next_button")
                ) {
                    Text(
                        text = "Step ${nextStep.number}: Allow ${nextStep.title}",
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onContinueToApp,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, liaColors.cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("permissions_continue_later_button")
                ) {
                    Text(
                        text = "Continue to $assistantName",
                        color = liaColors.textPrimary
                    )
                }
            } else {
                Button(
                    onClick = onContinueToApp,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = liaColors.readyTeal,
                        contentColor = Color.Black
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("permissions_all_ready_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "All Permissions Ready • Enter $assistantName",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    step: PermissionStepItem,
    isHighlighted: Boolean
) {
    val liaColors = LocalLiaColors.current
    val borderColor = when {
        step.isGranted -> liaColors.readyTeal.copy(alpha = 0.55f)
        isHighlighted -> liaColors.accentViolet
        else -> liaColors.cardBorder
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = liaColors.surfaceCard,
        border = BorderStroke(if (isHighlighted) 1.6.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = step.onRequest)
            .testTag(step.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiaIconTile(
                icon = step.icon,
                contentDescription = step.title,
                containerColor = if (step.isGranted) liaColors.readyTeal else liaColors.accentPurple
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${step.number}. ${step.title}",
                        style = MaterialTheme.typography.titleSmall,
                        color = liaColors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isHighlighted && !step.isGranted) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = liaColors.accentViolet.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "Next",
                                style = MaterialTheme.typography.labelSmall,
                                color = liaColors.accentViolet,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = step.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = liaColors.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (step.isGranted) liaColors.readyTeal.copy(alpha = 0.16f) else liaColors.badgeAmberBg,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (step.isGranted) liaColors.readyTeal.copy(alpha = 0.5f) else liaColors.badgeAmberText.copy(alpha = 0.5f)
                )
            ) {
                Text(
                    text = if (step.isGranted) "Allowed" else "Allow",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (step.isGranted) liaColors.readyTeal else liaColors.badgeAmberText,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private fun buildPermissionSteps(
    snapshot: PermissionStatusSnapshot,
    requestRuntime: (String) -> Unit,
    openAppSettings: () -> Unit,
    openAccessibility: () -> Unit
): List<PermissionStepItem> = listOf(
    PermissionStepItem(
        number = 1,
        title = "Microphone",
        subtitle = "Required to speak in continuous live calls and give voice commands.",
        icon = Icons.Rounded.Mic,
        isGranted = snapshot.microphone,
        testTag = "perm_step_microphone",
        onRequest = {
            if (snapshot.microphone) openAppSettings()
            else requestRuntime(Manifest.permission.RECORD_AUDIO)
        }
    ),
    PermissionStepItem(
        number = 2,
        title = "Phone Calls",
        subtitle = "Place direct phone calls immediately when you ask by voice.",
        icon = Icons.Rounded.Call,
        isGranted = snapshot.callPhone,
        testTag = "perm_step_call_phone",
        onRequest = {
            if (snapshot.callPhone) openAppSettings()
            else requestRuntime(Manifest.permission.CALL_PHONE)
        }
    ),
    PermissionStepItem(
        number = 3,
        title = "Contacts",
        subtitle = "Find saved contacts by name when calling or messaging.",
        icon = Icons.Rounded.Contacts,
        isGranted = snapshot.contacts,
        testTag = "perm_step_contacts",
        onRequest = {
            if (snapshot.contacts) openAppSettings()
            else requestRuntime(Manifest.permission.READ_CONTACTS)
        }
    ),
    PermissionStepItem(
        number = 4,
        title = "Camera & Flashlight",
        subtitle = "Control torch flashlight and open camera on voice command.",
        icon = Icons.Rounded.CameraAlt,
        isGranted = snapshot.camera,
        testTag = "perm_step_camera",
        onRequest = {
            if (snapshot.camera) openAppSettings()
            else requestRuntime(Manifest.permission.CAMERA)
        }
    ),
    PermissionStepItem(
        number = 5,
        title = "Notifications",
        subtitle = "Deliver reminders and assistant call/action updates.",
        icon = Icons.Rounded.Notifications,
        isGranted = snapshot.notifications,
        testTag = "perm_step_notifications",
        onRequest = {
            if (!snapshot.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                requestRuntime(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                openAppSettings()
            }
        }
    ),
    PermissionStepItem(
        number = 6,
        title = "Accessibility (Full Control)",
        subtitle = "Tap screen buttons, scroll, type, open apps, take screenshots & navigate anywhere.",
        icon = Icons.Rounded.AccessibilityNew,
        isGranted = snapshot.accessibility,
        testTag = "perm_step_accessibility",
        onRequest = openAccessibility
    )
)
