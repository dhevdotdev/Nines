package dev.dhev.nines.data.local

import androidx.room.withTransaction

/** Runs a read and the write that depends on it as one step, so nothing else can write in between. */
interface Transactions {
    suspend fun <T> run(block: suspend () -> T): T
}

class RoomTransactions(private val database: NinesDatabase) : Transactions {
    override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
}
