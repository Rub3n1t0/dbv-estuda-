package com.dbv.estuda.data.remoto

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Cliente HTTP único do app (criado uma vez no AppContainer e reaproveitado:
 * cada HttpClient abre seu próprio pool de conexões).
 */
fun criarClienteHttp(): HttpClient = HttpClient(OkHttp) {
    // Respostas 4xx/5xx viram exceção (ClientRequestException / ServerResponseException)
    // em vez de chegarem como se fossem sucesso.
    expectSuccess = true

    // Sem isso, uma rede ruim deixaria a tela "carregando" para sempre.
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 15_000
    }

    // Converte o JSON da resposta direto para as data classes @Serializable.
    // ignoreUnknownKeys: se a API ganhar campos novos, o app não quebra.
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }

    defaultRequest { url(BibliaApi.URL_BASE) }
}
