package com.example.data.local

import com.example.data.model.TransferDirection
import com.example.data.model.TransferItemEntity
import kotlinx.coroutines.flow.Flow

class TransferRepository(private val transferDao: TransferDao) {
    val allTransfers: Flow<List<TransferItemEntity>> = transferDao.getAllTransfers()
    val totalSentBytes: Flow<Long?> = transferDao.getTotalSentBytes()
    val totalReceivedBytes: Flow<Long?> = transferDao.getTotalReceivedBytes()

    fun getTransfersByDirection(direction: TransferDirection): Flow<List<TransferItemEntity>> {
        return transferDao.getTransfersByDirection(direction)
    }

    suspend fun insertTransfer(transfer: TransferItemEntity): Long {
        return transferDao.insertTransfer(transfer)
    }

    suspend fun deleteById(id: Long) {
        transferDao.deleteById(id)
    }

    suspend fun clearHistory() {
        transferDao.clearAll()
    }
}
