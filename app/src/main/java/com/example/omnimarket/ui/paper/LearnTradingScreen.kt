package com.example.omnimarket.ui.paper

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.omnimarket.domain.model.PaperLanguage
import com.example.omnimarket.domain.model.PaperLesson
import com.example.omnimarket.domain.model.PaperPracticeTask
import com.example.omnimarket.domain.model.PaperPracticeTaskId
import com.example.omnimarket.ui.components.GlassCard
import com.example.omnimarket.ui.components.GlassFilterChip
import com.example.omnimarket.ui.components.SmallMetaPill
import com.example.ui.theme.AccentGold
import com.example.ui.theme.LocalOmniMarketPalette
import com.example.ui.theme.OmniTypographyTokens

@Composable
fun LearnTradingScreen(
    lessons: List<PaperLesson>,
    practiceTasks: List<PaperPracticeTask>,
    language: PaperLanguage,
    onSelectLanguage: (PaperLanguage) -> Unit,
    onCompleteLesson: (String) -> Unit,
    onCompletePracticeTask: (PaperPracticeTaskId) -> Unit,
    onGoToTradeTab: () -> Unit,
    onGoToHistoryTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmniMarketPalette.current
    val isHindi = language == PaperLanguage.HINDI
    var expandedLessonId by remember { mutableStateOf<String?>(lessons.firstOrNull()?.id) }
    val completedLessons = lessons.count { it.isCompleted }
    val completedTasks = practiceTasks.count { it.isCompleted }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("learn_trading_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "learn_header", contentType = "header") {
            GlassCard(cornerRadius = 18.dp, contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = "Trading academy",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = if (isHindi) "ट्रेडिंग सीखें (Demo Academy)" else "Learn Trading Academy",
                                style = OmniTypographyTokens.sectionHeading,
                                color = palette.primaryText
                            )
                            Text(
                                text = if (isHindi) {
                                    "पाठ $completedLessons/${lessons.size} • अभ्यास $completedTasks/${practiceTasks.size}"
                                } else {
                                    "Lessons $completedLessons/${lessons.size} • Practice $completedTasks/${practiceTasks.size}"
                                },
                                style = OmniTypographyTokens.secondaryLabel,
                                color = palette.secondaryText
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = {
                        val total = (lessons.size + practiceTasks.size).coerceAtLeast(1)
                        (completedLessons + completedTasks).toFloat() / total.toFloat()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = palette.primaryAccent,
                    trackColor = palette.subtleBorder
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaperLanguage.entries.forEach { lang ->
                        GlassFilterChip(
                            label = lang.label,
                            selected = language == lang,
                            accentColor = palette.violetAccent,
                            onClick = { onSelectLanguage(lang) },
                            solidSelectedFill = true,
                            testTag = "learn_lang_${lang.name.lowercase()}"
                        )
                    }
                }
            }
        }

        item(key = "practice_header", contentType = "section_header") {
            Text(
                text = if (isHindi) "गाइडेड प्रैक्टिस टास्क (7 कदम)" else "Guided Practice Mode (7 Exercises)",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }

        items(
            items = practiceTasks,
            key = { "practice_${it.id.name}" },
            contentType = { "practice_task" }
        ) { task ->
            PracticeTaskCard(
                task = task,
                isHindi = isHindi,
                onTryNow = {
                    when (task.id) {
                        PaperPracticeTaskId.FIRST_BUY,
                        PaperPracticeTaskId.FIRST_SELL,
                        PaperPracticeTaskId.SET_STOP_LOSS,
                        PaperPracticeTaskId.UNDERSTAND_FEES,
                        PaperPracticeTaskId.MANAGE_RISK -> onGoToTradeTab()
                        PaperPracticeTaskId.REVIEW_LOSS -> onGoToHistoryTab()
                        PaperPracticeTaskId.READ_CANDLESTICK -> onCompletePracticeTask(task.id)
                    }
                },
                onMarkComplete = { onCompletePracticeTask(task.id) }
            )
        }

        item(key = "lessons_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isHindi) "बिगिनर पाठ और क्विज़ (10 पाठ)" else "Beginner Lessons & Quizzes (10 Lessons)",
                style = OmniTypographyTokens.sectionHeading,
                color = palette.primaryText
            )
        }

        items(
            items = lessons,
            key = { it.id },
            contentType = { "lesson_card" }
        ) { lesson ->
            LessonAccordionCard(
                lesson = lesson,
                isHindi = isHindi,
                expanded = expandedLessonId == lesson.id,
                onToggleExpand = {
                    expandedLessonId = if (expandedLessonId == lesson.id) null else lesson.id
                },
                onCompleteLesson = { onCompleteLesson(lesson.id) }
            )
        }
    }
}

