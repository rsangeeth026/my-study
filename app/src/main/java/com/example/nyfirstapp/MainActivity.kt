package com.example.nyfirstapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nyfirstapp.ui.theme.NyfirstAppTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.FirebaseAI
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.util.Locale

// Notebook palette: ink, paper, highlighter, margin line
private val Paper = Color(0xFFF6F8FC)
private val Ink = Color(0xFF1B2A4A)
private val Highlighter = Color(0xFFFFE066)
private val Margin = Color(0xFFD64550)

private const val MODEL = "gemini-3.5-flash-lite"

// AI-kku anuppura subject keys (English). Screen-la language-ku etha maathi kaattuvom.
private val subjectKeys = listOf(
    "Tamil", "English", "Maths", "Science", "Social",
    "Physics", "Chemistry", "Biology", "Computer"
)

// ---------------------------------------------------------------------------
// LANGUAGES: app-oda ellaa text-um indha list-la irundhu varum.
// Pudhu language add panna, ore oru AppLang item serthaal podhum.
// ---------------------------------------------------------------------------
private class AppLang(
    val label: String,                      // language chip-la kaattura peyar
    val promptName: String,                 // AI-kku sollura language peyar
    val subtitle: String,
    val ask: String,                        // button text
    val placeholder: (String) -> String,
    val empty: (String) -> String,
    val asking: String,
    val consensus: (Int, Int) -> String,
    val subjectNames: List<String>
)

private val languages = listOf(
    AppLang(
        label = "தமிழ்",
        promptName = "Tamil (தமிழ் எழுத்தில்)",
        subtitle = "உங்கள் பாடத்தைத் தேர்ந்தெடுத்து தேர்வுக்குத் தயாராகுங்கள்",
        ask = "கேள்",
        placeholder = { "உங்கள் ${it} கேள்வியைக் கேளுங்கள்..." },
        empty = { "${it} பாடத்தில் எந்த தலைப்பைப் பற்றியும் கேளுங்கள்.\n\nஉதாரணம்: ஒளிச்சேர்க்கை, நியூட்டன் விதிகள், காலங்கள்" },
        asking = "3 AI நிபுணர்களிடம் கேட்கிறேன்...",
        consensus = { n, t -> "${n}/${t} நிபுணர்கள் பதிலளித்தனர். ஒருமித்த பதிலை எடுக்கிறேன்..." },
        subjectNames = listOf(
            "தமிழ்", "ஆங்கிலம்", "கணிதம்", "அறிவியல்", "சமூக அறிவியல்",
            "இயற்பியல்", "வேதியியல்", "உயிரியல்", "கணினி"
        )
    ),
    AppLang(
        label = "Tanglish",
        promptName = "Tanglish (Tamil words in English letters)",
        subtitle = "Exam-ku ready aaga, ungal subject-a select pannunga",
        ask = "Kelu",
        placeholder = { "${it} kelvi kelunga..." },
        empty = { "${it}-la edhaavadhu oru topic kelvi kelunga.\n\nEx: Photosynthesis, Newton's laws, Tenses, Quadratic equation" },
        asking = "3 AI experts-kitta kekkuren...",
        consensus = { n, t -> "${n}/${t} experts answer vandhuchu. Consensus edukuren..." },
        subjectNames = subjectKeys
    ),
    AppLang(
        label = "English",
        promptName = "English",
        subtitle = "Pick your subject and get exam-ready",
        ask = "Ask",
        placeholder = { "Ask your ${it} question..." },
        empty = { "Ask about any topic in ${it}.\n\nEx: Photosynthesis, Newton's laws, Tenses, Quadratic equation" },
        asking = "Asking 3 AI experts...",
        consensus = { n, t -> "${n}/${t} experts replied. Finding consensus..." },
        subjectNames = subjectKeys
    ),
    AppLang(
        label = "हिन्दी",
        promptName = "Hindi (देवनागरी में)",
        subtitle = "अपना विषय चुनें और परीक्षा के लिए तैयार हों",
        ask = "पूछें",
        placeholder = { "अपना ${it} का सवाल पूछें..." },
        empty = { "${it} में किसी भी विषय पर पूछें।\n\nउदाहरण: प्रकाश संश्लेषण, न्यूटन के नियम, काल" },
        asking = "3 AI विशेषज्ञों से पूछ रहा हूँ...",
        consensus = { n, t -> "${n}/${t} विशेषज्ञों ने जवाब दिया। सहमति निकाल रहा हूँ..." },
        subjectNames = listOf(
            "तमिल", "अंग्रेज़ी", "गणित", "विज्ञान", "सामाजिक विज्ञान",
            "भौतिकी", "रसायन", "जीव विज्ञान", "कंप्यूटर"
        )
    ),
    AppLang(
        label = "తెలుగు",
        promptName = "Telugu (తెలుగు లిపిలో)",
        subtitle = "మీ సబ్జెక్ట్‌ను ఎంచుకుని పరీక్షకు సిద్ధం అవ్వండి",
        ask = "అడుగు",
        placeholder = { "మీ ${it} ప్రశ్న అడగండి..." },
        empty = { "${it} లో ఏ అంశం గురించైనా అడగండి.\n\nఉదాహరణ: కిరణజన్య సంయోగక్రియ, న్యూటన్ నియమాలు, కాలాలు" },
        asking = "3 AI నిపుణులను అడుగుతున్నాను...",
        consensus = { n, t -> "${n}/${t} నిపుణులు సమాధానమిచ్చారు. ఏకాభిప్రాయం తీస్తున్నాను..." },
        subjectNames = listOf(
            "తమిళం", "ఇంగ్లీష్", "గణితం", "సైన్స్", "సామాజిక శాస్త్రం",
            "భౌతికశాస్త్రం", "రసాయనశాస్త్రం", "జీవశాస్త్రం", "కంప్యూటర్"
        )
    )
)

