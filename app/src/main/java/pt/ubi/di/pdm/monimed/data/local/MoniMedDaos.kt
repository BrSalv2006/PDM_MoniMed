package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UtenteDao {
    @Query("SELECT * FROM utentes LIMIT 1")
    fun observarUtenteAtual(): Flow<UtenteEntity?>

    @Upsert
    suspend fun guardar(utente: UtenteEntity)
}

@Dao
interface MedicamentoDao {
    @Query("SELECT * FROM medicamentos WHERE utente_id = :utenteId ORDER BY nome ASC")
    fun observarPorUtente(utenteId: String): Flow<List<MedicamentoEntity>>

    @Upsert
    suspend fun guardar(medicamento: MedicamentoEntity)

    @Query("DELETE FROM medicamentos WHERE id = :id")
    suspend fun apagar(id: String)
}

@Dao
interface ConsultaDao {
    @Query("SELECT * FROM consultas WHERE utente_id = :utenteId ORDER BY data ASC, hora ASC")
    fun observarPorUtente(utenteId: String): Flow<List<ConsultaEntity>>

    @Upsert
    suspend fun guardar(consulta: ConsultaEntity)

    @Query("DELETE FROM consultas WHERE id = :id")
    suspend fun apagar(id: String)
}

@Dao
interface RegistoTensaoDao {
    @Query("SELECT * FROM registos_tensao WHERE utente_id = :utenteId ORDER BY registado_em DESC")
    fun observarPorUtente(utenteId: String): Flow<List<RegistoTensaoEntity>>

    @Upsert
    suspend fun guardar(registo: RegistoTensaoEntity)
}

@Dao
interface AlertaDao {
    @Query("SELECT * FROM alertas WHERE utente_id = :utenteId ORDER BY criado_em DESC")
    fun observarPorUtente(utenteId: String): Flow<List<AlertaEntity>>

    @Upsert
    suspend fun guardar(alerta: AlertaEntity)

    @Query("DELETE FROM alertas WHERE id = :id")
    suspend fun apagar(id: String)
}