@Composable
private fun PracticeTaskCard(
    task: PaperPracticeTask,
    isHindi: Boolean,
    onTryNow: () -> Unit,
    onMarkComplete: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    GlassCard(
        modifier = Modifier.testTag("practice_task_${task.id.name.lowercase()}"),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = if (task.isCompleted) "Completed" else "Pending exercise",
                    tint = if (task.isCompleted) palette.positive else palette.secondaryText.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "${task.orderNumber}. ${if (isHindi) task.titleHi else task.titleEn}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SmallMetaPill(
                label = if (task.isCompleted) {
                    if (isHindi) "पूर्ण" else "DONE"
                } else {
                    if (isHindi) "अभ्यास" else "TODO"
                },
                color = if (task.isCompleted) palette.positive else AccentGold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isHindi) task.descriptionHi else task.descriptionEn,
            style = MaterialTheme.typography.bodySmall,
            color = palette.secondaryText
        )
        if (!task.isCompleted) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onTryNow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = Color(0xFF080D19)
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (task.id == PaperPracticeTaskId.READ_CANDLESTICK) {
                            if (isHindi) "पूरा करें" else "Verify Candlestick"
                        } else if (isHindi) {
                            "डेमो में आज़माएं"
                        } else {
                            "Try in Demo"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
                if (task.id == PaperPracticeTaskId.REVIEW_LOSS || task.id == PaperPracticeTaskId.UNDERSTAND_FEES) {
                    OutlinedButton(
                        onClick = onMarkComplete,
                        border = BorderStroke(1.dp, palette.subtleBorder),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isHindi) "पूर्ण चिह्नित करें" else "Mark Reviewed",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonAccordionCard(
    lesson: PaperLesson,
    isHindi: Boolean,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onCompleteLesson: () -> Unit
) {
    val palette = LocalOmniMarketPalette.current
    var selectedAnswer by remember(lesson.id) { mutableIntStateOf(-1) }
    var submittedQuiz by remember(lesson.id) { mutableStateOf(lesson.isCompleted) }

    GlassCard(
        modifier = Modifier.testTag("lesson_card_${lesson.id}"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = if (lesson.isCompleted) "Lesson completed" else "Lesson pending",
                    tint = if (lesson.isCompleted) palette.positive else palette.secondaryText.copy(alpha = 0.45f),
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = if (isHindi) lesson.titleHi else lesson.titleEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = palette.primaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse lesson" else "Expand lesson",
                tint = palette.secondaryText
            )
        }

        if (expanded) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (isHindi) lesson.summaryHi else lesson.summaryEn,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primaryText
            )
            Spacer(modifier = Modifier.height(8.dp))
            val points = if (isHindi) lesson.keyTakeawaysHi else lesson.keyTakeawaysEn
            points.forEach { bullet ->
                Row(
                    modifier = Modifier.padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("•", color = palette.primaryAccent, fontWeight = FontWeight.Bold)
                    Text(
                        text = bullet,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.secondaryText
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.glassSurfaceElevated)
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isHindi) "क्विक चेक (Quick Quiz)" else "Quick Check",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.violetAccent
                    )
                    Text(
                        text = if (isHindi) lesson.quiz.questionHi else lesson.quiz.questionEn,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.primaryText
                    )
                    val options = if (isHindi) lesson.quiz.optionsHi else lesson.quiz.optionsEn
                    options.forEachIndexed { idx, opt ->
                        val isPicked = selectedAnswer == idx
                        val isCorrect = idx == lesson.quiz.correctOptionIndex
                        val borderColor = when {
                            submittedQuiz && isCorrect -> palette.positive
                            submittedQuiz && isPicked && !isCorrect -> palette.negative
                            isPicked -> palette.violetAccent
                            else -> palette.subtleBorder
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedAnswer = idx
                                    submittedQuiz = true
                                    if (idx == lesson.quiz.correctOptionIndex) {
                                        onCompleteLesson()
                                    }
                                },
                            color = borderColor.copy(alpha = if (isPicked || (submittedQuiz && isCorrect)) 0.14f else 0.04f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Text(
                                text = opt,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.primaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }

                    if (submittedQuiz) {
                        val correct = selectedAnswer == lesson.quiz.correctOptionIndex || lesson.isCompleted
                        Text(
                            text = if (isHindi) lesson.quiz.explanationHi else lesson.quiz.explanationEn,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (correct) palette.positive else palette.warning
                        )
                    }
                }
            }
        }
    }
}