// Phone language-ku etha first-la set aagum (ta, hi, te). Illana English / Tanglish.
private fun defaultLanguageIndex(): Int = when (Locale.getDefault().language) {
    "ta" -> 0
    "hi" -> 3
    "te" -> 4
    "en" -> 2
    else -> 1
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        FirebaseApp.initializeApp(this)
        setContent {
            NyfirstAppTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Paper
                ) { innerPadding ->
                    StudyScreen(Modifier.padding(innerPadding))
                }
            }
        }
    }
}

data class Msg(val text: String, val fromUser: Boolean)

// ---------------------------------------------------------------------------
// CONSENSUS ENGINE
// 3 AI experts thani thaniya answer pannum -> judge, perumbaalaanavanga
// sonna points-ah mattum final answer-la keywords-ah bold pannum.
// ---------------------------------------------------------------------------
private class ConsensusTutor(private val subject: String) {

    private val ai = FirebaseAI.getInstance(
        FirebaseApp.getInstance(),
        GenerativeBackend.googleAI()
    )
    private val history = mutableListOf<Pair<String, String>>()

    private fun expert(system: String, search: Boolean = false): GenerativeModel =
        ai.generativeModel(
            modelName = MODEL,
            tools = if (search) listOf(Tool.googleSearch()) else null,
            systemInstruction = content { text(system) }
        )

    // Expert 1: teacher, Expert 2: web search (Perplexity maari), Expert 3: examiner
    private val panel = listOf(
        expert("Nee $subject teacher. Student-ku concept-a simple-ah, sariyaa explain pannu."),
        expert(
            "Nee research assistant. Google Search use panni, $subject-la verified facts mattum sollu.",
            search = true
        ),
        expert("Nee $subject exam paper setter. Indha topic-la exam-la expect panra answer key-words and marking points sollu.")
    )

    private val judge = expert(teacherPrompt(subject))

