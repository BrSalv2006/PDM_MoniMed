package pt.ubi.di.pdm.monimed

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.ubi.di.pdm.monimed.data.local.AlertaEntity
import pt.ubi.di.pdm.monimed.data.local.MedicamentoEntity
import pt.ubi.di.pdm.monimed.data.local.MoniMedConverters
import pt.ubi.di.pdm.monimed.data.local.UtenteEntity
import pt.ubi.di.pdm.monimed.ui.model.TipoAlerta
import pt.ubi.di.pdm.monimed.ui.stableLongId
import pt.ubi.di.pdm.monimed.ui.toUi

class MoniMedMappingTest {

    @Test
    fun `converters serialize and deserialize horarios list`() {
        val converters = MoniMedConverters()
        val input = listOf("08:00", "20:00")
        val json = converters.fromStringList(input)
        assertEquals(input, converters.toStringList(json))
        assertTrue(converters.toStringList("").isEmpty())
    }

    @Test
    fun `uuid stableLongId is positive and deterministic`() {
        val uuid = "550e8400-e29b-41d4-a716-446655440000"
        val id1 = uuid.stableLongId()
        val id2 = uuid.stableLongId()
        assertEquals(id1, id2)
        assertTrue(id1 >= 0L)
    }

    @Test
    fun `entities map cleanly to UI models`() {
        val utenteId = "550e8400-e29b-41d4-a716-446655440001"
        val utente = UtenteEntity(
            id = utenteId,
            cuidadorId = "550e8400-e29b-41d4-a716-446655440002",
            nome = "Sr. António",
            idade = 78,
            morada = "Covilhã",
            telefone = "+351 961 234 567"
        ).toUi()
        assertEquals("Sr. António", utente.nome)
        assertEquals(78, utente.idade)

        val med = MedicamentoEntity(
            id = "550e8400-e29b-41d4-a716-446655440003",
            utenteId = utenteId,
            nome = "Enalapril",
            dose = "10mg",
            horarios = listOf("09:00"),
            stockAtual = 3,
            stockMinimo = 5
        ).toUi()
        assertTrue(med.isStockBaixo)
        assertEquals(utente.id, med.utenteId)

        val alertaFallback = AlertaEntity(
            id = "550e8400-e29b-41d4-a716-446655440004",
            utenteId = utenteId,
            tipo = "UNKNOWN",
            titulo = "Teste",
            descricao = "Desc",
            hora = "10:00",
            criadoEm = "2026-12-01T10:00:00Z"
        ).toUi()
        assertEquals(TipoAlerta.SOS, alertaFallback.tipo)
    }
}
