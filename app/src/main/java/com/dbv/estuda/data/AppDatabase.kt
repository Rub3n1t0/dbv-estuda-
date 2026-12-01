package com.dbv.estuda.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Usuario::class, Especialidade::class, Pergunta::class,
        Prova::class, ProvaPergunta::class, Tentativa::class, Resposta::class,
        Versiculo::class,
    ],
    version = 2,
    exportSchema = false,
)
@TypeConverters(Conversores::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun usuarios(): UsuarioDao
    abstract fun conteudo(): ConteudoDao
    abstract fun provas(): ProvaDao
    abstract fun desempenho(): DesempenhoDao
    abstract fun versiculos(): VersiculoDao

    companion object {
        @Volatile private var instancia: AppDatabase? = null

        /**
         * v1 → v2: cria a tabela do cache do versículo.
         * Sem a migração o Room não abre o banco de quem já tinha o app instalado
         * (e fallbackToDestructiveMigration apagaria notas e provas, por isso não foi usado).
         * O SQL é o mesmo que o Room geraria para a entidade Versiculo.
         */
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `versiculo` (" +
                        "`id` INTEGER NOT NULL, `referencia` TEXT NOT NULL, `texto` TEXT NOT NULL, " +
                        "`traducao` TEXT NOT NULL, `buscadoEm` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        fun obter(context: Context): AppDatabase =
            instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "dbv_estuda.db")
                    .addMigrations(MIGRACAO_1_2)
                    .build()
                    .also { instancia = it }
            }
    }
}
