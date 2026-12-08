package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.CricketRuleEntry
import com.example.domain.RuleCode
import com.example.ui.theme.LocalCricketColors
import com.example.ui.viewmodel.RuleChatbotViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RuleBookAndChatDialog(
    initialTab: Int = 0,
    viewModel: RuleChatbotViewModel = viewModel(),
    onDismiss: () -> Unit
) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val filteredRules by viewModel.filteredRules.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var draftQuestion by remember { mutableStateOf("") }
    var expandedRuleId by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .testTag("rule_book_chat_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (activeTab == 0) Icons.Filled.MenuBook else Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Cricket Rule Book & Umpire AI",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "MCC Laws • ICC T20 • Gully & Turf Rules",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_rulebook_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Rule Book")
                    }
                }

                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Rule Book (${filteredRules.size})") },
                        modifier = Modifier.testTag("rulebook_search_tab")
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Ask Umpire AI") },
                        modifier = Modifier.testTag("umpire_ai_tab")
                    )
                }

                if (activeTab == 0) {
                    // Rule Book & Instant Search Tab
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            label = { Text("Search any rule (e.g. Wide, Mankad, DLS, Hit Twice)") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rulebook_search_input")
                        )

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RuleCode.entries.forEach { code ->
                                FilterChip(
                                    selected = selectedFilter == code,
                                    onClick = { viewModel.updateRuleFilter(code) },
                                    label = { Text(code.label) }
                                )
                            }
                        }

                        if (filteredRules.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No exact card matched \"$searchQuery\".",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Ask Umpire AI directly to check if this rule exists under MCC Laws or ICC T20 Playing Conditions!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        val q = "Does cricket have a rule for: $searchQuery?"
                                        activeTab = 1
                                        viewModel.askRuleQuestion(q)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Ask Umpire AI About \"$searchQuery\"")
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(filteredRules, key = { it.id }) { rule ->
                                    RuleBookEntryCard(
                                        rule = rule,
                                        expanded = expandedRuleId == rule.id,
                                        onToggleExpand = {
                                            expandedRuleId = if (expandedRuleId == rule.id) null else rule.id
                                        },
                                        onAskAiAboutRule = {
                                            activeTab = 1
                                            viewModel.askRuleQuestion(
                                                "Explain ${rule.title} (${rule.lawNumber}) with edge cases and tell me when it does or does not apply."
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Ask Umpire AI Tab (Firebase AI Logic + Grounded Rule Book Citations)
                    val listState = rememberLazyListState()
                    LaunchedEffect(messages.size, messages.lastOrNull()?.text) {
                        if (messages.isNotEmpty()) {
                            listState.animateScrollToItem(messages.lastIndex)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Quick Question Starter Chips
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "Can batter be stumped off a wide?",
                                "Ball hits helmet behind keeper?",
                                "Crossed while caught — who faces?",
                                "Is Retired Hurt out?"
                            ).forEach { prompt ->
                                FilterChip(
                                    selected = false,
                                    enabled = !isGenerating,
                                    onClick = { viewModel.askRuleQuestion(prompt) },
                                    label = { Text(prompt, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }

                        if (aiError != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                                    .border(1.dp, MaterialTheme.colorScheme.error, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = aiError ?: "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = viewModel::dismissError,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(messages, key = { it.id }) { msg ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (msg.isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                            else MaterialTheme.colorScheme.surfaceVariant
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else LocalCricketColors.current.cardBorder,
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = if (msg.isUser) "YOU" else "UMPIRE AI • RULE BOOK",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (msg.isStreaming) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (msg.citedRules.isNotEmpty()) {
                                        Text(
                                            text = "CITED RULE BOOK SECTIONS:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LocalCricketColors.current.boundaryFour,
                                            fontWeight = FontWeight.Bold
                                        )
                                        msg.citedRules.forEach { cited ->
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.surface)
                                                    .padding(8.dp)
                                            ) {
                                                Text(
                                                    text = "${cited.lawNumber} • ${cited.title}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = cited.quickVerdict,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = draftQuestion,
                                onValueChange = { draftQuestion = it },
                                label = { Text("Ask if a rule exists or how to score it...") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("umpire_ai_input")
                            )
                            Button(
                                onClick = {
                                    val q = draftQuestion.trim()
                                    if (q.isNotBlank()) {
                                        draftQuestion = ""
                                        viewModel.askRuleQuestion(q)
                                    }
                                },
                                enabled = draftQuestion.isNotBlank() && !isGenerating,
                                modifier = Modifier
                                    .height(52.dp)
                                    .testTag("umpire_ai_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send rule question")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleBookEntryCard(
    rule: CricketRuleEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onAskAiAboutRule: () -> Unit
) {
    val cricketColors = LocalCricketColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, cricketColors.cardBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleExpand)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "${rule.code.label} • ${rule.lawNumber}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(
                text = if (expanded) "Hide Details" else "Read Rule",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = rule.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = rule.quickVerdict,
            style = MaterialTheme.typography.labelMedium,
            color = cricketColors.maximumSix,
            fontWeight = FontWeight.SemiBold
        )
        if (expanded) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = rule.officialSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Example: ${rule.exampleScenario}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Gully / Turf Note: ${rule.gullyDifference}",
                style = MaterialTheme.typography.labelMedium,
                color = cricketColors.boundaryFour
            )
            OutlinedButton(
                onClick = onAskAiAboutRule,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ask Umpire AI About Edge Cases")
            }
        }
    }
}
