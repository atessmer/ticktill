package com.atessmer.ticktill.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CountdownDao {
    @Query("SELECT * FROM countdowns ORDER BY endDateTime ASC")
    fun getAllCountdowns(): Flow<List<CountdownEntity>>

    @Query("SELECT * FROM countdowns WHERE id = :id")
    suspend fun getCountdownById(id: Long): CountdownEntity?

    @Upsert
    suspend fun upsertCountdown(countdown: CountdownEntity): Long

    @Delete
    suspend fun deleteCountdown(countdown: CountdownEntity)
}
