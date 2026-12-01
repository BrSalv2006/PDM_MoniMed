package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PerfilUtilizadorDao {
    @Query("SELECT * FROM perfis_utilizador LIMIT 1")
    fun observarPerfilAtual(): Flow<PerfilUtilizadorEntity?>

    @Upsert
    suspend fun guardar(perfil: PerfilUtilizadorEntity)
}

@Dao
interface UtenteDao {
    @Query("SELECT * FROM utentes ORDER BY criado_em ASC, nome ASC")
    fun observarTodos(): Flow<List<UtenteEntity>>

    @Upsert
    suspend fun guardar(utente: UtenteEntity)

    @Query("DELETE FROM utentes WHERE id = :id")
    suspend fun apagar(id: String)
}

@Dao
interface MedicamentoDao {
    @Query("SELECT * FROM medicamentos ORDER BY nome ASC")
    fun observarTodos(): Flow<List<MedicamentoEntity>>

    @Upsert
    suspend fun guardar(medicamento: MedicamentoEntity)

    @Query("DELETE FROM medicamentos WHERE id = :id")
    suspend fun apagar(id: String)
}

@Dao
interface ConsultaDao {
    @Query("SELECT * FROM consultas ORDER BY data ASC, hora ASC")
    fun observarTodas(): Flow<List<ConsultaEntity>>

    @Upsert
    suspend fun guardar(consulta: ConsultaEntity)

    @Query("DELETE FROM consultas WHERE id = :id")
    suspend fun apagar(id: String)
}

@Dao
interface RegistoTensaoDao {
    @Query("SELECT * FROM registos_tensao ORDER BY registado_em DESC")
    fun observarTodos(): Flow<List<RegistoTensaoEntity>>

    @Upsert
    suspend fun guardar(registo: RegistoTensaoEntity)
}

@Dao
interface AlertaDao {
    @Query("SELECT * FROM alertas ORDER BY criado_em DESC")
    fun observarTodos(): Flow<List<AlertaEntity>>

    @Upsert
    suspend fun guardar(alerta: AlertaEntity)

    @Query("DELETE FROM alertas WHERE id = :id")
    suspend fun apagar(id: String)
}
