package com.example.data

import kotlinx.coroutines.flow.Flow

class DeckRepository(private val deckDao: DeckDao) {
    val allDecks: Flow<List<Deck>> = deckDao.getAllDecks()
    val totalAnswers: Flow<Int> = deckDao.getTotalAnswerCount()
    val totalQuestions: Flow<Int> = deckDao.getTotalQuestionCount()

    fun getDeckById(deckId: Int) = deckDao.getDeckById(deckId)
    
    suspend fun insertDeck(deck: Deck): Long = deckDao.insertDeck(deck)
    suspend fun updateDeck(deck: Deck) = deckDao.updateDeck(deck)
    suspend fun deleteDeckById(id: Int) = deckDao.deleteDeckById(id)
    suspend fun clearDecks() = deckDao.clearDecks()

    fun getAnswersForDeck(deckId: Int) = deckDao.getAnswersForDeck(deckId)
    fun searchAnswers(deckId: Int, query: String) = deckDao.searchAnswers(deckId, query)
    suspend fun insertAnswer(answer: AnswerCard) = deckDao.insertAnswer(answer)
    suspend fun updateAnswer(answer: AnswerCard) = deckDao.updateAnswer(answer)
    suspend fun deleteAnswerById(id: Int) = deckDao.deleteAnswerById(id)
    suspend fun deleteAnswersByIds(ids: List<Int>) = deckDao.deleteAnswersByIds(ids)
    suspend fun clearAnswersForDeck(deckId: Int) = deckDao.clearAnswersForDeck(deckId)

    fun getQuestionsForDeck(deckId: Int) = deckDao.getQuestionsForDeck(deckId)
    fun searchQuestions(deckId: Int, query: String) = deckDao.searchQuestions(deckId, query)
    suspend fun insertQuestion(question: QuestionCard) = deckDao.insertQuestion(question)
    suspend fun updateQuestion(question: QuestionCard) = deckDao.updateQuestion(question)
    suspend fun deleteQuestionById(id: Int) = deckDao.deleteQuestionById(id)
    suspend fun deleteQuestionsByIds(ids: List<Int>) = deckDao.deleteQuestionsByIds(ids)
    suspend fun clearQuestionsForDeck(deckId: Int) = deckDao.clearQuestionsForDeck(deckId)
}
