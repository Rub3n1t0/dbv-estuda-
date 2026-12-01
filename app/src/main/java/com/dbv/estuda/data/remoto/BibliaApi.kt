package com.dbv.estuda.data.remoto

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Serviço da bible-api.com (gratuita, sem chave).
 * Só conhece HTTP e JSON; quem decide quando chamar e onde salvar é o VersiculoRepositorio.
 *
 * Limite da API: 15 requisições a cada 30 s por IP.
 */
class BibliaApi(private val client: HttpClient) {

    /** GET https://bible-api.com/data/arc1911/random/NT → um versículo aleatório do Novo Testamento. */
    suspend fun versiculoAleatorio(): RespostaAleatoriaDto =
        client.get("data/$TRADUCAO/random/NT").body()

    companion object {
        const val URL_BASE = "https://bible-api.com/"

        /** Almeida Revista e Corrigida (1911), em domínio público. */
        const val TRADUCAO = "arc1911"
    }
}

// ---------- DTOs: espelham o JSON da API (nomes em inglês ligados por @SerialName) ----------

@Serializable
data class RespostaAleatoriaDto(
    val translation: TraducaoDto,
    @SerialName("random_verse") val versiculo: VersiculoDto,
)

@Serializable
data class TraducaoDto(
    val identifier: String,
    val name: String,
)

@Serializable
data class VersiculoDto(
    @SerialName("book_id") val livroId: String,
    @SerialName("book") val livro: String,
    @SerialName("chapter") val capitulo: Int,
    @SerialName("verse") val numero: Int,
    @SerialName("text") val texto: String,
)
