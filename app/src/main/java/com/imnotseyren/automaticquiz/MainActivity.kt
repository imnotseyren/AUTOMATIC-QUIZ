package com.imnotseyren.automaticquiz

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.math.roundToInt

private data class PracticeQuestion(
    val prompt: String,
    val choices: List<String>,
    val answer: Int,
    val explanation: String
)

private val practiceQuestions = listOf(
    PracticeQuestion("Which planet is known as the Red Planet?", listOf("Venus", "Mars", "Jupiter", "Mercury"), 1, "Mars looks reddish because iron minerals in its soil have oxidized, or rusted."),
    PracticeQuestion("What is 8 × 7?", listOf("54", "56", "63", "48"), 1, "8 multiplied by 7 equals 56."),
    PracticeQuestion("Which part of a plant mainly absorbs water from soil?", listOf("Flower", "Leaf", "Root", "Stem"), 2, "Roots absorb water and dissolved minerals from the soil."),
    PracticeQuestion("What is the chemical symbol for oxygen?", listOf("Ox", "O", "Og", "Oy"), 1, "The chemical symbol for oxygen is O."),
    PracticeQuestion("Which state of matter has a fixed volume but no fixed shape?", listOf("Solid", "Liquid", "Gas", "Plasma"), 1, "A liquid keeps a fixed volume but takes the shape of its container."),
    PracticeQuestion("How many sides does a hexagon have?", listOf("Five", "Six", "Seven", "Eight"), 1, "A hexagon is a polygon with six sides."),
    PracticeQuestion("Which organ pumps blood around the human body?", listOf("Lungs", "Brain", "Heart", "Kidneys"), 2, "The heart pumps blood through the circulatory system."),
    PracticeQuestion("What is the process by which plants make food using light?", listOf("Respiration", "Photosynthesis", "Digestion", "Transpiration"), 1, "Photosynthesis uses light energy to help make sugars from carbon dioxide and water."),
    PracticeQuestion("Which fraction is equal to one half?", listOf("2/3", "2/4", "3/4", "1/3"), 1, "2/4 simplifies to 1/2 when the numerator and denominator are both divided by 2."),
    PracticeQuestion("At sea level, water usually boils at what temperature?", listOf("50°C", "75°C", "100°C", "125°C"), 2, "At standard atmospheric pressure, pure water boils at approximately 100°C.")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { AutomaticQuizApp() }
    }
}

