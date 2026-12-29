package com.spendwise.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<Transaction>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: Transaction): Long

    @Query("SELECT EXISTS(SELECT 1 FROM transactions WHERE fingerprint = :fingerprint)")
    suspend fun fingerprintExists(fingerprint: String): Boolean

    @Query("UPDATE transactions SET status = :status WHERE id = :id AND status = 'AWAITING_CONFIRMATION'")
    suspend fun setStatus(id: Long, status: String): Int

    @Query("SELECT * FROM transactions WHERE occurredAt BETWEEN :from AND :to ORDER BY occurredAt DESC")
    suspend fun between(from: Long, to: Long): List<Transaction>
}
