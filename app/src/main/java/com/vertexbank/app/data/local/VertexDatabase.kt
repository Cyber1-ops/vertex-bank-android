package com.vertexbank.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.vertexbank.app.data.local.dao.AccountDao
import com.vertexbank.app.data.local.dao.BeneficiaryDao
import com.vertexbank.app.data.local.dao.CardDao
import com.vertexbank.app.data.local.dao.TransactionDao
import com.vertexbank.app.data.local.dao.UserDao
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.local.entity.CardApplicationEntity
import com.vertexbank.app.data.local.entity.CardEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.data.local.entity.UserEntity

@Database(
    entities = [
        UserEntity::class,
        AccountEntity::class,
        TransactionEntity::class,
        BeneficiaryEntity::class,
        CardEntity::class,
        CardApplicationEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class VertexDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun beneficiaryDao(): BeneficiaryDao
    abstract fun cardDao(): CardDao

    companion object {
        /** Offline mode keeps its own database file so it never mixes with cached server data. */
        const val OFFLINE_DB = "vertex_offline.db"
        const val SERVER_DB = "vertex_server.db"

        fun build(context: Context, name: String): VertexDatabase =
            Room.databaseBuilder(context.applicationContext, VertexDatabase::class.java, name)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
