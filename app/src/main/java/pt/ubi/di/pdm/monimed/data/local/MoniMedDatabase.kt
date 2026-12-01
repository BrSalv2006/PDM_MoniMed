package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.ColumnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase

@Database(
    entities = [
        PerfilUtilizadorEntity::class,
        UtenteEntity::class,
        MedicamentoEntity::class,
        ConsultaEntity::class,
        RegistoTensaoEntity::class,
        AlertaEntity::class,
    ],
    version = 1,
    exportSchema = false
)
@ColumnTypeConverters(MoniMedConverters::class)
abstract class MoniMedDatabase : RoomDatabase() {
    abstract fun perfilUtilizadorDao(): PerfilUtilizadorDao
    abstract fun utenteDao(): UtenteDao
    abstract fun medicamentoDao(): MedicamentoDao
    abstract fun consultaDao(): ConsultaDao
    abstract fun registoTensaoDao(): RegistoTensaoDao
    abstract fun alertaDao(): AlertaDao
}
