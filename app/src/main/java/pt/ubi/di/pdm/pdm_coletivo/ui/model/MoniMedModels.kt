package pt.ubi.di.pdm.pdm_coletivo.ui.model

/**
 * Modelos de UI da aplicação MoniMed desacoplados da camada de persistência (Room / Firebase),
 * alinhados com os 18 pontos de wireframes.pdf (3 perfis e suporte multi-utente no Cuidador).
 */

data class UtenteUi(
    val id: Long,
    val nome: String,
    val idade: Int,
    val morada: String,
    val telefone: String,
    val fotoUri: String? = null
)

data class MedicamentoUi(
    val id: Long,
    val utenteId: Long = 1L,
    val nome: String,
    val dose: String,
    val horarios: List<String>,
    val stockAtual: Int,
    val stockMinimo: Int,
    val fotoUri: String? = null,
    val tomadoHoje: Boolean = false
) {
    val isStockBaixo: Boolean
        get() = stockAtual <= stockMinimo

    val horariosFormatados: String
        get() = horarios.joinToString(", ")
}

data class ConsultaUi(
    val id: Long,
    val utenteId: Long = 1L,
    val especialidade: String,
    val data: String,        // Ex.: "24/11/2026"
    val dataCurta: String,   // Ex.: "24 Nov"
    val hora: String,        // Ex.: "10:30"
    val local: String,
    val isProxima: Boolean = true
)

enum class EstadoTensao(val label: String) {
    BAIXA("Baixa"),
    NORMAL("Normal"),
    ELEVADA("Elevada"),
    ALTA("Alta")
}

data class RegistoTensaoUi(
    val id: Long,
    val utenteId: Long = 1L,
    val dataHora: String,    // Ex.: "20 Nov 2026, 09:15"
    val maxima: Int,         // Sistólica (mmHg)
    val minima: Int          // Diastólica (mmHg)
) {
    val estado: EstadoTensao
        get() = when {
            maxima < 90 || minima < 60 -> EstadoTensao.BAIXA
            maxima >= 140 || minima >= 90 -> EstadoTensao.ALTA
            maxima >= 130 || minima >= 85 -> EstadoTensao.ELEVADA
            else -> EstadoTensao.NORMAL
        }
}

enum class TipoAlerta {
    STOCK_BAIXO,
    TOMA_ATRASO,
    SOS
}

data class AlertaUi(
    val id: Long,
    val utenteId: Long = 1L,
    val tipo: TipoAlerta,
    val titulo: String,
    val descricao: String,
    val hora: String
)

data class DefinicoesCuidadorUi(
    val nomeCuidador: String,
    val telefoneCuidador: String,
    val codigoCuidador: String,
    val detecaoQuedasAtiva: Boolean
) {
    val codigoFormatado: String
        get() = if (codigoCuidador.length == 6) {
            "${codigoCuidador.substring(0, 3)} ${codigoCuidador.substring(3, 6)}"
        } else {
            codigoCuidador
        }
}

data class PerfilAutonomoUi(
    val nome: String,
    val telefone: String,
    val telefoneSos: String
)
