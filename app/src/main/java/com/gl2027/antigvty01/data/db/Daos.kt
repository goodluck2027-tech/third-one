package com.gl2027.antigvty01.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.gl2027.antigvty01.data.model.BondDueEntity
import com.gl2027.antigvty01.data.model.DocumentRecordEntity
import com.gl2027.antigvty01.data.model.LedgerEntryEntity
import com.gl2027.antigvty01.data.model.ServiceRateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BondDueDao {
    @Query("SELECT * FROM bond_dues ORDER BY CASE WHEN status = 'PAID' THEN 1 ELSE 0 END, dueAt ASC")
    fun observeAll(): Flow<List<BondDueEntity>>

    @Query("SELECT * FROM bond_dues WHERE status != 'PAID' ORDER BY dueAt ASC")
    fun observePending(): Flow<List<BondDueEntity>>

    @Query("SELECT * FROM bond_dues WHERE status != 'PAID' ORDER BY dueAt ASC")
    suspend fun getPendingNow(): List<BondDueEntity>

    @Query("SELECT * FROM bond_dues WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BondDueEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BondDueEntity): Long

    @Update
    suspend fun update(entity: BondDueEntity)

    @Delete
    suspend fun delete(entity: BondDueEntity)
}

@Dao
interface LedgerDao {
    @Query("SELECT * FROM ledger_entries ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE timestamp >= :startMs AND timestamp <= :endMs ORDER BY timestamp DESC")
    fun observeInRange(startMs: Long, endMs: Long): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE linkedDueId = :dueId LIMIT 1")
    suspend fun getByLinkedDueId(dueId: Long): LedgerEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LedgerEntryEntity): Long

    @Update
    suspend fun update(entity: LedgerEntryEntity)

    @Delete
    suspend fun delete(entity: LedgerEntryEntity)
}

@Dao
interface ServiceRateDao {
    @Query("SELECT * FROM service_rates ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<ServiceRateEntity>>

    @Query("SELECT COUNT(*) FROM service_rates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ServiceRateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ServiceRateEntity): Long

    @Update
    suspend fun update(item: ServiceRateEntity)

    @Delete
    suspend fun delete(item: ServiceRateEntity)
}

@Dao
interface DocumentRecordDao {
    @Query("SELECT * FROM document_records ORDER BY createdAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<DocumentRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: DocumentRecordEntity): Long

    @Delete
    suspend fun delete(record: DocumentRecordEntity)
}
