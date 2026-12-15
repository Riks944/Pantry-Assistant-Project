package com.example.pantryassistant.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NearbyStoreDao {
    @Query("SELECT * FROM nearby_stores ORDER BY isSponsored DESC, distanceMeters")
    fun observeAll(): Flow<List<NearbyStore>>

    @Query("SELECT * FROM nearby_stores")
    suspend fun getAll(): List<NearbyStore>

    @Query("SELECT * FROM nearby_stores WHERE id = :id")
    suspend fun getById(id: Long): NearbyStore?

    @Insert
    suspend fun insertAll(stores: List<NearbyStore>)

    @Query("DELETE FROM nearby_stores")
    suspend fun deleteAll()

    @Query("UPDATE nearby_stores SET lastNotifiedAt = :time WHERE id = :id")
    suspend fun setLastNotified(id: Long, time: Long)
}
