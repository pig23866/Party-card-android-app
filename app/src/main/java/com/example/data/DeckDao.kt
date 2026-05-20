package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DeckDao {
    @Query("SELECT * FROM decks ORDER BY createdAt DESC")
    fun getAllDecks(): Flow<List<Deck>>

    @Query("SELECT * FROM decks WHERE id = :id")
    fun getDeckById(id: Int): Flow<Deck?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: Deck): Long

    @Update
    suspend fun updateDeck(deck: Deck)

    @Query("DELETE FROM decks WHERE id = :id")
    suspend fun deleteDeckById(id: Int)

    @Query("DELETE FROM decks")
    suspend fun clearDecks()

    // Answer Card queries
    @Query("SELECT * FROM answer_cards WHERE deckId = :deckId ORDER BY createdAt DESC")
    fun getAnswersForDeck(deckId: Int): Flow<List<AnswerCard>>

    @Query("SELECT * FROM answer_cards WHERE deckId = :deckId AND text LIKE '%' || :query || '%' ORDER BY createdAt DESC")
    fun searchAnswers(deckId: Int, query: String): Flow<List<AnswerCard>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAnswer(answer: AnswerCard)

    @Update
    suspend fun updateAnswer(answer: AnswerCard)

    @Query("DELETE FROM answer_cards WHERE id = :id")
    suspend fun deleteAnswerById(id: Int)

    @Query("DELETE FROM answer_cards WHERE id IN (:ids)")
    suspend fun deleteAnswersByIds(ids: List<Int>)

    @Query("DELETE FROM answer_cards WHERE deckId = :deckId")
    suspend fun clearAnswersForDeck(deckId: Int)

    // Question Card queries
    @Query("SELECT * FROM question_cards WHERE deckId = :deckId ORDER BY createdAt DESC")
    fun getQuestionsForDeck(deckId: Int): Flow<List<QuestionCard>>

    @Query("SELECT * FROM question_cards WHERE deckId = :deckId  AND (segmentA LIKE '%' || :query || '%' OR segmentB LIKE '%' || :query || '%' OR segmentC LIKE '%' || :query || '%') ORDER BY createdAt DESC")
    fun searchQuestions(deckId: Int, query: String): Flow<List<QuestionCard>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestion(question: QuestionCard)

    @Update
    suspend fun updateQuestion(question: QuestionCard)

    @Query("DELETE FROM question_cards WHERE id = :id")
    suspend fun deleteQuestionById(id: Int)

    @Query("DELETE FROM question_cards WHERE id IN (:ids)")
    suspend fun deleteQuestionsByIds(ids: List<Int>)

    @Query("DELETE FROM question_cards WHERE deckId = :deckId")
    suspend fun clearQuestionsForDeck(deckId: Int)

    @Query("SELECT COUNT(*) FROM answer_cards")
    fun getTotalAnswerCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM question_cards")
    fun getTotalQuestionCount(): Flow<Int>
}
