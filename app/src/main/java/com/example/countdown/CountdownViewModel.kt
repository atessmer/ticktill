package com.example.countdown.ui

import android.app.Application
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.countdown.data.AppDatabase
import com.example.countdown.data.CountdownEntity
import com.example.countdown.widget.CountdownWidget
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class CountdownViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDatabase.getInstance(app).countdownDao()

    val countdowns: StateFlow<List<CountdownEntity>> = dao.getAllCountdowns()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Emits current time every second for live UI updates
    val currentTime: StateFlow<LocalDateTime> = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(1000L)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDateTime.now())

    fun saveCountdown(entity: CountdownEntity) {
        viewModelScope.launch {
            dao.upsertCountdown(entity)
            CountdownWidget().updateAll(getApplication())
        }
    }

    fun duplicateCountdown(entity: CountdownEntity) {
        viewModelScope.launch {
            dao.upsertCountdown(entity.copy(id = 0, name = "${entity.name} (Copy)"))
            CountdownWidget().updateAll(getApplication())
        }
    }

    fun deleteCountdown(entity: CountdownEntity) {
        viewModelScope.launch {
            dao.deleteCountdown(entity)
            CountdownWidget().updateAll(getApplication())
        }
    }
}