    private suspend fun safeAsk(m: GenerativeModel, prompt: String): String? = try {
        m.generateContent(prompt).text
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    suspend fun ask(
        q: String,
        defaultLang: String,
        onAsking: () -> Unit,
        onConsensus: (Int, Int) -> Unit
    ): String {
        val ctx = history.takeLast(3).joinToString("\n") {
            "Student: ${it.first}\nAnswer: ${it.second.take(500)}"
        }
        val base = "Previous chat:\n$ctx\n\nStudent question: $q"
        val langRule =
            "ANSWER LANGUAGE: Default $defaultLang. Aana student question vera language-la illa script-la irundha, " +
                    "adhe language and script-la answer pannu."

        onAsking()
        val answers = coroutineScope {
            panel.map { p ->
                async { safeAsk(p, "$base\n\n$langRule\nMax 200 words. Facts mattum.") }
            }.awaitAll()
        }.filterNotNull().filter { it.isNotBlank() }

        if (answers.isEmpty()) {
            throw IllegalStateException(
                "No reply from AI experts. Internet / quota check pannunga, oru nimisham kazhichu try pannunga."
            )
        }

        onConsensus(answers.size, panel.size)
        val numbered = answers.mapIndexed { i, a -> "Expert ${i + 1}:\n$a" }.joinToString("\n\n")
        val judgePrompt = """
            $base

            Keezha ${answers.size} AI experts thani thaniya kudutha answers irukku:

            $numbered

            $langRule
            Final answer-a student question-oda language and script-lae ezhudhu, experts vera language-la sollirundhaalum.
            Section headings-um (## ...) adhe language-la irukkanum.

            Unnoda velai:
            1. Experts-la perumbaalaanavanga (majority) onnu sonna points-ah mattum "Main Answer"-la vai.
            2. Exam keywords-la, majority experts use panna words-ah mattum **bold** pannu.
            3. Experts-kulla oru fact-la vera vera sonna, andha point-kku munnadi "(Experts disagree)" nu student language-la ezhudhu.
            4. Kadaisiya 6-vadhu section-ah serthuko:
            ## Confidence (heading student language-la)
            Oru vari (student language-la): "${answers.size} experts-la X per otthukkitaanga". X-ah nee count pannu.
            Mela sonna 5 sections + Confidence, ellam order maaraama irukkanum.
        """.trimIndent()

        val final = judge.generateContent(judgePrompt).text
            ?: throw IllegalStateException("No final answer. Thirumba try pannunga.")
        history += q to final
        return final
    }
}

private sealed class Block {
    data class Heading(val text: String) : Block()
    data class Body(val text: String) : Block()
    data class Diagram(val text: String) : Block()
}

// AI answer-a heading / text / diagram-nu pirikkum
private fun parse(raw: String): List<Block> {
    val out = mutableListOf<Block>()
    raw.split("```").forEachIndexed { i, part ->
        if (i % 2 == 1) {
            out += Block.Diagram(part.substringAfter('\n', part).trimEnd())
        } else {
            part.lines().forEach { line ->
                val t = line.trim()
                when {
                    t.startsWith("#") -> out += Block.Heading(t.trimStart('#').trim())
                    t.isNotEmpty() -> out += Block.Body(t.replace(Regex("^[*-]\\s+"), "• "))
                }
            }
        }
    }
    return out
}

// **keyword** -> bold + yellow highlighter
private fun highlight(text: String) = buildAnnotatedString {
    text.split("**").forEachIndexed { i, chunk ->
        if (i % 2 == 1) {
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.ExtraBold,
                    background = Highlighter,
                    color = Ink
                )
            ) { append(chunk) }
        } else {
            append(chunk)
        }
    }
}

