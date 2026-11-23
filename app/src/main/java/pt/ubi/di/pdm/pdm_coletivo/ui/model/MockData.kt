package pt.ubi.di.pdm.pdm_coletivo.ui.model

/**
 * Dados de exemplo (mock/preview) em Português de Portugal (PT-PT)
 * para pré-visualização e prototipagem antes da ligação ao Room/backend.
 */
object MockData {

    val definicoesIniciais = DefinicoesUtenteUi(
        codigoUtente = "482915",
        nomeUtente = "Sr. António Silva",
        telefoneSos = "+351 912 345 678",
        detecaoQuedasAtiva = true
    )

    val medicamentosIniciais = listOf(
        MedicamentoUi(
            id = 1L,
            nome = "Ben-u-ron",
            dose = "1000mg (1 comprimido)",
            horarios = listOf("08:00", "20:00"),
            stockAtual = 14,
            stockMinimo = 5,
            tomadoHoje = true
        ),
        MedicamentoUi(
            id = 2L,
            nome = "Enalapril",
            dose = "10mg (1 comprimido)",
            horarios = listOf("09:00"),
            stockAtual = 3,
            stockMinimo = 5,
            tomadoHoje = true
        ),
        MedicamentoUi(
            id = 3L,
            nome = "Metformina",
            dose = "850mg (1 comprimido)",
            horarios = listOf("13:00", "21:00"),
            stockAtual = 22,
            stockMinimo = 6,
            tomadoHoje = false
        ),
        MedicamentoUi(
            id = 4L,
            nome = "Atorvastatina",
            dose = "20mg (1 comprimido)",
            horarios = listOf("22:00"),
            stockAtual = 18,
            stockMinimo = 5,
            tomadoHoje = false
        )
    )

    val consultasIniciais = listOf(
        ConsultaUi(
            id = 1L,
            especialidade = "Cardiologia",
            data = "24/11/2026",
            dataCurta = "24 Nov",
            hora = "10:30",
            local = "Centro Hospitalar Cova da Beira"
        ),
        ConsultaUi(
            id = 2L,
            especialidade = "Medicina Geral e Familiar",
            data = "05/12/2026",
            dataCurta = "05 Dez",
            hora = "15:00",
            local = "Centro de Saúde da Covilhã"
        ),
        ConsultaUi(
            id = 3L,
            especialidade = "Oftalmologia",
            data = "18/12/2026",
            dataCurta = "18 Dez",
            hora = "11:15",
            local = "Clínica da Beira"
        )
    )

    val registosTensaoIniciais = listOf(
        RegistoTensaoUi(
            id = 1L,
            dataHora = "20 Nov 2026, 09:15",
            maxima = 125,
            minima = 80
        ),
        RegistoTensaoUi(
            id = 2L,
            dataHora = "19 Nov 2026, 19:40",
            maxima = 134,
            minima = 86
        ),
        RegistoTensaoUi(
            id = 3L,
            dataHora = "19 Nov 2026, 08:50",
            maxima = 122,
            minima = 78
        ),
        RegistoTensaoUi(
            id = 4L,
            dataHora = "18 Nov 2026, 18:30",
            maxima = 144,
            minima = 92
        ),
        RegistoTensaoUi(
            id = 5L,
            dataHora = "18 Nov 2026, 09:05",
            maxima = 120,
            minima = 79
        )
    )

    val alertasIniciais = listOf(
        AlertaUi(
            id = 1L,
            tipo = TipoAlerta.STOCK_BAIXO,
            titulo = "Stock baixo: Enalapril 10mg",
            descricao = "Restam apenas 3 unidades. Recomendado ir à farmácia.",
            hora = "Hoje, 09:05"
        ),
        AlertaUi(
            id = 2L,
            tipo = TipoAlerta.TOMA_ATRASO,
            titulo = "Toma em atraso: Metformina 850mg",
            descricao = "Toma prevista para as 13:00 ainda não foi confirmada.",
            hora = "Hoje, 13:30"
        )
    )
}
