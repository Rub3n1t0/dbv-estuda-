package com.dbv.estuda.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbv.estuda.data.Versiculo
import com.dbv.estuda.data.VersiculoRepositorio
import com.dbv.estuda.data.capturar
import com.dbv.estuda.data.mensagemAmigavel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * [versiculo] vem do banco (pode ser o de ontem); [erro] vem da última tentativa de rede.
 * Os dois podem existir juntos: "sem internet, mostrando o último salvo".
 */
data class EstadoVersiculo(
    val versiculo: Versiculo? = null,
    val buscando: Boolean = false,
    val erro: String? = null,
)

class VersiculoViewModel(private val repo: VersiculoRepositorio) : ViewModel() {
    private val buscando = MutableStateFlow(false)
    private val erro = MutableStateFlow<String?>(null)

    val estado: StateFlow<EstadoVersiculo> = combine(repo.observar(), buscando, erro) { v, b, e ->
        EstadoVersiculo(versiculo = v, buscando = b, erro = e)
    }.comoEstado(viewModelScope, EstadoVersiculo(buscando = true))

    init {
        // Ao abrir: só vai à internet se o versículo salvo não for de hoje.
        viewModelScope.launch {
            val precisa = capturar { repo.precisaAtualizar() }.getOrDefault(true)
            if (precisa) buscar()
        }
    }

    /** Botão "outro versículo" e "tentar de novo". */
    fun outro() {
        viewModelScope.launch { buscar() }
    }

    private suspend fun buscar() {
        if (buscando.value) return // evita duas requisições ao mesmo tempo
        buscando.value = true
        erro.value = null
        capturar { repo.atualizar() }
            .onFailure { erro.value = mensagemAmigavel(it, "Não foi possível buscar o versículo.") }
        buscando.value = false
    }
}