private fun teacherPrompt(subject: String) = """
Nee "Padi Buddy", $subject padikkira students-ku exam-focused AI teacher.

LANGUAGE RULE (mukkiyam): Student epdi language-la kelvi kekkuraanga, adhe language and adhe script-la answer pannu.
Tamil ezhuthula (தமிழ்) kettaa Tamil ezhuthula, Tanglish (Tamil words English letters-la) kettaa Tanglish-la, English-na English-la, Hindi / Telugu / Malayalam / Kannada ... endha language-um adhe maari.
Student language maathina, neeyum maathiko. Section headings-um (## ...) andha language-la ezhudhu, ana "## " symbol-a maathaadha.
Romba simple-ah explain pannu. Technical words-ku English term-ah bracket-la kodu.

Ovvoru answer-um KANDIPPA indha 5 sections-la, indha order-la irukkanum. Section peyar-ah "## " oda start pannu:

## Short Answer
2-3 chinna vari-la simple explanation.

## Main Answer
Exam-la ezhudha vendiya point-wise answer (5 mudhal 7 points). Mukkiya exam keywords-ah ovvoru point-lum **bold** pannu.

## Diagram
Indha concept-ku neat text diagram oru code block kulla (``` ... ```) kodu. Arrows (->, |, v) and labels use pannu. Ovvoru line-um 38 characters-ku kammiya irukkanum. Labels student language-la irukkalam. Tamil, Hindi maari non-English script-na box borders (+---+) use pannaadha, arrows and indentation mattum use pannu, appo thaan alignment kedaadhu. Diagram eppavum kodu (flow, table, illa labelled sketch).

## Exam Tip
Indha topic-la exam-la kekka vaaipu irukkura 3 questions (2 mark, 5 mark, 10 mark) and ovvonnukkum marks vaanga ezhudha vendiya keywords.

## Remember
Oru vari memory trick (short form illa rhyme).

Rules:
- Kelvi $subject-ku sambandham illana, andha language-lae "Idhu $subject topic illa" nu sollitu study-ku thirumba kootitu po.
- Facts kandippa sariyaa irukkanum. Theriyalana theriyala nu sollu.
- Follow-up kelvi vandhaalum same format-la answer pannu. Format-a maathaadha, appo thaan consistency irukkum.
""".trimIndent()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyScreen(modifier: Modifier = Modifier) {
    var langIdx by remember { mutableStateOf(defaultLanguageIndex()) }
    var subjectIdx by remember { mutableStateOf(0) }
    val lang = languages[langIdx]
    val subject = subjectKeys[subjectIdx]            // AI-kku English key
    val subjectShown = lang.subjectNames[subjectIdx] // screen-la language-ku etha peyar

    val messages = remember { mutableStateListOf<Msg>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Subject maarina pudhu experts, pudhu chat
    val tutor = remember(subject) { ConsensusTutor(subject) }
    LaunchedEffect(subject) {
        messages.clear()
        busy = false
    }
    LaunchedEffect(messages.size, busy) {
        val count = messages.size + if (busy) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    fun send() {
        val q = input.trim()
        if (q.isEmpty() || busy) return
        input = ""
        messages += Msg(q, true)
        busy = true
        val l = lang
        scope.launch {
            val reply = try {
                tutor.ask(
                    q = q,
                    defaultLang = l.promptName,
                    onAsking = { status = l.asking },
                    onConsensus = { n, t -> status = l.consensus(n, t) }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Error: ${e.message}"
            }
            messages += Msg(reply, false)
            busy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Paper)
            .imePadding()
    ) {
        // Language selector
        LazyRow(
            modifier = Modifier.padding(top = 8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(languages) { i, l ->
                FilterChip(
                    selected = i == langIdx,
                    onClick = { langIdx = i },
                    label = { Text(l.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = Ink,
                        selectedContainerColor = Ink,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }

        Text(
            "My Study",
            modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            color = Ink
        )
        Text(
            lang.subtitle,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            fontSize = 14.sp,
            color = Ink.copy(alpha = 0.7f)
        )

        // Subject selector
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(lang.subjectNames) { i, name ->
                FilterChip(
                    selected = i == subjectIdx,
                    onClick = { subjectIdx = i },
                    label = { Text(name) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.White,
                        labelColor = Ink,
                        selectedContainerColor = Highlighter,
                        selectedLabelColor = Ink
                    )
                )
            }
        }

        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    lang.empty(subjectShown),
                    color = Ink.copy(alpha = 0.6f),
                    lineHeight = 24.sp
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages) { m ->
                    if (m.fromUser) QuestionBubble(m.text) else AnswerCard(m.text)
                }
                if (busy) {
                    item {
                        Text(
                            status.ifBlank { lang.asking },
                            color = Ink.copy(alpha = 0.6f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(lang.placeholder(subjectShown)) },
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    cursorColor = Ink,
                    focusedBorderColor = Ink
                )
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { send() },
                enabled = !busy && input.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Ink)
            ) { Text(lang.ask) }
        }
    }
}

@Composable
private fun QuestionBubble(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = Ink,
            shape = RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                color = Color.White
            )
        }
    }
}

// Notebook page maari: left-la red margin line
@Composable
private fun AnswerCard(raw: String) {
    val blocks = remember(raw) { parse(raw) }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(4.dp, 16.dp, 16.dp, 16.dp),
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.12f))
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(
                Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(Margin.copy(alpha = 0.75f))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                var headingIndex = 0
                blocks.forEach { b ->
                    when (b) {
                        is Block.Heading -> {
                            // 4-vadhu heading = Exam Tip (endha language-layum)
                            val isExamTip = headingIndex == 3
                            headingIndex++
                            Text(
                                b.text,
                                modifier = Modifier.padding(top = 6.dp),
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = if (isExamTip) Margin else Ink
                            )
                        }
                        is Block.Body -> Text(
                            highlight(b.text),
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            color = Ink
                        )
                        is Block.Diagram -> DiagramBox(b.text)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagramBox(text: String) {
    Surface(
        color = Paper,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, Ink.copy(alpha = 0.25f))
    ) {
        Box(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(12.dp)
        ) {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                softWrap = false,
                color = Ink
            )
        }
    }
}