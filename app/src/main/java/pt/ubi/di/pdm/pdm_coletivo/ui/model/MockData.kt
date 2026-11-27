package pt.ubi.di.pdm.pdm_coletivo.ui.model

/**
 * Dados de exemplo (mock/preview) em Português de Portugal (PT-PT)
 * para os 3 fluxos (Utente Dependente, Utente Autónomo e Cuidador Multi-Utente).
 */
object MockData {

    val definicoesCuidadorIniciais = DefinicoesCuidadorUi(
        nomeCuidador = "Júlia Santos",
        telefoneCuidador = "+351 912 345 678",
        codigoCuidador = "482915",
        detecaoQuedasAtiva = true
    )

    val perfilAutonomoInicial = PerfilAutonomoUi(
        nome = "Sr. Manuel Costa",
        telefone = "+351 934 567 890",
        telefoneSos = "+351 912 345 678"
    )

    val utentesIniciais = listOf(
        UtenteUi(
            id = 1L,
            nome = "Sr. António Silva",
            idade = 78,
            morada = "Rua da Estrela, 14, Covilhã",
            telefone = "+351 961 234 567"
        ),
        UtenteUi(
            id = 2L,
            nome = "D. Maria Ferreira",
            idade = 82,
            morada = "Av. da Universidade, 42, Covilhã",
            telefone = "+351 962 876 543"
        )
    )

    val medicamentosIniciais = listOf(
        MedicamentoUi(
            id = 1L,
            utenteId = 1L,
            nome = "Ben-u-ron",
            dose = "1000mg (1 comprimido)",
            horarios = listOf("08:00", "20:00"),
            stockAtual = 14,
            stockMinimo = 5,
            tomadoHoje = true
        ),
        MedicamentoUi(
            id = 2L,
            utenteId = 1L,
            nome = "Enalapril",
            dose = "10mg (1 comprimido)",
            horarios = listOf("09:00"),
            stockAtual = 3,
            stockMinimo = 5,
            tomadoHoje = true
        ),
        MedicamentoUi(
            id = 3L,
            utenteId = 1L,
            nome = "Metformina",
            dose = "850mg (1 comprimido)",
            horarios = listOf("13:00", "21:00"),
            stockAtual = 22,
            stockMinimo = 6,
            tomadoHoje = false
        ),
        MedicamentoUi(
            id = 4L,
            utenteId = 1L,
            nome = "Vitamina D3",
            dose = "1000 UI (1 cápsula)",
            horarios = listOf("13:00"),
            stockAtual = 19,
            stockMinimo = 5,
            tomadoHoje = false
        ),
        MedicamentoUi(
            id = 5L,
            utenteId = 1L,
            nome = "Atorvastatina",
            dose = "20mg (1 comprimido)",
            horarios = listOf("22:00"),
            stockAtual = 18,
            stockMinimo = 5,
            tomadoHoje = false
        ),
        // Utente 2 (D. Maria Ferreira)
        MedicamentoUi(
            id = 6L,
            utenteId = 2L,
            nome = "Losartan",
            dose = "50mg (1 comprimido)",
            horarios = listOf("08:30"),
            stockAtual = 4,
            stockMinimo = 5,
            tomadoHoje = true
        ),
        MedicamentoUi(
            id = 7L,
            utenteId = 2L,
            nome = "Omeprazol",
            dose = "20mg (1 cápsula)",
            horarios = listOf("08:30"),
            stockAtual = 16,
            stockMinimo = 5,
            tomadoHoje = false
        )
    )

    val consultasIniciais = listOf(
        ConsultaUi(
            id = 1L,
            utenteId = 1L,
            especialidade = "Cardiologia",
            data = "28/11/2026",
            dataCurta = "28 Nov",
            hora = "10:30",
            local = "Centro Hospitalar Cova da Beira",
            isProxima = true
        ),
        ConsultaUi(
            id = 2L,
            utenteId = 1L,
            especialidade = "Medicina Geral e Familiar",
            data = "05/12/2026",
            dataCurta = "05 Dez",
            hora = "15:00",
            local = "Centro de Saúde da Covilhã",
            isProxima = true
        ),
        ConsultaUi(
            id = 3L,
            utenteId = 2L,
            especialidade = "Oftalmologia",
            data = "18/12/2026",
            dataCurta = "18 Dez",
            hora = "11:15",
            local = "Clínica da Beira",
            isProxima = true
        )
    )

    val registosTensaoIniciais = listOf(
        RegistoTensaoUi(
            id = 1L,
            utenteId = 1L,
            dataHora = "27 Nov 2026, 09:15",
            maxima = 125,
            minima = 80
        ),
        RegistoTensaoUi(
            id = 2L,
            utenteId = 1L,
            dataHora = "26 Nov 2026, 19:40",
            maxima = 134,
            minima = 86
        ),
        RegistoTensaoUi(
            id = 3L,
            utenteId = 1L,
            dataHora = "26 Nov 2026, 08:50",
            maxima = 144,
            minima = 92
        ),
        RegistoTensaoUi(
            id = 4L,
            utenteId = 1L,
            dataHora = "25 Nov 2026, 18:30",
            maxima = 88,
            minima = 58
        ),
        RegistoTensaoUi(
            id = 5L,
            utenteId = 2L,
            dataHora = "27 Nov 2026, 08:45",
            maxima = 120,
            minima = 78
        )
    )

    val alertasIniciais = listOf(
        AlertaUi(
            id = 1L,
            utenteId = 1L,
            tipo = TipoAlerta.STOCK_BAIXO,
            titulo = "Stock baixo: Enalapril 10mg",
            descricao = "Sr. António Silva — restam 3 unidades. Recomendado ir à farmácia.",
            hora = "Hoje, 09:05"
        ),
        AlertaUi(
            id = 2L,
            utenteId = 1L,
            tipo = TipoAlerta.TOMA_ATRASO,
            titulo = "Atraso na toma: Metformina 850mg",
            descricao = "Toma prevista para as 13:00 ainda não foi confirmada.",
            hora = "Hoje, 13:30"
        ),
        AlertaUi(
            id = 3L,
            utenteId = 2L,
            tipo = TipoAlerta.STOCK_BAIXO,
            titulo = "Stock baixo: Losartan 50mg",
            descricao = "D. Maria Ferreira — restam 4 unidades.",
            hora = "Hoje, 08:35"
        )
    )
}