@Composable
private fun AutomaticQuizApp() {
    val context = LocalContext.current
    val rootView = LocalView.current
    var index by remember { mutableIntStateOf(0) }
    var selected by remember { mutableIntStateOf(-1) }
    var checked by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var ocrRunning by remember { mutableStateOf(false) }
    var ocrResult by remember { mutableStateOf("OCR reads only this app's practice screen.") }
    var controlOffset by remember { mutableStateOf(IntOffset(0, 0)) }
    val question = practiceQuestions[index]

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFF55418B),
            secondary = Color(0xFF6750A4),
            background = Color(0xFFF7F5FC),
            surface = Color.White
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Color(0xFFF7F5FC)) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("AUTOMATIC QUIZ", fontSize = 13.sp, color = Color(0xFF6750A4), letterSpacing = 2.sp)
                Text("Practice assistant", fontSize = 28.sp, color = Color(0xFF211A2E))
                Text("A focused 10-question practice session. You stay in control of every answer.", color = Color(0xFF625D6B))
                LinearProgressIndicator(
                    progress = { if (completed) 1f else (index + 1) / 10f },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = Color(0xFF6750A4)
                )
                Text(if (completed) "Session complete · 10 / 10" else "QUESTION  ${index + 1} / 10", color = Color(0xFF6750A4), fontSize = 12.sp, letterSpacing = 1.5.sp)

                if (completed) {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Nice work — session finished.", fontSize = 22.sp)
                            Text("You reached the end of all 10 practice questions. The session has stopped.")
                            Button(onClick = { index = 0; selected = -1; checked = false; completed = false; ocrResult = "OCR reads only this app's practice screen." }) { Text("Restart practice") }
                        }
                    }
                } else {
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(question.prompt, fontSize = 20.sp, color = Color(0xFF211A2E))
                            question.choices.forEachIndexed { i, choice ->
                                val active = selected == i
                                OutlinedButton(
                                    onClick = { if (!checked) selected = i },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (active) Color(0xFFECE6FA) else Color.White
                                    ),
                                    border = androidx.compose.foundation.BorderStroke(
                                        if (active) 2.dp else 1.dp,
                                        if (active) Color(0xFF6750A4) else Color(0xFFE2DDE9)
                                    )
                                ) {
                                    Text("${'A' + i}.  $choice", modifier = Modifier.fillMaxWidth(), color = Color(0xFF292333))
                                }
                            }
                            if (checked) {
                                val correct = selected == question.answer
                                Text(if (correct) "That's right!" else "Not quite — review the explanation.", color = if (correct) Color(0xFF24734A) else Color(0xFF9A4B32))
                                Text("Answer: ${'A' + question.answer}. ${question.choices[question.answer]}", color = Color(0xFF292333))
                                Text(question.explanation, color = Color(0xFF625D6B))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { selected = -1; checked = false }, enabled = !checked) { Text("Clear") }
                                Button(onClick = { if (selected >= 0) checked = true }, enabled = selected >= 0 && !checked) { Text("Check answer") }
                            }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFEFEAF7))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("On-device question scan", color = Color(0xFF382B59), fontSize = 16.sp)
                        Text("Reads the visible practice question inside this app. It does not capture other apps or send images to a server.", color = Color(0xFF625D6B), fontSize = 13.sp)
                        OutlinedButton(
                            onClick = {
                                if (!ocrRunning && !completed) {
                                    ocrRunning = true
                                    val bitmap = Bitmap.createBitmap(rootView.width.coerceAtLeast(1), rootView.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                                    rootView.draw(Canvas(bitmap))
                                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                                    recognizer.process(InputImage.fromBitmap(bitmap, 0))
                                        .addOnSuccessListener { result ->
                                            ocrResult = result.text.ifBlank { "No readable text found. Try again." }
                                            ocrRunning = false
                                            recognizer.close()
                                            bitmap.recycle()
                                        }
                                        .addOnFailureListener { error ->
                                            ocrResult = "Scan failed: ${error.localizedMessage ?: "unknown error"}"
                                            ocrRunning = false
                                            recognizer.close()
                                            bitmap.recycle()
                                        }
                                }
                            },
                            enabled = !ocrRunning && !completed
                        ) { Text(if (ocrRunning) "Scanning…" else "Scan this practice screen") }
                        Text(ocrResult, color = Color(0xFF494354), fontSize = 12.sp)
                    }
                }

                Text("Movable quick controls", fontSize = 16.sp, color = Color(0xFF292333))
                Text("Drag this control strip anywhere in the practice workspace. A–D select an option; NEXT only advances after you check your answer.", fontSize = 12.sp, color = Color(0xFF625D6B))
                Spacer(Modifier.height(100.dp))
            }

            if (!completed) {
                Row(
                    modifier = Modifier
                        .offset { controlOffset }
                        .pointerInput(Unit) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                controlOffset = IntOffset(controlOffset.x + drag.x.roundToInt(), controlOffset.y + drag.y.roundToInt())
                            }
                        }
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 18.dp)
                        .background(Color(0xFF211A2E), RoundedCornerShape(28.dp))
                        .border(1.dp, Color(0xFF766A8E), RoundedCornerShape(28.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("A", "B", "C", "D").forEachIndexed { i, label ->
                        FilledTonalButton(
                            onClick = { if (!checked) selected = i },
                            enabled = !checked,
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp)
                        ) { Text(label) }
                    }
                    Button(
                        onClick = {
                            if (checked) {
                                if (index == 9) completed = true
                                else { index += 1; selected = -1; checked = false; ocrResult = "OCR reads only this app's practice screen." }
                            }
                        },
                        enabled = checked,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text("NEXT") }
                }
            }
        }
    }
}
