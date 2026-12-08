package com.example.ttv

import android.os.Bundle
import android.Manifest
import org.json.JSONException
import java.io.IOException
import java.net.SocketTimeoutException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.Serializable
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { TtvApp(lifecycle) }
    }
}

// 라이트 / 다크 팔레트
private val InkLight = Color(0xFF242529)
private val SoftLight = Color(0xFFF3F4F6)
private val MutedLight = Color(0xFF686B74)
private val BgDark = Color(0xFF131416)
private val InkDark = Color(0xFFECEDEF)
private val SoftDark = Color(0xFF26282C)
private val MutedDark = Color(0xFFA0A4AD)

// 테마 한 벌의 색 (밝게 / 어둡게 / 파스텔 / 따뜻하게)
private class Palette(
    val dark: Boolean, val bg: Color, val ink: Color, val soft: Color, val muted: Color,
    val primary: Color, val onPrimary: Color, val outline: Color
)

private val ThemeNames = listOf("밝게", "어둡게", "파스텔", "따뜻하게")
private val Palettes = listOf(
    // 밝게 (기본)
    Palette(false, Color.White, InkLight, SoftLight, MutedLight, InkLight, Color.White, Color(0xFF79747E)),
    // 어둡게
    Palette(true, BgDark, InkDark, SoftDark, MutedDark, InkDark, BgDark, Color(0xFF5A5D66)),
    // 파스텔: 연한 라벤더 배경 + 보라 포인트
    Palette(false, Color(0xFFFBF9FF), Color(0xFF3B3A4A), Color(0xFFE9E4FA), Color(0xFF5F5C77),
        Color(0xFF6D5BD0), Color.White, Color(0xFFB3ABD6)),
    // 따뜻하게: 크림 배경 + 주황 포인트
    Palette(false, Color(0xFFFFF9F2), Color(0xFF3D2E24), Color(0xFFFCE9D8), Color(0xFF7A6252),
        Color(0xFFB4500A), Color.White, Color(0xFFC9AE9A))
)

// 화면 곳곳의 Ink/Soft/Muted는 현재 테마에 맞춰 자동으로 바뀐다
private val Ink: Color
    @Composable get() = MaterialTheme.colorScheme.onSurface
private val Soft: Color
    @Composable get() = MaterialTheme.colorScheme.secondaryContainer
private val Muted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

// 대화 한 줄 (mine = true 이면 내가 보낸 답변, false 이면 상대방 자막)
// rememberSaveable 로 저장되도록 Serializable 사용
data class Msg(val mine: Boolean, val text: String) : Serializable

// 저장된 대화 한 건
data class SavedChat(
    val time: String,
    val messages: List<Msg>,
    val id: Long = System.currentTimeMillis()   // 선택·삭제할 때 각 기록을 구분하는 번호
) : Serializable

// ---------- 저장한 대화를 기기에 보관 (앱을 껐다 켜도 유지) ----------
// 앱 전용 저장 공간(SharedPreferences)에 JSON 글자로 저장한다. 별도 라이브러리 설치 불필요.
private const val PREFS_NAME = "ttv_prefs"
private const val PREFS_SAVED = "saved_chats"

private fun loadSaved(context: Context): List<SavedChat> {
    val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getString(PREFS_SAVED, null) ?: return emptyList()
    return try {
        val arr = JSONArray(raw)
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val ms = o.getJSONArray("messages")
            SavedChat(
                time = o.getString("time"),
                messages = List(ms.length()) { j ->
                    val m = ms.getJSONObject(j)
                    Msg(m.getBoolean("mine"), m.getString("text"))
                },
                id = o.getLong("id")
            )
        }
    } catch (_: Exception) {
        emptyList()   // 저장 형식이 깨졌으면 빈 목록으로 시작
    }
}

