package com.spendwise.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Index

@Entity(tableName = "transactions", indices = [Index(value = ["fingerprint"], unique = true)])
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val currency: String = "INR",
    val direction: String, // INCOMING or OUTGOING
    val party: String,
    val category: String,
    val paymentMethod: String,
    val status: String = "SUCCESS", // SUCCESS, PENDING, FAILED, REVERSED
    val note: String = "",
    val occurredAt: Long = System.currentTimeMillis(),
    val source: String = "MANUAL",
    val fingerprint: String? = null
)
