package com.salati.app

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.content.SharedPreferences
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

private data class QuranReciterOption(val edition: String, val name: String, val style: String = "مرتل")

private val quranReciterOptions = listOf(
    QuranReciterOption("ar.alafasy", "مشاري راشد العفاسي"),
    QuranReciterOption("ar.husary", "محمود خليل الحصري"),
    QuranReciterOption("ar.minshawi", "محمد صديق المنشاوي"),
    QuranReciterOption("ar.minshawimujawwad", "محمد صديق المنشاوي", "مجود"),
    QuranReciterOption("ar.abdulbasit", "عبد الباسط عبد الصمد"),
    QuranReciterOption("ar.abdulbasitmujawwad", "عبد الباسط عبد الصمد", "مجود"),
    QuranReciterOption("ar.sudais", "عبد الرحمن السديس"),
    QuranReciterOption("ar.shuraim", "سعود الشريم"),
    QuranReciterOption("ar.ajamy", "أحمد بن علي العجمي"),
    QuranReciterOption("ar.muhammadayoub", "محمد أيوب"),
    QuranReciterOption("ar.hudhaify", "علي بن عبد الرحمن الحذيفي"),
    QuranReciterOption("ar.muhammadjibreel", "محمد جبريل"),
    QuranReciterOption("ar.parhizgar", "شهريار برهيزكار", "معلّم")
)

