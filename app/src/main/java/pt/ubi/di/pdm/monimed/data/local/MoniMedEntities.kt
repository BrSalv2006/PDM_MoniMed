package pt.ubi.di.pdm.monimed.data.local

import androidx.room3.ColumnInfo
import androidx.room3.ColumnTypeConverter
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlinx.serialization.json.Json

class MoniMedConverters {
    @ColumnTypeConverter
    fun fromStringList(list: List<String>): String = Json.encodeToString(list)

    @ColumnTypeConverter
    fun toStringList(json: String): List<String> =
        if (json.isBlank()) emptyList() else Json.decodeFromString(json)
}

@Entity(tableName = "perfis_utilizador")
data class PerfilUtilizadorEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "tipo_perfil") val tipoPerfil: String,
    val nome: String,
    val telefone: String,
    @ColumnInfo(name = "telefone_sos") val telefoneSos: String? = null,
    @ColumnInfo(name = "codigo_cuidador") val codigoCuidador: String? = null,
    @ColumnInfo(name = "detecao_quedas_ativa") val detecaoQuedasAtiva: Boolean = true,
    @ColumnInfo(name = "criado_em") val criadoEm: String = ""
)

@Entity(tableName = "utentes")
data class UtenteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "cuidador_id") val cuidadorId: String,
    @ColumnInfo(name = "utente_auth_id") val utenteAuthId: String? = null,
    @ColumnInfo(name = "codigo_utente") val codigoUtente: String? = null,
    val nome: String,
    val idade: Int = 0,
    val morada: String = "",
    val telefone: String = "",
    @ColumnInfo(name = "foto_uri") val fotoUri: String? = null,
    @ColumnInfo(name = "criado_em") val criadoEm: String = ""
)

@Entity(tableName = "medicamentos")
data class MedicamentoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "utente_id") val utenteId: String,
    val nome: String,
    val dose: String,
    val horarios: List<String> = emptyList(),
    @ColumnInfo(name = "stock_atual") val stockAtual: Int = 0,
    @ColumnInfo(name = "stock_minimo") val stockMinimo: Int = 0,
    @ColumnInfo(name = "foto_uri") val fotoUri: String? = null,
    @ColumnInfo(name = "tomado_hoje") val tomadoHoje: Boolean = false
)

@Entity(tableName = "consultas")
data class ConsultaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "utente_id") val utenteId: String,
    val especialidade: String,
    val data: String,
    @ColumnInfo(name = "data_curta") val dataCurta: String,
    val hora: String,
    val local: String,
    @ColumnInfo(name = "is_proxima") val isProxima: Boolean = true
)

@Entity(tableName = "registos_tensao")
data class RegistoTensaoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "utente_id") val utenteId: String,
    @ColumnInfo(name = "data_hora") val dataHora: String,
    val maxima: Int,
    val minima: Int,
    @ColumnInfo(name = "registado_em") val registadoEm: String
)

@Entity(tableName = "alertas")
data class AlertaEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "utente_id") val utenteId: String,
    val tipo: String,
    val titulo: String,
    val descricao: String,
    val hora: String,
    @ColumnInfo(name = "criado_em") val criadoEm: String
)