private fun storeSaved(context: Context, list: List<SavedChat>) {
    val arr = JSONArray()
    list.forEach { chat ->
        val ms = JSONArray()
        chat.messages.forEach { ms.put(JSONObject().put("mine", it.mine).put("text", it.text)) }
        arr.put(JSONObject().put("id", chat.id).put("time", chat.time).put("messages", ms))
    }
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit().putString(PREFS_SAVED, arr.toString()).apply()
}

// 사용자가 요청할 때만 불러오는 예시 대화
private val DefaultReplies = listOf("네, 확인했습니다.", "장소를 다시 알려주세요.")
private val InitialLog = listOf(Msg(false, "다음 진료는 금요일 오후 2시예요.\n신분증도 가져오세요."))

@Composable
fun TtvApp(lifecycle: Lifecycle) {
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(0) }
    var speakers by rememberSaveable { mutableStateOf(true) }
    var info by rememberSaveable { mutableStateOf(true) }
    var showSplash by rememberSaveable { mutableStateOf(true) }   // 앱을 켤 때 잠깐 보이는 시작 화면
    var suggestions by rememberSaveable { mutableStateOf(true) }
    var fontSize by rememberSaveable { mutableStateOf(1) }
    var themeMode by rememberSaveable { mutableStateOf(3) }   // 0 밝게 · 1 어둡게 · 2 파스텔 · 3 따뜻하게 (기본: 따뜻하게)
    var speed by rememberSaveable { mutableStateOf(1) }
    var phrases by rememberSaveable { mutableStateOf(listOf(
        "천천히 말씀해 주세요.", "다시 한번 말씀해 주세요.", "글로 적어주실 수 있나요?"
    )) }
    var answer by rememberSaveable { mutableStateOf("") }
    var staffInput by rememberSaveable { mutableStateOf("") }
    var notice by rememberSaveable { mutableStateOf("") }

    // 현재 대화 기록 / 저장된 대화 목록 / 기록 탭에서 펼친 항목
    var log by rememberSaveable { mutableStateOf(emptyList<Msg>()) }
    val replyPreferences = remember(context) {
        context.getSharedPreferences("reply_server", Context.MODE_PRIVATE)
    }
    var replyServer by remember(replyPreferences) {
        mutableStateOf(replyPreferences.getString("address", "").orEmpty())
    }
    var replySourceIndex by remember { mutableStateOf<Int?>(null) }
    val replySource = replySourceIndex?.let { log.getOrNull(it)?.takeUnless(Msg::mine) }
    val requestReplies = suggestions && replyServer.isNotEmpty() && replySource != null
    var generatedReplies by remember(replyServer, replySourceIndex, replySource, suggestions) {
        mutableStateOf(emptyList<String>())
    }
    var replyStatus by remember(replyServer, replySourceIndex, replySource, suggestions) {
        mutableStateOf(if (requestReplies) "추천 답변을 만드는 중이에요…" else "")
    }
    LaunchedEffect(replyServer, replySourceIndex, replySource, suggestions) {
        if (requestReplies && replySource != null) {
            replyStatus = try {
                generatedReplies = ReplySuggester.suggest(replyServer, replySource.text)
                if (generatedReplies.isEmpty()) "표시할 수 있는 추천 답변이 없어 기본 답변을 보여드려요."
                else ""
            } catch (_: SocketTimeoutException) {
                "AI 서버 응답이 늦어요. 기본 답변을 보여드려요."
            } catch (_: IOException) {
                "AI 서버에서 답변을 받지 못했어요. 기본 답변을 보여드려요."
            } catch (_: JSONException) {
                "AI 서버 답변을 읽지 못했어요. 기본 답변을 보여드려요."
            }
        }
    }
    var saved by remember { mutableStateOf(loadSaved(context)) }      // 앱을 켤 때 기기에서 불러옴
    var openId by rememberSaveable { mutableStateOf(-1L) }            // 기록 탭에서 펼친 항목
    var selectMode by rememberSaveable { mutableStateOf(false) }      // 선택 삭제 모드
    var selectedIds by rememberSaveable { mutableStateOf(listOf<Long>()) }
    var deleteDialog by rememberSaveable { mutableStateOf(0) }        // 0 없음 · 1 전체 삭제 · 2 선택 삭제
    LaunchedEffect(saved) { storeSaved(context, saved) }              // 목록이 바뀔 때마다 기기에 저장
    var showReset by rememberSaveable { mutableStateOf(false) }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val speech = remember(context) {
        SpeechController(context.applicationContext) { recognized -> staffInput = recognized }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        notice = if (granted) "마이크 권한을 허용했어요. 직원 말 듣기를 눌러 시작하세요."
        else "마이크 권한이 없어도 직접 입력할 수 있어요. 권한을 다시 요청하거나 앱 설정에서 허용해주세요."
    }
    DisposableEffect(speech, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) speech.stopAll()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            speech.close()
        }
    }
    LaunchedEffect(screen) {
        if (screen != 1) speech.stopAll()
        if (screen != 2) { selectMode = false; selectedIds = listOf() }
    }
    val voiceBusy = speech.session.phase != VoicePhase.IDLE

    val pal = Palettes[themeMode.coerceIn(0, Palettes.lastIndex)]
    val dark = pal.dark
    val colors = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = pal.primary, onPrimary = pal.onPrimary,
        background = pal.bg, onBackground = pal.ink,
        surface = pal.bg, onSurface = pal.ink, onSurfaceVariant = pal.muted,
        secondaryContainer = pal.soft, onSecondaryContainer = pal.ink,
        surfaceContainerHigh = pal.soft, outline = pal.outline
    )
    // 상태바·내비게이션바 아이콘이 배경과 겹쳐 안 보이지 않도록 밝기 맞춤
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    MaterialTheme(colorScheme = colors) {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    Text("TTV.", Modifier.fillMaxWidth().statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                        fontSize = 28.sp, fontWeight = FontWeight.Bold)
                },
                bottomBar = {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        listOf("홈", "대화", "기록", "설정").forEachIndexed { i, title ->
                            NavigationBarItem(selected = screen == i, onClick = {
                                if (screen != i) speech.stopAll()
                                screen = i
                            },
                                icon = { Text(listOf("⌂", "…", "▤", "⚙")[i], fontSize = 25.sp) },
                                label = { Text(title) })
                        }
                    }
                }
            ) { padding ->
                Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp).padding(bottom = 24.dp)) {
                    when (screen) {
                        0 -> {
                            Spacer(Modifier.height(52.dp))
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("말을 눈으로, 답변을 목소리로", color = Muted, fontSize = 13.sp)
                                Spacer(Modifier.height(18.dp))
                                Text("대화를 시작해볼까요?", fontSize = 27.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                Text("상대방의 말은 자막으로,\n내 답변은 목소리로 전달하세요.", color = Muted,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 24.sp)
                                Spacer(Modifier.height(34.dp))
                                Button(onClick = { screen = 1 }, shape = RoundedCornerShape(26.dp),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 166.dp)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(vertical = 24.dp)) {
                                        Text("대화 시작하기", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                                        Spacer(Modifier.height(14.dp)); Text("→", fontSize = 27.sp)
                                    }
                                }
                                Spacer(Modifier.height(18.dp))
                                Text("짧은 안내를 듣고, 확인한 답변을 읽어주세요.", fontSize = 12.sp, color = Muted)
                            }
                        }
                        1 -> {
                            Title("대화")

                            SectionLabel("직원 말 듣기")
                            Text("기기의 음성 인식 서비스가 음성을 서버로 전송할 수 있습니다. 상대방에게 알린 뒤 시작하세요.",
                                color = Muted, fontSize = 12.sp)
                            Button(
                                onClick = {
                                    notice = ""
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        permissionDenied = false
                                        speech.startListening()
                                    } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                enabled = !voiceBusy && staffInput.isBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("직원 말 듣기 시작") }
                            if (staffInput.isNotBlank()) Text("입력한 문장을 먼저 추가하거나 지우면 다시 들을 수 있어요.",
                                color = Muted, fontSize = 12.sp)
                            if (speech.session.phase == VoicePhase.LISTENING) {
                                OutlinedButton(onClick = { speech.finishListening() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("듣기 종료 · 인식 결과 받기")
                                }
                            }
                            if (voiceBusy) {
                                OutlinedButton(onClick = { speech.stopAll() }, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (speech.session.phase == VoicePhase.SPEAKING) "읽어주기 중지" else "음성 인식 취소")
                                }
                            }
                            Text(speech.message, color = Ink, fontSize = 14.sp,
                                modifier = Modifier.padding(vertical = 8.dp))
                            if (speech.session.partial.isNotBlank()) Text("인식 중: ${speech.session.partial}",
                                color = Muted, fontSize = 18.sp)
                            if (permissionDenied) {
                                TextButton(onClick = {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${context.packageName}")))
                                }) { Text("앱 설정에서 마이크 권한 확인") }
                            }

                            OutlinedTextField(
                                value = staffInput,
                                onValueChange = { staffInput = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("상대방 안내 문장") },
                                placeholder = { Text("다음 진료 방문은 금요일 오후2시 신분증 지참해서 오세요") },
                                supportingText = { Text("인식한 문장을 확인·수정하거나 직접 입력하세요.") },
                                enabled = !voiceBusy,
                                shape = RoundedCornerShape(14.dp)
                            )
                            Button(
                                onClick = {
                                    log = log + Msg(false, staffInput.trim())
                                    replySourceIndex = if (suggestions && replyServer.isNotEmpty()) log.lastIndex else null
                                    staffInput = ""
                                    notice = "안내를 추가했어요. 아래 핵심정보를 확인해주세요."
                                },
                                enabled = staffInput.isNotBlank() && !voiceBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("안내 추가 · 핵심정보 추출") }
                            Spacer(Modifier.height(12.dp))

                            // 대화 저장 / 초기화
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        if (log.isEmpty()) {
                                            notice = "저장할 대화가 없어요."
                                        } else {
                                            val time = SimpleDateFormat("M월 d일 HH:mm", Locale.KOREA).format(Date())
                                            saved = listOf(SavedChat(time, log)) + saved
                                            notice = "대화를 저장했어요. 기록 탭에서 확인할 수 있어요."
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("대화 저장") }
                                OutlinedButton(
                                    onClick = { showReset = true },
                                    modifier = Modifier.weight(1f)
                                ) { Text("초기화") }

                            }
                            Spacer(Modifier.height(20.dp))

                            if (log.isEmpty()) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("아직 대화가 없어요.", color = Muted)
                                    TextButton(onClick = { log = InitialLog; notice = "" }) { Text("예시 대화 불러오기") }
                                }
                            }
                            log.forEach { msg ->
                                Bubble(msg, fontSize, speakers)
                                Spacer(Modifier.height(14.dp))
                            }

                            if (info && log.isNotEmpty()) {
                                SectionLabel("핵심정보")
                                Text("일정·날짜·시간·준비물 표현을 찾습니다. 원문과 함께 확인하세요.",
                                    color = Muted, fontSize = 12.sp)
                                log.filter { !it.mine }.forEachIndexed { index, msg ->
                                    val result = remember(msg.text) { KeyInfoExtractor.extract(msg.text) }
                                    KeyInfoCard(index + 1, result)
                                }
                            }
                            if (suggestions) {
                                SectionLabel("이렇게 답해보세요")
                                if (replyStatus.isNotEmpty()) {
                                    Text(replyStatus, color = Muted, fontSize = 13.sp)
                                }
                                generatedReplies.ifEmpty { DefaultReplies }.forEach { phrase ->
                                    OutlinedButton(onClick = { answer = phrase; notice = "답변을 확인한 뒤 읽어주기를 눌러주세요." },
                                        modifier = Modifier.fillMaxWidth()) { Text(phrase) }
                                }
                            }
                            if (phrases.isNotEmpty()) {
                                var showPhrases by rememberSaveable { mutableStateOf(false) }
                                TextButton(onClick = { showPhrases = !showPhrases }) {
                                    Text(if (showPhrases) "자주 쓰는 답변 접기" else "자주 쓰는 답변 보기")
                                }
                                if (showPhrases) phrases.forEach { phrase ->
                                    TextButton(onClick = { answer = phrase }, modifier = Modifier.fillMaxWidth()) { Text(phrase) }
                                }
                            }
                            OutlinedTextField(value = answer, onValueChange = { answer = it; notice = "" },
                                modifier = Modifier.fillMaxWidth(), label = { Text("내 답변") },
                                placeholder = { Text("전달할 말을 입력하세요") }, shape = RoundedCornerShape(14.dp))
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                if (answer.isBlank()) {
                                    notice = "답변을 입력하거나 선택해주세요."
                                } else {
                                    val text = answer.trim()
                                    if (speech.speak(text, listOf(0.8f, 1.0f, 1.2f)[speed])) {
                                        log = log + Msg(true, text)
                                        notice = "전달할 답변: $text"
                                    }
                                }
                            }, enabled = speech.ttsReady && speech.session.phase != VoicePhase.SPEAKING,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp), shape = RoundedCornerShape(14.dp)) {
                                Text("답변 읽어주기", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            }
                            Text(speech.ttsStatus, color = Muted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 8.dp))
                            if (speech.session.phase == VoicePhase.SPEAKING) {
                                Text("답변 읽는 중", fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 8.dp))
                                OutlinedButton(onClick = { speech.stopAll() }, modifier = Modifier.fillMaxWidth()) {
                                    Text("읽어주기 중지")
                                }
                            }
                            if (speech.lastSpoken.isNotBlank()) {
                                Text("마지막 읽어주기: ${speech.lastSpoken}", fontSize = 18.sp,
                                    modifier = Modifier.padding(top = 8.dp))
                                TextButton(onClick = { speech.speak(speech.lastSpoken, listOf(0.8f, 1.0f, 1.2f)[speed]) },
                                    enabled = speech.ttsReady && !voiceBusy) { Text("마지막 답변 다시 읽기") }
                            }
                            if (notice.isNotEmpty()) Text(notice, color = Muted, fontSize = 13.sp,
                                modifier = Modifier.padding(top = 12.dp))

                            if (showReset) {
                                AlertDialog(
                                    onDismissRequest = { showReset = false },
                                    title = { Text("대화를 초기화할까요?") },
                                    text = { Text("현재 대화 내용이 모두 지워져요. 저장하지 않은 대화는 되돌릴 수 없어요.") },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            replySourceIndex = null
                                            speech.clearConversation()
                                            log = listOf()
                                            answer = ""
                                            staffInput = ""
                                            notice = ""
                                            showReset = false
                                        }) { Text("초기화") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showReset = false }) { Text("취소") }
                                    }
                                )
                            }
                        }
                        2 -> {
                            Title("기록")
                            Text(
                                if (saved.isEmpty()) "저장한 대화가 아직 없어요."
                                else if (selectMode) "삭제할 대화를 선택하세요 · ${selectedIds.size}개 선택됨"
                                else "저장한 대화 ${saved.size}개",
                                color = Muted
                            )
                            if (saved.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                if (!selectMode) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            selectMode = true; selectedIds = listOf(); openId = -1L
                                        }, modifier = Modifier.weight(1f)) { Text("선택") }
                                        OutlinedButton(onClick = { deleteDialog = 1 },
                                            modifier = Modifier.weight(1f)) { Text("전체 삭제") }
                                    }
                                } else {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            selectedIds = if (selectedIds.size == saved.size) listOf() else saved.map { it.id }
                                        }, modifier = Modifier.weight(1f)) {
                                            Text(if (selectedIds.size == saved.size) "선택 해제" else "전체 선택")
                                        }
                                        OutlinedButton(onClick = { selectMode = false; selectedIds = listOf() },
                                            modifier = Modifier.weight(1f)) { Text("취소") }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = { deleteDialog = 2 }, enabled = selectedIds.isNotEmpty(),
                                        modifier = Modifier.fillMaxWidth()) { Text("선택 삭제 · ${selectedIds.size}개") }
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            saved.forEach { chat ->
                                val open = openId == chat.id
                                val checked = chat.id in selectedIds
                                Row(Modifier.fillMaxWidth().background(Soft, RoundedCornerShape(16.dp))
                                    .clickable {
                                        if (selectMode) selectedIds = if (checked) selectedIds - chat.id else selectedIds + chat.id
                                        else openId = if (open) -1L else chat.id
                                    }.padding(16.dp)) {
                                    if (selectMode) Checkbox(checked = checked, onCheckedChange = null,
                                        modifier = Modifier.padding(end = 12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("대화 · ${chat.time}", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                                Text("${chat.messages.size}개 메시지 · ${chat.messages.last().text}",
                                                    fontSize = 13.sp, color = Muted, maxLines = 1,
                                                    modifier = Modifier.padding(top = 4.dp))
                                            }
                                            if (!selectMode) Text(if (open) "−" else "+", fontSize = 20.sp)
                                        }
                                        if (open && !selectMode) {
                                            Spacer(Modifier.height(16.dp))
                                            chat.messages.forEach { msg ->
                                                Bubble(msg, 0, speakers)
                                                Spacer(Modifier.height(10.dp))
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }
                            if (deleteDialog != 0) {
                                val all = deleteDialog == 1
                                val count = if (all) saved.size else selectedIds.size
                                AlertDialog(
                                    onDismissRequest = { deleteDialog = 0 },
                                    title = { Text(if (all) "전체 삭제할까요?" else "선택한 대화를 삭제할까요?") },
                                    text = { Text("저장한 대화 ${count}개가 삭제돼요. 삭제한 대화는 되돌릴 수 없어요.") },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            saved = if (all) listOf() else saved.filter { it.id !in selectedIds }
                                            selectedIds = listOf(); selectMode = false
                                            openId = -1L; deleteDialog = 0
                                        }) { Text("삭제") }
                                    },
                                    dismissButton = { TextButton(onClick = { deleteDialog = 0 }) { Text("취소") } }
                                )
                            }
                        }
                        3 -> {
                            Title("설정"); Text("내게 편한 대화로 맞춰보세요.", color = Muted)
                            SectionLabel("음성 처리")
                            SettingSwitch("상대방 이름표 표시", "화자 자동 구분 없이 상대방으로 표시해요", speakers) { speakers = it }
                            Text("화자 자동 구분과 별도 잡음 제거는 지원하지 않습니다.", color = Muted, fontSize = 12.sp)
                            SectionLabel("자막과 화면")
                            Choice("화면 테마", ThemeNames, themeMode) { themeMode = it }
                            Choice("자막 글자 크기", listOf("작게", "보통", "크게"), fontSize) { fontSize = it }
                            Text("다음 진료는 금요일 오후 2시예요.", Modifier.fillMaxWidth()
                                .background(Soft, RoundedCornerShape(12.dp)).padding(16.dp),
                                fontSize = listOf(17, 21, 26)[fontSize].sp)
                            SettingSwitch("핵심정보 표시", "", info) { info = it }
                            SettingSwitch("추천 답변 표시", "", suggestions) {
                                suggestions = it
                                if (!it) replySourceIndex = null
                            }
                            ReplyServerSettings(replyServer) { address ->
                                if (address != replyServer) {
                                    replySourceIndex = null
                                    replyServer = address
                                    replyPreferences.edit().putString("address", address).apply()
                                }
                            }
                            SectionLabel("답변 읽어주기")
                            Choice("읽기 속도", listOf("느리게", "보통", "빠르게"), speed) { speed = it }
                            var editing by rememberSaveable { mutableStateOf(false) }
                            var newPhrase by rememberSaveable { mutableStateOf("") }
                            TextButton(onClick = { editing = !editing }, modifier = Modifier.fillMaxWidth()) {
                                Text("자주 쓰는 답변 관리 · ${phrases.size}개 ${if (editing) "−" else "+"}")
                            }
                            if (editing) {
                                phrases.forEachIndexed { i, phrase ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OutlinedTextField(value = phrase, onValueChange = { value ->
                                            phrases = phrases.toMutableList().also { it[i] = value }
                                        }, modifier = Modifier.weight(1f), label = { Text("문구 ${i + 1}") })
                                        TextButton(onClick = { phrases = phrases.filterIndexed { index, _ -> index != i } }) { Text("삭제") }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                }
                                OutlinedTextField(value = newPhrase, onValueChange = { newPhrase = it },
                                    modifier = Modifier.fillMaxWidth(), label = { Text("새 문구") })
                                Button(onClick = { phrases = phrases + newPhrase.trim(); newPhrase = "" },
                                    enabled = newPhrase.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("문구 추가") }
                            }
                            Text("STT는 버튼을 눌러 짧은 안내를 인식합니다. 읽어주기 중에는 마이크를 사용하지 않습니다.\n저장 버튼을 누른 대화는 이 기기에 남아요.",
                                fontSize = 12.sp, color = Muted, modifier = Modifier.padding(top = 24.dp))
                        }
                    }
                }
            }
            SplashOverlay(visible = showSplash, bg = pal.bg, ink = pal.ink,
                muted = pal.muted, accent = pal.primary) { showSplash = false }
        }
    }
}

