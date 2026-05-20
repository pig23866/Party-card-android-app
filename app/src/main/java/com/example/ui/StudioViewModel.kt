package com.example.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AnswerCard
import com.example.data.Deck
import com.example.data.DeckRepository
import com.example.data.QuestionCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class StudioViewModel(
    private val repository: DeckRepository
) : ViewModel() {

    // --- HOME STATE ---
    val allDecks: StateFlow<List<Deck>> = repository.allDecks.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val totalAnswers: StateFlow<Int> = repository.totalAnswers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val totalQuestions: StateFlow<Int> = repository.totalQuestions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    // Simulating quota based on total cards vs 5000 limit
    val storageQuotaProgress = combine(totalAnswers, totalQuestions) { a, q ->
        val total = a + q
        (total.toFloat() / 5000f).coerceIn(0f, 1f)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0f)

    // --- DECK MANAGEMENT ---
    fun createDeck(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.insertDeck(Deck(name = name))
        }
    }

    fun renameDeck(id: Int, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val deck = repository.getDeckById(id)
            // Need a one-shot query, but we returned Flow. Let's just update using existing data if possible, 
            // or create a one-shot query. Actually, we can just instantiate it since we only update name.
            repository.updateDeck(Deck(id = id, name = newName))
        }
    }

    fun deleteDeck(id: Int) {
        viewModelScope.launch {
            repository.deleteDeckById(id)
            if (_activeDeckId.value == id) _activeDeckId.value = -1
        }
    }

    fun clearAllDecks() {
        viewModelScope.launch {
            repository.clearDecks()
            _activeDeckId.value = -1
        }
    }

    // --- STUDIO ACTIVE DECK ---
    private val _activeDeckId = MutableStateFlow<Int>(-1)
    val activeDeckId = _activeDeckId.asStateFlow()

    fun setActiveDeck(id: Int) {
        _activeDeckId.value = id
        _searchQuery.value = ""
        exitBatchMode()
    }

    val activeDeck: StateFlow<Deck?> = _activeDeckId
        .flatMapLatest { id -> repository.getDeckById(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // --- STUDIO TABS & SEARCH ---
    var selectedTab = MutableStateFlow(0) // 0: Answers, 1: Questions
    
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    // --- LISTS ---
    val answersList: StateFlow<List<AnswerCard>> = combine(_activeDeckId, _searchQuery) { deckId, query -> Pair(deckId, query) }
        .flatMapLatest { (deckId, query) -> 
            if (query.isBlank()) repository.getAnswersForDeck(deckId) else repository.searchAnswers(deckId, query) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val questionsList: StateFlow<List<QuestionCard>> = combine(_activeDeckId, _searchQuery) { deckId, query -> Pair(deckId, query) }
        .flatMapLatest { (deckId, query) -> 
            if (query.isBlank()) repository.getQuestionsForDeck(deckId) else repository.searchQuestions(deckId, query) 
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- BATCH MODE ---
    var isBatchMode = MutableStateFlow(false)
    var selectedItems = MutableStateFlow<Set<Int>>(emptySet())

    fun toggleBatchMode() {
        isBatchMode.value = !isBatchMode.value
        selectedItems.value = emptySet()
    }

    fun exitBatchMode() {
        isBatchMode.value = false
        selectedItems.value = emptySet()
    }

    fun toggleSelection(id: Int) {
        val current = selectedItems.value.toMutableSet()
        if (current.contains(id)) current.remove(id) else current.add(id)
        selectedItems.value = current
    }

    fun selectAll() {
        if (selectedTab.value == 0) {
            selectedItems.value = answersList.value.map { it.id }.toSet()
        } else {
            selectedItems.value = questionsList.value.map { it.id }.toSet()
        }
    }

    fun deleteSelected() {
        viewModelScope.launch {
            val ids = selectedItems.value.toList()
            if (ids.isNotEmpty()) {
                if (selectedTab.value == 0) {
                    repository.deleteAnswersByIds(ids)
                } else {
                    repository.deleteQuestionsByIds(ids)
                }
            }
            exitBatchMode()
        }
    }

    fun clearCurrentDeckItems() {
        viewModelScope.launch {
            val deckId = _activeDeckId.value
            if (deckId > 0) {
                if (selectedTab.value == 0) {
                    repository.clearAnswersForDeck(deckId)
                } else {
                    repository.clearQuestionsForDeck(deckId)
                }
            }
        }
    }

    // --- IMPORT LOGIC ---
    val importReport = MutableStateFlow<String?>(null)

    fun clearImportReport() {
        importReport.value = null
    }

    fun processImport(answers: List<String>, questions: List<Triple<String, String, String>>) {
        viewModelScope.launch {
            val deckId = _activeDeckId.value
            if (deckId == -1) return@launch

            val currentAnswers = repository.getAnswersForDeck(deckId).stateIn(viewModelScope).value ?: emptyList()
            val currentQuestions = repository.getQuestionsForDeck(deckId).stateIn(viewModelScope).value ?: emptyList()

            var ansSuccess = 0
            var qSuccess = 0
            var skipped = 0

            val currentAnsTexts = currentAnswers.map { it.text }.toSet()
            val currentQsTexts = currentQuestions.map { "${it.segmentA}|${it.segmentB}|${it.segmentC}" }.toSet()

            for (ans in answers) {
                if (currentAnsTexts.contains(ans)) {
                    skipped++
                } else {
                    repository.insertAnswer(AnswerCard(deckId = deckId, text = ans))
                    ansSuccess++
                }
            }

            for (q in questions) {
                val key = "${q.first}|${q.second}|${q.third}"
                if (currentQsTexts.contains(key)) {
                    skipped++
                } else {
                    repository.insertQuestion(QuestionCard(deckId = deckId, segmentA = q.first, segmentB = q.second, segmentC = q.third))
                    qSuccess++
                }
            }

            importReport.value = "成功新增 $ansSuccess 張答案卡、$qSuccess 張題目卡。\n(因重複而跳過 $skipped 張)"
        }
    }

    // --- ADD / EDIT ---
    // Error state for UI
    val errorMessage = MutableStateFlow<String?>(null)

    fun clearError() {
        errorMessage.value = null
    }

    fun addAnswer(text: String, isWarningBypassed: Boolean = false) {
        val parsedText = text.trim()
        val plainText = parsedText.replace(Regex("<#[A-Fa-f0-9]{6}>"), "")
        if (plainText.isBlank()) {
            errorMessage.value = "答案不能為全空白！"
            return
        }
        if (!isWarningBypassed && parsedText.length > 50) {
            errorMessage.value = "WARNING_LENGTH"
            return
        }
        val currentAnswers = answersList.value
        if (currentAnswers.any { it.text == parsedText }) {
            errorMessage.value = "答案已存在，請勿重複新增！"
            return
        }
        viewModelScope.launch {
            repository.insertAnswer(AnswerCard(deckId = _activeDeckId.value, text = parsedText))
        }
    }

    fun editAnswer(card: AnswerCard, newText: String) {
        val parsedText = newText.trim()
        val plainText = parsedText.replace(Regex("<#[A-Fa-f0-9]{6}>"), "")
        if (plainText.isBlank()) {
            errorMessage.value = "答案不能為全空白！"
            return
        }
        val currentAnswers = answersList.value
        if (currentAnswers.any { it.id != card.id && it.text == parsedText }) {
            errorMessage.value = "答案已存在，請勿重複新增！"
            return
        }
        viewModelScope.launch {
            repository.updateAnswer(card.copy(text = parsedText))
        }
    }

    // Parses string like "A OO B OO C" or "A __ B __ C" into max 3 segments.
    // Must have at least 1 blank. Max 2 blanks supported by 3 segments.
    private fun parseQuestionInput(input: String): Array<String>? {
        val text = input.trim()
        // Replace __ with OO to normalize
        var normalized = text.replace("__", "OO", ignoreCase = true)
        
        // Count blanks
        var blanks = text.windowed(2, 1, false).count { it.equals("OO", ignoreCase = true) || it == "__" }
        
        if (blanks == 0) return null
        
        // Handle max 2 blanks (so 3 segments). If 3+ blanks, we'll just ignore extras or treat them as literal text.
        // For simplicity, let's just split by "OO" and take up to 3 parts.
        val parts = normalized.split(Regex("(?i)oo"))
        val maxSegments = 3
        val array = Array(maxSegments) { "" }
        
        for (i in 0 until minOf(parts.size, maxSegments)) {
            array[i] = parts[i]
        }
        
        // If there were more than 2 OO's, append the rest back to the last segment
        if (parts.size > 3) {
            array[2] += "OO" + parts.drop(3).joinToString("OO")
        }
        
        // Check if all segments are empty
        if (array.all { it.isBlank() }) {
            // E.g. "OO" -> "", "", "" is okay, represents a single blank.
        }

        return array
    }

    fun addQuestion(input: String) {
        val segments = parseQuestionInput(input)
        if (segments == null) {
            errorMessage.value = "題目必須至少包含一個空格（請寫 OO 或 __）！"
            return
        }
        
        val a = segments[0]
        val b = segments[1]
        val c = segments[2]
        
        val currentQuestions = questionsList.value
        if (currentQuestions.any { it.segmentA == a && it.segmentB == b && it.segmentC == c }) {
             errorMessage.value = "題目已存在，請勿重複新增！"
             return
        }
        
        viewModelScope.launch {
            repository.insertQuestion(QuestionCard(deckId = _activeDeckId.value, segmentA = a, segmentB = b, segmentC = c))
        }
    }

    fun editQuestion(card: QuestionCard, newInput: String) {
        val segments = parseQuestionInput(newInput)
        if (segments == null) {
             errorMessage.value = "題目必須至少包含一個空格（請寫 OO 或 __）！"
             return
        }
        val a = segments[0]
        val b = segments[1]
        val c = segments[2]
        
        val currentQuestions = questionsList.value
        if (currentQuestions.any { it.id != card.id && it.segmentA == a && it.segmentB == b && it.segmentC == c }) {
             errorMessage.value = "題目已存在，請勿重複新增！"
             return
        }
        
        viewModelScope.launch {
            repository.updateQuestion(card.copy(segmentA = a, segmentB = b, segmentC = c))
        }
    }

    fun deleteAnswer(id: Int) {
        viewModelScope.launch { repository.deleteAnswerById(id) }
    }

    fun deleteQuestion(id: Int) {
        viewModelScope.launch { repository.deleteQuestionById(id) }
    }
}

class StudioViewModelFactory(private val repository: DeckRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(StudioViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return StudioViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
