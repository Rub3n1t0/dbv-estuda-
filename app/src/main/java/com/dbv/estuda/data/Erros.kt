package com.dbv.estuda.data

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.CancellationException
import org.json.JSONException

/**
 * Executa [bloco] e devolve sucesso ou falha, sem deixar a exceção derrubar o app.
 *
 * Diferente do runCatching da biblioteca padrão, aqui o CancellationException é relançado:
 * ele não é um erro, é o aviso de que a corrotina foi cancelada (ex.: o usuário saiu da tela)
 * e precisa continuar subindo para o cancelamento funcionar.
 */
suspend fun <T> capturar(bloco: suspend () -> T): Result<T> =
    try {
        Result.success(bloco())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

/** Converte uma exceção em uma frase que pode aparecer para o usuário. */
fun mensagemAmigavel(e: Throwable, padrao: String = "Algo deu errado. Tente de novo."): String = when (e) {
    // lançadas pelos require(...) do Repositorio, já com a mensagem pronta para a tela
    is IllegalArgumentException -> e.message ?: padrao
    // falha de rede já traduzida pelo VersiculoRepositorio
    is ErroDeRede -> e.message ?: padrao
    is JSONException -> "Arquivo JSON inválido: ${e.message}"
    is SQLiteException -> "Não foi possível acessar os dados salvos no aparelho."
    else -> padrao
}
