package com.example

import android.app.Application
import com.example.data.AppDatabase
import com.example.data.DeckRepository

class FillBlankApplication : Application() {
    val database by lazy { AppDatabase.getDatabase(this) }
    val repository by lazy { DeckRepository(database.deckDao()) }
}
