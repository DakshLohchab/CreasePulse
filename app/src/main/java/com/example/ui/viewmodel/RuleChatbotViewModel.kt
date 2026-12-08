package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.CricketRuleBookRepository
import com.example.domain.CricketRuleEntry
import com.example.domain.RuleCode
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

data class RuleChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val citedRules: List<CricketRuleEntry> = emptyList(),
    val isStreaming: Boolean = false,
    val errorText: String? = null
)

class RuleChatbotViewModel : ViewModel() {

    private val umpireModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are an authoritative, friendly International Cricket Umpire & Scorer Assistant embedded inside a cricket scoring app.
                    Users ask whether a cricket rule exists ("is there this kind of rule or not?"), how an unusual dismissal/extra works under MCC Laws of Cricket, ICC T20 Playing Conditions, or Gully/Turf variations, and how to score it.
                    Always structure every answer concisely and clearly:
                    1. **Rule Status:** Explicitly state **YES — Exists (Official MCC / ICC Rule)**, **PARTIAL — Format / Gully Variation**, or **NO — Myth / Not an Official Rule**.
                    2. **Law / Clause Citation:** Name the exact MCC Law number or ICC T20 Playing Condition clause provided in the Rule Book context (or standard MCC Laws).
                    3. **Explanation & Practical Example:** Plain-English explanation usable by a beginner scorer on the ground.
                    4. **Gully vs Official Difference:** Note any common street/turf variation if applicable.
                    Be concise, accurate, and grounded in the official Rule Book excerpts provided with the user's question.
                    """.trimIndent()
                )
            }
        )
    }

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(RuleCode.ALL)
    val selectedFilter: StateFlow<RuleCode> = _selectedFilter.asStateFlow()

    private val _filteredRules = MutableStateFlow(CricketRuleBookRepository.allRules)
    val filteredRules: StateFlow<List<CricketRuleEntry>> = _filteredRules.asStateFlow()

    private val _messages = MutableStateFlow<List<RuleChatMessage>>(
        listOf(
            RuleChatMessage(
                id = "welcome",
                isUser = false,
                text = "Ask me any cricket rule question — like \"Can a batter be out Stumped off a Wide?\" or \"Is there a 5 Penalty Runs rule?\" — and I'll check the official MCC Laws, ICC T20 rules, and Gully variations."
            )
        )
    )
    val messages: StateFlow<List<RuleChatMessage>> = _messages.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        recomputeSearch()
    }

    fun updateRuleFilter(filter: RuleCode) {
        _selectedFilter.value = filter
        recomputeSearch()
    }

    private fun recomputeSearch() {
        _filteredRules.value = CricketRuleBookRepository.searchRules(
            query = _searchQuery.value,
            filter = _selectedFilter.value
        )
    }

    fun dismissError() {
        _aiError.value = null
    }

    fun askRuleQuestion(rawQuestion: String) {
        val question = rawQuestion.trim()
        if (question.isBlank() || _isGenerating.value) return

        val (matchedRules, groundedContext) = CricketRuleBookRepository.buildGroundedPromptContext(question)
        val userMsgId = "u_${System.currentTimeMillis()}"
        val botMsgId = "a_${System.currentTimeMillis() + 1}"

        _aiError.value = null
        _isGenerating.value = true
        _messages.update { current ->
            current + RuleChatMessage(
                id = userMsgId,
                isUser = true,
                text = question
            ) + RuleChatMessage(
                id = botMsgId,
                isUser = false,
                text = "Checking official rule book...",
                citedRules = matchedRules,
                isStreaming = true
            )
        }

        val groundedPrompt = """
            Relevant Rule Book Excerpts:
            $groundedContext

            Player / Scorer Question:
            "$question"

            Answer clearly whether this rule exists or not, cite the Law/Clause, and explain how to score it.
        """.trimIndent()

        viewModelScope.launch {
            val accumulated = StringBuilder()
            try {
                withTimeout(60_000L) {
                    umpireModel.generateContentStream(groundedPrompt).collect { chunk ->
                        val part = chunk.text.orEmpty()
                        accumulated.append(part)
                        updateBotMessage(
                            id = botMsgId,
                            text = accumulated.toString().ifBlank { "Thinking..." },
                            citedRules = matchedRules,
                            isStreaming = true,
                            errorText = null
                        )
                    }
                }
                val finalAnswer = accumulated.toString().trim()
                if (finalAnswer.isNotBlank()) {
                    updateBotMessage(
                        id = botMsgId,
                        text = finalAnswer,
                        citedRules = matchedRules,
                        isStreaming = false,
                        errorText = null
                    )
                } else {
                    val emptyErr = "AI returned an empty response. See cited Rule Book entries below."
                    _aiError.value = emptyErr
                    updateBotMessage(
                        id = botMsgId,
                        text = emptyErr,
                        citedRules = matchedRules,
                        isStreaming = false,
                        errorText = emptyErr
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Umpire AI generation timed out", e)
                val msg = "Umpire AI timed out after 60s. Check your network connection or read the matched Rule Book laws below."
                _aiError.value = msg
                updateBotMessage(
                    id = botMsgId,
                    text = accumulated.toString().ifBlank { msg },
                    citedRules = matchedRules,
                    isStreaming = false,
                    errorText = msg
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Umpire AI generation failed", e)
                val errDetail = e.localizedMessage ?: "Unable to reach Umpire AI right now."
                _aiError.value = errDetail
                val fallbackSummary = if (matchedRules.isNotEmpty()) {
                    "Offline / AI unavailable ($errDetail). Matched Rule Book laws are attached below."
                } else {
                    "AI Error: $errDetail"
                }
                updateBotMessage(
                    id = botMsgId,
                    text = accumulated.toString().ifBlank { fallbackSummary },
                    citedRules = matchedRules,
                    isStreaming = false,
                    errorText = errDetail
                )
            } finally {
                _isGenerating.value = false
            }
        }
    }

    private fun updateBotMessage(
        id: String,
        text: String,
        citedRules: List<CricketRuleEntry>,
        isStreaming: Boolean,
        errorText: String?
    ) {
        _messages.update { list ->
            list.map { msg ->
                if (msg.id == id) {
                    msg.copy(
                        text = text,
                        citedRules = citedRules,
                        isStreaming = isStreaming,
                        errorText = errorText
                    )
                } else msg
            }
        }
    }

    private companion object {
        const val TAG = "RuleChatbotVM"
    }
}