@Composable
fun QuranAyahAudioControls(
    globalAyahNumber: Int,
    foreground: Color,
    accent: Color
) {
    val context = LocalContext.current
    val audioPrefs = remember { context.getSharedPreferences("quran_audio_settings", Context.MODE_PRIVATE) }
    var selectedEdition by remember {
        mutableStateOf(audioPrefs.getString("selected_reciter", "ar.alafasy") ?: "ar.alafasy")
    }
    var reciterMenuExpanded by remember { mutableStateOf(false) }
    val selectedReciter = quranReciterOptions.firstOrNull { it.edition == selectedEdition }
        ?: quranReciterOptions.first()
    var player by remember(globalAyahNumber) { mutableStateOf<MediaPlayer?>(null) }
    var preparing by remember(globalAyahNumber) { mutableStateOf(false) }
    var playing by remember(globalAyahNumber) { mutableStateOf(false) }
    var message by remember(globalAyahNumber) { mutableStateOf<String?>(null) }
    var repeatCount by remember { mutableIntStateOf(1) }
    var slowPlayback by remember { mutableStateOf(false) }

    fun releasePlayer() {
        val current = player
        player = null
        try { current?.setOnPreparedListener(null) } catch (_: Exception) { }
        try { current?.setOnCompletionListener(null) } catch (_: Exception) { }
        try { current?.setOnErrorListener(null) } catch (_: Exception) { }
        try { current?.release() } catch (_: Exception) { }
        preparing = false
        playing = false
    }

    DisposableEffect(globalAyahNumber) {
        onDispose { releasePlayer() }
    }

    fun applySpeed(target: MediaPlayer) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                target.playbackParams = PlaybackParams()
                    .setSpeed(if (slowPlayback) 0.85f else 1.0f)
                    .setPitch(1.0f)
            } catch (_: Exception) {
                message = "تعذر تغيير سرعة التلاوة على هذا الجهاز."
            }
        }
    }

    fun startPlayback() {
        message = null
        val existing = player
        if (existing != null) {
            try {
                applySpeed(existing)
                existing.start()
                playing = true
            } catch (_: Exception) {
                releasePlayer()
                message = "تعذر استكمال التلاوة. حاول تشغيلها مرة أخرى."
            }
            return
        }

        val media = MediaPlayer()
        player = media
        preparing = true
        var remainingRepetitions = repeatCount
        try {
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            media.setDataSource("https://cdn.islamic.network/quran/audio/64/$selectedEdition/$globalAyahNumber.mp3")
            media.setOnPreparedListener { ready ->
                try {
                    applySpeed(ready)
                    ready.start()
                    preparing = false
                    playing = true
                } catch (_: Exception) {
                    releasePlayer()
                    message = "تعذر بدء التلاوة. تحقق من اتصال الإنترنت."
                }
            }
            media.setOnCompletionListener { completed ->
                if (remainingRepetitions > 1) {
                    remainingRepetitions -= 1
                    try {
                        completed.seekTo(0)
                        completed.start()
                    } catch (_: Exception) {
                        releasePlayer()
                        message = "توقفت التلاوة قبل اكتمال التكرار."
                    }
                } else {
                    releasePlayer()
                }
            }
            media.setOnErrorListener { _, _, _ ->
                releasePlayer()
                message = "تعذر تحميل التلاوة. تحقق من الإنترنت ثم أعد المحاولة."
                true
            }
            media.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
            message = "تعذر الاتصال بمصدر التلاوة."
        }
    }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    if (playing) {
                        try { player?.pause() } catch (_: Exception) { }
                        playing = false
                    } else {
                        startPlayback()
                    }
                },
                enabled = !preparing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = if (accent == Color(0xFFE0A12B)) Color.Black else Color.White
                ),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    when {
                        preparing -> "جارٍ تحميل التلاوة…"
                        playing -> "إيقاف مؤقت"
                        else -> "استمع للآية"
                    }
                )
            }
            if (player != null) {
                OutlinedButton(
                    onClick = {
                        releasePlayer()
                        message = null
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = foreground)
                ) { Text("إيقاف") }
            }
            FilterChip(
                selected = slowPlayback,
                onClick = {
                    slowPlayback = !slowPlayback
                    player?.let { applySpeed(it) }
                },
                label = { Text(if (slowPlayback) "أبطأ 0.85×" else "السرعة العادية") }
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Text("تكرار الاستماع:", color = foreground, style = MaterialTheme.typography.labelMedium)
            listOf(1, 3, 5).forEach { amount ->
                FilterChip(
                    selected = repeatCount == amount,
                    onClick = { repeatCount = amount },
                    label = { Text(if (amount == 1) "مرة" else "$amount مرات") }
                )
            }
        }
        Box(Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { reciterMenuExpanded = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = foreground)
            ) {
                Text("القارئ: ${selectedReciter.name} (${selectedReciter.style})")
            }
            DropdownMenu(
                expanded = reciterMenuExpanded,
                onDismissRequest = { reciterMenuExpanded = false },
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                quranReciterOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(option.name)
                                if (option.style != "مرتل") {
                                    Text(option.style, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        },
                        onClick = {
                            if (selectedEdition != option.edition) {
                                releasePlayer()
                                selectedEdition = option.edition
                                audioPrefs.edit().putString("selected_reciter", option.edition).apply()
                                message = null
                            }
                            reciterMenuExpanded = false
                        }
                    )
                }
            }
        }
        Text(
            "مصدر التلاوات: AlQuran Cloud. يلزم اتصال بالإنترنت.",
            color = foreground.copy(alpha = 0.65f),
            style = MaterialTheme.typography.labelSmall
        )
        if (message != null) {
            Text(message.orEmpty(), color = Color(0xFFE6A36E), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun QuranReadingHelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("مساعدة على القراءة والتجويد") },
        text = {
            Column(
                Modifier.heightIn(max = 500.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("طريقة بسيطة للتدرّب", fontWeight = FontWeight.Bold, color = Color(0xFF164B3A))
                Text("١. استمع إلى الآية كاملة مرة.\n٢. أعد الاستماع مع متابعة الكلمات بعينك.\n٣. اختر تكرار الآية ثلاث مرات، ثم حاول قراءتها بهدوء.\n٤. لا تستعجل؛ قف عند موضع يصعب عليك وصحّح النطق بالتلقي.")
                HorizontalDivider()
                Text("مفاتيح أولية في التجويد", fontWeight = FontWeight.Bold, color = Color(0xFF164B3A))
                Text("الغُنّة", fontWeight = FontWeight.SemiBold)
                Text("صوت يخرج من الخيشوم، وتظهر بوضوح في النون والميم المشددتين، ومقدارها حركتان.")
                Text("المد الطبيعي", fontWeight = FontWeight.SemiBold)
                Text("يكون بحرف مد لا يأتي بعده همز أو سكون، ومقداره حركتان. من أمثلته: قَالَ، يَقُولُ، قِيلَ.")
                Text("النون الساكنة والتنوين", fontWeight = FontWeight.SemiBold)
                Text("لها أربعة أحكام: الإظهار، والإدغام، والإقلاب، والإخفاء. يتغير النطق بحسب الحرف الذي يأتي بعدها.")
                Text("القلقلة", fontWeight = FontWeight.SemiBold)
                Text("حروفها مجموعة في «قُطْبُ جَدٍّ»: ق، ط، ب، ج، د. يظهر صوت القلقلة عند سكون أحدها.")
                HorizontalDivider()
                Text(
                    "هذا ملخص تمهيدي، وليس تصحيحًا آليًا للتلاوة ولا بديلًا عن التعلّم بالمشافهة على يد معلّم متقن. لا يحكم التطبيق على صحة نطقك.",
                    color = Color(0xFF755F45),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://awkafonline.gov.eg/content-sections/116/4995/")
                        )
                    )
                }) { Text("دليل وزارة الأوقاف: أحكام النون الساكنة والتنوين") }
                TextButton(onClick = {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://bayyin.org/tajweed")
                        )
                    )
                }) { Text("دروس التجويد الميسّر — بيّن") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("العودة للقراءة") }
        },
        containerColor = Color(0xFFF6F2E9)
    )
}

