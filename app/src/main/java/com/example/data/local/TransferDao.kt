package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.TransferDirection
import com.example.data.model.TransferItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfer_history ORDER BY timestamp DESC")
    fun getAllTransfers(): Flow<List<TransferItemEntity>>

    @Query("SELECT * FROM transfer_history WHERE direction = :direction ORDER BY timestamp DESC")
    fun getTransfersByDirection(direction: TransferDirection): Flow<List<TransferItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(transfer: TransferItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfers(transfers: List<TransferItemEntity>)

    @Query("DELETE FROM transfer_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transfer_history")
    suspend fun clearAll()

    @Query("SELECT SUM(fileSize) FROM transfer_history WHERE direction = 'SENT' AND status = 'COMPLETED'")
    fun getTotalSentBytes(): Flow<Long?>

    @Query("SELECT SUM(fileSize) FROM transfer_history WHERE direction = 'RECEIVED' AND status = 'COMPLETED'")
    fun getTotalReceivedBytes(): Flow<Long?>
}
