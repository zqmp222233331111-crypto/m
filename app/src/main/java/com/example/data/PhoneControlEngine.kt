package com.example.data

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import org.json.JSONObject

private const val TAG = "PhoneControlEngine"

data class PermissionStatusSnapshot(
    val microphone: Boolean,
    val callPhone: Boolean,
    val contacts: Boolean,
    val camera: Boolean,
    val notifications: Boolean,
    val accessibility: Boolean
) {
    val allGranted: Boolean
        get() = microphone && callPhone && contacts && camera && notifications && accessibility

    val grantedCount: Int
        get() = listOf(microphone, callPhone, contacts, camera, notifications, accessibility).count { it }
}

data class ParsedAiReply(
    val visibleText: String,
    val actions: List<JSONObject>
)

data class PhoneExecutionReport(
    val executedNotes: List<String>,
    val screenSummary: String? = null,
    val missingPermissionHint: String? = null
)

class PhoneControlEngine(context: Context) {

    private val appContext = context.applicationContext
    private var torchEnabled = false

    fun getPermissionSnapshot(): PermissionStatusSnapshot {
        val mic = ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val call = ContextCompat.checkSelfPermission(appContext, Manifest.permission.CALL_PHONE) ==
            PackageManager.PERMISSION_GRANTED
        val contacts = ContextCompat.checkSelfPermission(appContext, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        val camera = ContextCompat.checkSelfPermission(appContext, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val notifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val accessibility = LiaAccessibilityService.isEnabled(appContext)
        return PermissionStatusSnapshot(
            microphone = mic,
            callPhone = call,
            contacts = contacts,
            camera = camera,
            notifications = notifications,
            accessibility = accessibility
        )
    }

    fun buildCapabilityContextForAi(): String {
        val snap = getPermissionSnapshot()
        val screenInfo = LiaAccessibilityService.instance?.readScreenSummary(12)
        return buildString {
            appendLine("[DEVICE CONTROL STATUS]")
            appendLine("- Call Phone permission: ${if (snap.callPhone) "GRANTED" else "DIAL_ONLY"}")
            appendLine("- Contacts lookup permission: ${if (snap.contacts) "GRANTED" else "NOT_GRANTED"}")
            appendLine("- Camera/Flashlight permission: ${if (snap.camera) "GRANTED" else "NOT_GRANTED"}")
            appendLine("- Accessibility Full Phone Control: ${if (snap.accessibility) "ACTIVE" else "INACTIVE"}")
            if (!screenInfo.isNullOrBlank() && snap.accessibility) {
                appendLine("- Visible screen text: $screenInfo")
            }
        }.trim()
    }

    suspend fun executeActions(actions: List<JSONObject>): PhoneExecutionReport {
        if (actions.isEmpty()) return PhoneExecutionReport(emptyList())
        val notes = mutableListOf<String>()
        var screenSummary: String? = null
        var missingHint: String? = null

        actions.forEachIndexed { index, action ->
            if (index > 0) {
                delay(700L)
            }
            val type = action.optString("type").trim().lowercase()
            when (type) {
                "open_app" -> {
                    val appName = action.optString("app").ifBlank { action.optString("target") }
                    if (launchInstalledApp(appName)) {
                        notes.add("Opened $appName")
                    } else {
                        notes.add("Could not find installed app: $appName")
                    }
                }
                "call" -> {
                    val target = action.optString("target").ifBlank { action.optString("number") }
                    val callRes = placePhoneCall(target)
                    notes.add(callRes.first)
                    if (callRes.second != null) missingHint = callRes.second
                }
                "send_sms", "sms" -> {
                    val recipient = action.optString("recipient").ifBlank { action.optString("target") }
                    val message = action.optString("message").ifBlank { action.optString("text") }
                    notes.add(openSmsComposer(recipient, message))
                }
                "whatsapp" -> {
                    val recipient = action.optString("recipient").ifBlank { action.optString("target") }
                    val message = action.optString("message").ifBlank { action.optString("text") }
                    notes.add(openWhatsAppMessage(recipient, message))
                }
                "search_web" -> {
                    val query = action.optString("query").ifBlank { action.optString("text") }
                    openWebSearch(query)
                    notes.add("Searched web for $query")
                }
                "search_youtube", "youtube" -> {
                    val query = action.optString("query").ifBlank { action.optString("text") }
                    openYouTubeSearch(query)
                    notes.add("Opened YouTube search: $query")
                }
                "play_music" -> {
                    val query = action.optString("query").ifBlank { action.optString("text") }
                    playMusicSearch(query)
                    notes.add("Playing music: $query")
                }
                "set_alarm" -> {
                    val hour = action.optInt("hour", 7).coerceIn(0, 23)
                    val minute = action.optInt("minute", 0).coerceIn(0, 59)
                    val label = action.optString("label", "LIA Alarm")
                    setAlarm(hour, minute, label)
                    notes.add(String.format("Set alarm for %02d:%02d", hour, minute))
                }
                "set_timer" -> {
                    val seconds = action.optInt("seconds", 60).coerceAtLeast(1)
                    val label = action.optString("label", "LIA Timer")
                    setTimer(seconds, label)
                    notes.add("Set timer for ${seconds}s")
                }
                "flashlight", "torch" -> {
                    val on = if (action.has("enabled")) action.optBoolean("enabled") else !torchEnabled
                    val ok = setFlashlight(on)
                    notes.add(if (ok) "Flashlight turned ${if (on) "on" else "off"}" else "Unable to toggle flashlight")
                }
                "volume" -> {
                    val op = action.optString("action").ifBlank { action.optString("direction") }
                    adjustVolume(op)
                    notes.add("Volume updated ($op)")
                }
                "media" -> {
                    val op = action.optString("action")
                    dispatchMediaAction(op)
                    notes.add("Media control: $op")
                }
                "open_settings" -> {
                    val panel = action.optString("panel").ifBlank { action.optString("target") }
                    openSystemSettings(panel)
                    notes.add("Opened settings ($panel)")
                }
                "open_camera" -> {
                    val video = action.optBoolean("video", false)
                    openCamera(video)
                    notes.add(if (video) "Opened video camera" else "Opened camera")
                }
                "tap" -> {
                    val target = action.optString("target").ifBlank { action.optString("text") }
                    val service = LiaAccessibilityService.instance
                    if (service == null) {
                        missingHint = "Enable Accessibility permission in Phone Control for screen tap control."
                    } else if (service.tapByTextOrDescription(target)) {
                        notes.add("Tapped $target")
                    } else {
                        notes.add("Could not find '$target' on screen")
                    }
                }
                "type_text", "type" -> {
                    val text = action.optString("text")
                    val field = action.optString("field").takeIf { it.isNotBlank() }
                    val service = LiaAccessibilityService.instance
                    if (service == null) {
                        missingHint = "Enable Accessibility permission in Phone Control to type into apps."
                    } else if (service.typeTextIntoField(text, field)) {
                        notes.add("Typed text")
                    } else {
                        notes.add("No editable text field found on screen")
                    }
                }
                "scroll" -> {
                    val direction = action.optString("direction", "down")
                    val service = LiaAccessibilityService.instance
                    if (service == null) {
                        missingHint = "Enable Accessibility permission in Phone Control to scroll screens."
                    } else if (service.scrollScreen(direction)) {
                        notes.add("Scrolled $direction")
                    }
                }
                "system_nav", "global" -> {
                    val nav = action.optString("action").ifBlank { action.optString("target") }
                    val service = LiaAccessibilityService.instance
                    if (service == null) {
                        missingHint = "Enable Accessibility permission in Phone Control for Back, Home & Screenshot."
                    } else if (service.performGlobalNavigation(nav)) {
                        notes.add("Executed $nav")
                    }
                }
                "read_screen" -> {
                    val service = LiaAccessibilityService.instance
                    if (service == null) {
                        missingHint = "Enable Accessibility permission in Phone Control to read the screen."
                    } else {
                        screenSummary = service.readScreenSummary()
                    }
                }
            }
        }

        return PhoneExecutionReport(
            executedNotes = notes,
            screenSummary = screenSummary,
            missingPermissionHint = missingHint
        )
    }

    private fun launchInstalledApp(rawName: String): Boolean {
        val query = normalizeAppAlias(rawName.trim())
        if (query.isBlank()) return false

        val pm = appContext.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, 0)
        val exact = apps.firstOrNull {
            it.loadLabel(pm).toString().trim().equals(query, ignoreCase = true)
        }
        val partial = exact ?: apps.firstOrNull {
            it.loadLabel(pm).toString().trim().contains(query, ignoreCase = true) ||
                it.activityInfo.packageName.contains(query, ignoreCase = true)
        }
        val targetInfo = partial ?: return false
        val launchIntent = pm.getLaunchIntentForPackage(targetInfo.activityInfo.packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        } ?: return false
        return runCatching {
            appContext.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    private fun normalizeAppAlias(input: String): String {
        val lower = input.lowercase()
        return when {
            "ইউটিউব" in lower || "youtube" in lower -> "youtube"
            "হোয়াটসঅ্যাপ" in lower || "হোয়াটসঅ্যাপ" in lower || "whatsapp" in lower -> "whatsapp"
            "ফেসবুক" in lower || "facebook" in lower -> "facebook"
            "মেসেঞ্জার" in lower || "messenger" in lower -> "messenger"
            "ইনস্টাগ্রাম" in lower || "instagram" in lower -> "instagram"
            "টিকটক" in lower || "tiktok" in lower -> "tiktok"
            "ক্রোম" in lower || "chrome" in lower -> "chrome"
            "সেটিংস" in lower || "সেটিং" in lower || "settings" in lower -> "settings"
            "ক্যামেরা" in lower || "camera" in lower -> "camera"
            "গ্যালারি" in lower || "gallery" in lower || "photos" in lower -> "gallery"
            "ক্যালকুলেটর" in lower || "calculator" in lower -> "calculator"
            "ম্যাপ" in lower || "maps" in lower -> "maps"
            "প্লে স্টোর" in lower || "play store" in lower -> "play store"
            "জিমেইল" in lower || "gmail" in lower -> "gmail"
            "ফোন" in lower || "dialer" in lower -> "phone"
            "মেসেজ" in lower || "sms" in lower || "messages" in lower -> "messages"
            else -> lower
        }
    }

    private fun lookupContactPhone(nameQuery: String): Pair<String, String>? {
        val hasContacts = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasContacts) return null

        val clean = nameQuery.trim().lowercase()
        if (clean.isBlank()) return null

        return runCatching {
            appContext.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                var partialHit: Pair<String, String>? = null
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx).orEmpty()
                    val num = cursor.getString(numIdx).orEmpty()
                    if (num.isBlank()) continue
                    if (name.equals(clean, ignoreCase = true)) {
                        return@use name to num
                    }
                    if (partialHit == null && name.lowercase().contains(clean)) {
                        partialHit = name to num
                    }
                }
                partialHit
            }
        }.getOrNull()
    }

    private fun placePhoneCall(target: String): Pair<String, String?> {
        val digitsOnly = target.filter { it.isDigit() || it == '+' }
        val resolvedNumber = if (digitsOnly.length >= 3 && target.none { it.isLetter() }) {
            digitsOnly
        } else {
            lookupContactPhone(target)?.second
        }

        if (resolvedNumber.isNullOrBlank()) {
            val dialIntent = Intent(Intent.ACTION_DIAL).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(dialIntent) }
            val hasContacts = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.READ_CONTACTS
            ) == PackageManager.PERMISSION_GRANTED
            val hint = if (!hasContacts) "Allow Contacts permission so LIA can call saved contacts by name." else null
            return "Opened Phone Dialer (contact '$target' not found)" to hint
        }

        val hasCallPerm = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(resolvedNumber)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
        val hint = if (!hasCallPerm) "Allow Phone Call permission for direct calling without tapping Call." else null
        return (if (hasCallPerm) "Calling $target ($resolvedNumber)" else "Dialing $target ($resolvedNumber)") to hint
    }

    private fun openSmsComposer(recipient: String, message: String): String {
        val number = if (recipient.any { it.isLetter() }) {
            lookupContactPhone(recipient)?.second ?: recipient
        } else {
            recipient.filter { it.isDigit() || it == '+' }
        }
        val uri = Uri.parse("smsto:${Uri.encode(number)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        return if (launched) "Opened SMS composer for $recipient" else "Could not open SMS app"
    }

    private fun openWhatsAppMessage(recipient: String, message: String): String {
        val rawNumber = if (recipient.any { it.isLetter() }) {
            lookupContactPhone(recipient)?.second.orEmpty()
        } else {
            recipient
        }
        val digits = rawNumber.filter { it.isDigit() }
        if (digits.isNotBlank()) {
            val url = "https://wa.me/$digits?text=${Uri.encode(message)}"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { appContext.startActivity(intent); true }.getOrDefault(false)) {
                return "Opened WhatsApp chat for $recipient"
            }
        }
        val fallback = launchInstalledApp("whatsapp")
        return if (fallback) "Opened WhatsApp" else "WhatsApp is not installed"
    }

    private fun openWebSearch(query: String) {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    private fun openYouTubeSearch(query: String) {
        val url = "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    private fun playMusicSearch(query: String) {
        val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!ok) {
            openYouTubeSearch(query)
        }
    }

    private fun setAlarm(hour: Int, minute: Int, label: String) {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    private fun setTimer(seconds: Int, label: String) {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { appContext.startActivity(intent) }
    }

    private fun setFlashlight(enabled: Boolean): Boolean {
        return runCatching {
            val camManager = appContext.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            camManager.setTorchMode(cameraId, enabled)
            torchEnabled = enabled
            true
        }.onFailure {
            Log.w(TAG, "Torch toggle failed", it)
        }.getOrDefault(false)
    }

    private fun adjustVolume(op: String) {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        when (op.lowercase().trim()) {
            "up", "increase", "louder" ->
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
            "down", "decrease", "lower" ->
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
            "mute" ->
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
            "unmute" ->
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
            "max" -> {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
            }
        }
    }

    private fun dispatchMediaAction(op: String) {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val keyCode = when (op.lowercase().trim()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
            "pause", "stop" -> KeyEvent.KEYCODE_MEDIA_PAUSE
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "previous", "prev", "back" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    fun openSystemSettings(panel: String) {
        val action = when (panel.lowercase().trim()) {
            "wifi", "wi-fi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_WIFI
            } else {
                Settings.ACTION_WIFI_SETTINGS
            }
            "internet", "data" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            } else {
                Settings.ACTION_WIRELESS_SETTINGS
            }
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Settings.Panel.ACTION_VOLUME
            } else {
                Settings.ACTION_SOUND_SETTINGS
            }
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        val ok = runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!ok) {
            runCatching {
                appContext.startActivity(
                    Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                )
            }
        }
    }

    private fun openCamera(video: Boolean) {
        val action = if (video) MediaStore.ACTION_VIDEO_CAPTURE else MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        runCatching { appContext.startActivity(intent) }
    }

    companion object {
        private val ACTION_BLOCK_REGEX = Regex("""\[\[ACTION:(.*?)\]\]""", RegexOption.DOT_MATCHES_ALL)

        fun parseReply(rawText: String): ParsedAiReply {
            val actions = mutableListOf<JSONObject>()
            ACTION_BLOCK_REGEX.findAll(rawText).forEach { match ->
                val payload = match.groupValues.getOrNull(1)?.trim().orEmpty()
                if (payload.isNotBlank()) {
                    runCatching { JSONObject(payload) }.getOrNull()?.let { actions.add(it) }
                }
            }
            val cleaned = rawText
                .replace(ACTION_BLOCK_REGEX, "")
                .replace(Regex("""\[\[ACTION:.*$""", RegexOption.DOT_MATCHES_ALL), "")
                .trim()
            return ParsedAiReply(visibleText = cleaned, actions = actions)
        }

        fun stripPartialActionTags(streamingText: String): String {
            return streamingText
                .replace(ACTION_BLOCK_REGEX, "")
                .replace(Regex("""\[\[ACTION:.*$""", RegexOption.DOT_MATCHES_ALL), "")
                .trimEnd()
        }
    }
}
