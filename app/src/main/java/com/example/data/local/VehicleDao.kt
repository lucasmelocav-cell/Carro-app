package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicle_snapshots ORDER BY timestampMs DESC, id DESC")
    fun observeSnapshots(): Flow<List<VehicleSnapshotEntity>>

    @Query("SELECT COUNT(*) FROM vehicle_snapshots")
    suspend fun countSnapshots(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: VehicleSnapshotEntity): Long

    @Query("DELETE FROM vehicle_snapshots WHERE id = :id")
    suspend fun deleteSnapshot(id: Long)

    @Query("SELECT * FROM charge_sessions ORDER BY timestampMs DESC, id DESC")
    fun observeCharges(): Flow<List<ChargeSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCharge(charge: ChargeSessionEntity): Long

    @Query("DELETE FROM charge_sessions WHERE id = :id")
    suspend fun deleteCharge(id: Long)

    @Query("SELECT * FROM fuel_logs ORDER BY timestampMs DESC, id DESC")
    fun observeFuelLogs(): Flow<List<FuelLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelLog(fuelLog: FuelLogEntity): Long

    @Query("DELETE FROM fuel_logs WHERE id = :id")
    suspend fun deleteFuelLog(id: Long)

    @Query("DELETE FROM vehicle_snapshots")
    suspend fun clearSnapshots()

    @Query("DELETE FROM charge_sessions")
    suspend fun clearCharges()

    @Query("DELETE FROM fuel_logs")
    suspend fun clearFuelLogs()
}
