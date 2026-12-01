package com.dbv.estuda.data

import com.dbv.estuda.data.remoto.BibliaApi
import com.dbv.estuda.data.remoto.RespostaAleatoriaDto
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.ResponseException
import io.ktor.serialization.ContentConvertException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerializationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Falha de rede já traduzida para uma mensagem que pode ir para a tela. */
class ErroDeRede(mensagem: String, causa: Throwable) : Exception(mensagem, causa)

/**
 * Junta a API (fonte nova) e o Room (cache). A tela sempre lê do banco;
 * a rede só serve para atualizar o banco. Por isso o card funciona offline.
 */
class VersiculoRepositorio(private val api: BibliaApi, private val dao: VersiculoDao) {

    fun observar(): Flow<Versiculo?> = dao.observar()

    /** "Versículo do dia": só busca de novo se o salvo não for de hoje. */
    suspend fun precisaAtualizar(agora: Long = System.currentTimeMillis()): Boolean {
        val salvo = dao.ultimo() ?: return true
        return dia(salvo.buscadoEm) != dia(agora)
    }

    /** Busca um versículo novo e salva no banco. Lança [ErroDeRede] se a rede falhar. */
    suspend fun atualizar() {
        val resposta = try {
            api.versiculoAleatorio()
        } catch (e: CancellationException) {
            throw e // cancelamento não é erro de rede (ex.: o usuário saiu da tela)
        } catch (e: Exception) {
            throw ErroDeRede(mensagemDeRede(e), e)
        }
        dao.salvar(resposta.paraVersiculo(System.currentTimeMillis()))
    }

    private fun dia(ms: Long) = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(ms))

    companion object {
        /** Traduz cada tipo de falha do Ktor para o que o usuário entende. A ordem importa. */
        fun mensagemDeRede(e: Exception): String = when (e) {
            is HttpRequestTimeoutException, is SocketTimeoutException ->
                "O servidor demorou para responder. Tente de novo."
            is ResponseException ->       // 4xx e 5xx (por causa do expectSuccess = true)
                if (e.response.status.value == 429) "Muitas buscas seguidas. Espere alguns segundos."
                else "Serviço de versículos indisponível (erro ${e.response.status.value})."
            is ContentConvertException, is SerializationException ->
                "A resposta do servidor veio num formato inesperado."
            is IOException ->             // sem internet, DNS, conexão recusada...
                "Sem conexão com a internet."
            else -> "Não foi possível buscar o versículo."
        }

        /** Converte o DTO da API no modelo salvo no banco. */
        fun RespostaAleatoriaDto.paraVersiculo(agora: Long): Versiculo {
            val v = versiculo
            val livro = LIVROS_NT[v.livroId] ?: v.livro
            return Versiculo(
                referencia = "$livro ${v.capitulo}:${v.numero}",
                texto = v.texto.replace(Regex("\\s+"), " ").trim(),
                traducao = translation.name,
                buscadoEm = agora,
            )
        }

        /** A API devolve o nome do livro em inglês; aqui fica em português pelo código. */
        private val LIVROS_NT = mapOf(
            "MAT" to "Mateus", "MRK" to "Marcos", "LUK" to "Lucas", "JHN" to "João", "ACT" to "Atos",
            "ROM" to "Romanos", "1CO" to "1 Coríntios", "2CO" to "2 Coríntios", "GAL" to "Gálatas",
            "EPH" to "Efésios", "PHP" to "Filipenses", "COL" to "Colossenses",
            "1TH" to "1 Tessalonicenses", "2TH" to "2 Tessalonicenses", "1TI" to "1 Timóteo",
            "2TI" to "2 Timóteo", "TIT" to "Tito", "PHM" to "Filemom", "HEB" to "Hebreus",
            "JAS" to "Tiago", "1PE" to "1 Pedro", "2PE" to "2 Pedro", "1JN" to "1 João",
            "2JN" to "2 João", "3JN" to "3 João", "JUD" to "Judas", "REV" to "Apocalipse",
        )
    }
}