@Composable
fun QuranAyahReflectionDialog(
    prefs: SharedPreferences,
    surahNumber: Int,
    surahName: String,
    ayahNumber: Int,
    onDismiss: () -> Unit
) {
    val noteKey = "$surahNumber:$ayahNumber"
    val initial = remember(noteKey) {
        val entries = try { JSONArray(prefs.getString("quran_sessions", "[]")) } catch (_: Exception) { JSONArray() }
        (0 until entries.length()).mapNotNull { entries.optJSONObject(it) }
            .lastOrNull { it.optString("readerNoteKey") == noteKey }
    }
    var reflection by remember(noteKey) { mutableStateOf(initial?.optString("reflection").orEmpty()) }
    var question by remember(noteKey) { mutableStateOf(initial?.optString("question").orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تدبّر الآية") },
        text = {
            Column(
                Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("$surahName — الآية $ayahNumber", color = Color(0xFF164B3A), fontWeight = FontWeight.Bold)
                Text("ما الذي لفت انتباهك في الآية؟", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = reflection,
                    onValueChange = { reflection = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    placeholder = { Text("اكتب خاطرة أو معنى تريد الرجوع إليه…") }
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    label = { Text("سؤال تحتاج إلى بحث (اختياري)") }
                )
                Text(
                    "هذه ملاحظة شخصية وليست تفسيرًا للآية. ارجع إلى تفسير موثوق عند الحاجة إلى بيان المعنى.",
                    color = Color(0xFF755F45),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = reflection.isNotBlank() || question.isNotBlank() || initial != null,
                onClick = {
                    val entries = try { JSONArray(prefs.getString("quran_sessions", "[]")) } catch (_: Exception) { JSONArray() }
                    var found = -1
                    for (index in 0 until entries.length()) {
                        if (entries.optJSONObject(index)?.optString("readerNoteKey") == noteKey) found = index
                    }
                    if (reflection.isBlank() && question.isBlank()) {
                        if (found >= 0) entries.remove(found)
                    } else {
                        val entry = JSONObject()
                            .put("readerNoteKey", noteKey)
                            .put("surahNumber", surahNumber)
                            .put("surah", surahName)
                            .put("ayah", ayahNumber.toString())
                            .put("reflection", reflection.trim())
                            .put("question", question.trim())
                            .put("action", "")
                            .put("date", LocalDate.now().toString())
                        if (found >= 0) entries.put(found, entry) else entries.put(entry)
                    }
                    prefs.edit().putString("quran_sessions", entries.toString()).apply()
                    onDismiss()
                }
            ) { Text("حفظ الملاحظة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        },
        containerColor = Color(0xFFF6F2E9)
    )
}