// 앱을 켤 때 잠깐 보이는 시작 화면: 현재 테마의 배경·글자·포인트 색을 그대로 사용
// 시간·크기를 바꾸고 싶으면 delay(1800), fontSize = 64.sp, tween(700) 숫자를 수정
@Composable
private fun SplashOverlay(
    visible: Boolean, bg: Color, ink: Color, muted: Color, accent: Color, onDone: () -> Unit
) {
    LaunchedEffect(visible) {
        if (visible) {
            delay(1800)          // 시작 화면이 떠 있는 시간(밀리초)
            onDone()
        }
    }
    AnimatedVisibility(visible = visible, enter = EnterTransition.None, exit = fadeOut(tween(450))) {
        val reveal = remember { Animatable(0f) }
        val dot = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            // 1) TTV 글자가 부드럽게 나타나고  2) 마침표가 통통 튀며 찍힌다
            reveal.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
            dot.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow))
        }
        Box(Modifier.fillMaxSize().background(bg).pointerInput(Unit) {},   // 시작 화면 중 터치 차단
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.graphicsLayer {
                    alpha = reveal.value
                    scaleX = 0.85f + 0.15f * reveal.value
                    scaleY = 0.85f + 0.15f * reveal.value
                }) {
                    Text("TTV", color = ink, fontSize = 64.sp, fontWeight = FontWeight.Bold)
                    Text(".", color = accent, fontSize = 64.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.graphicsLayer {
                            scaleX = dot.value
                            scaleY = dot.value
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        })
                }
                Spacer(Modifier.height(14.dp))
                Text("말을 눈으로, 답변을 목소리로", color = muted, fontSize = 15.sp,
                    modifier = Modifier.graphicsLayer { alpha = reveal.value })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KeyInfoCard(number: Int, result: KeyInfoResult) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)
        .background(Soft, RoundedCornerShape(12.dp)).padding(14.dp)) {
        Text("안내 $number", color = Muted, fontSize = 12.sp)
        if (result.needsConfirmation) {
            Text("확인 필요 · 부정·변경·조건 표현이 있어 원문을 표시합니다.",
                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 8.dp))
        } else if (result.tags.isEmpty()) {
            Text("추출된 핵심정보가 없어요. 원문을 확인해주세요.",
                color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)) {
                result.tags.forEach { tag ->
                    Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(8.dp)) {
                        Text(tag.label, Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        Text("원문: ${result.source}", color = Muted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun Bubble(msg: Msg, fontSize: Int, speakers: Boolean) {
    val mine = msg.mine
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (mine || speakers) Text(if (mine) "나" else "상대방", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primary else Soft,
            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else Ink,
            shape = if (mine) RoundedCornerShape(20.dp, 4.dp, 20.dp, 20.dp)
            else RoundedCornerShape(4.dp, 20.dp, 20.dp, 20.dp),
            modifier = Modifier.fillMaxWidth(0.85f)
        ) {
            Text(msg.text, modifier = Modifier.padding(20.dp),
                fontSize = listOf(17, 21, 26)[fontSize].sp,
                lineHeight = listOf(27, 32, 38)[fontSize].sp)
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 12.dp))
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp))
}

@Composable
private fun SettingSwitch(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 16.sp)
            if (description.isNotEmpty()) Text(description, fontSize = 12.sp, color = Muted,
                modifier = Modifier.padding(top = 5.dp))
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider(color = Soft)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choice(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(title, fontSize = 16.sp)
    FlowRow(Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, option ->
            FilterChip(selected = selected == i, onClick = { onSelect(i) }, label = { Text(option) })
        }
    }
}
@Composable
private fun ReplyServerSettings(address: String, onSave: (String) -> Unit) {
    var draft by rememberSaveable(address) { mutableStateOf(address) }
    var status by remember(address) { mutableStateOf("") }
    var checking by remember(address) { mutableStateOf(false) }
    val normalized = ReplySuggester.normalizeAddress(draft)

    LaunchedEffect(address, checking) {
        if (checking) {
            status = try {
                if (ReplySuggester.isReady(address)) "연결됨 · 모델 준비 완료"
                else "서버에서 모델 준비 상태를 확인하지 못했어요."
            } catch (error: ReplySuggester.ServerResponseException) {
                if (error.status == 503) "모델을 불러오는 중이에요. 잠시 후 다시 확인해주세요."
                else "서버 상태를 확인할 수 없어요 (HTTP " + error.status + ")."
            } catch (_: IOException) {
                "서버에 연결하지 못했어요. 주소와 Wi-Fi를 확인해주세요."
            } catch (_: JSONException) {
                "서버 상태 응답을 읽지 못했어요."
            }
            checking = false
        }
    }

    SectionLabel("AI 추천답변 서버")
    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it; status = "" },
        enabled = !checking,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Orange Pi 주소") },
        placeholder = { Text("http://192.168.1.20:8080") },
        singleLine = true,
        isError = draft.isNotBlank() && normalized == null,
        supportingText = {
            Text(if (draft.isNotBlank() && normalized == null) "http://IP:포트 형식으로 입력해주세요."
                else "연동 시 추가한 안내 문장이 이 서버로 전송됩니다. 신뢰할 수 있는 Wi-Fi에서 사용해주세요.")
        }
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val savedAddress = normalized.orEmpty()
                onSave(savedAddress)
                draft = savedAddress
            },
            enabled = !checking && (normalized != null || draft.isBlank()) && normalized.orEmpty() != address
        ) { Text("주소 저장") }
        OutlinedButton(
            onClick = { checking = true },
            enabled = !checking && address.isNotEmpty() && normalized == address
        ) { Text("서버 연결 확인") }
    }
    if (checking || status.isNotEmpty()) {
        Text(if (checking) "연결 확인 중…" else status, color = Muted, fontSize = 13.sp)
    }
}

