package com.dbv.estuda.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbv.estuda.data.Modo
import com.dbv.estuda.data.Pergunta
import com.dbv.estuda.data.Repositorio
import com.dbv.estuda.data.UsuarioLogado
import com.dbv.estuda.data.capturar
import com.dbv.estuda.data.mensagemAmigavel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Uma pergunta com as opções embaralhadas. [ordem] guarda os índices originais na ordem exibida. */
data class ItemQuiz(val pergunta: Pergunta, val ordem: List<Int>)

data class EstadoQuiz(
    val carregando: Boolean = true,
    val titulo: String = "",
    val codigo: String = "",
    val itens: List<ItemQuiz> = emptyList(),
    val atual: Int = 0,
    /** id da pergunta -> índice original escolhido */
    val escolhas: Map<Long, Int> = emptyMap(),
    /** No treino, perguntas já conferidas (mostra certo/errado). */
    val conferidas: Set<Long> = emptySet(),
    val segundosRestantes: Int? = null,
    val notaMinima: Int = 70,
    val erro: String? = null,
    val salvando: Boolean = false,
    val tentativaId: Long? = null,
    /** Mensagem quando a entrega falhou ao gravar no banco (as respostas não se perdem). */
    val falhaAoSalvar: String? = null,
)

class QuizViewModel(
    private val repo: Repositorio,
    private val usuario: UsuarioLogado,
    val modo: String,
    private val codigo: String?,
    private val provaId: Long?,
    private val quantidade: Int,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoQuiz())
    val estado: StateFlow<EstadoQuiz> = _estado.asStateFlow()
    private val inicio = System.currentTimeMillis()

    init {
        viewModelScope.launch { carregar() }
    }

    private suspend fun carregar() {
        if (modo == Modo.PROVA) {
            // "?: return" encerra a função se a prova não existir; daqui pra baixo prova nunca é nula.
            val prova = provaId?.let { repo.provas.prova(it) } ?: return falhar("Prova não encontrada.")
            when {
                !prova.aberta -> return falhar("Esta prova está fechada pelo instrutor.")
                repo.provas.tentativasNaProva(prova.id, usuario.id) > 0 -> return falhar("Você já fez esta prova.")
            }
            val qs = repo.provas.perguntasDaProva(prova.id)
            if (qs.isEmpty()) return falhar("Esta prova não tem perguntas.")
            _estado.value = EstadoQuiz(
                carregando = false, titulo = prova.titulo, codigo = prova.especialidadeCodigo,
                itens = qs.map { embaralhar(it) }, notaMinima = prova.notaMinima,
                segundosRestantes = if (prova.tempoLimiteMin > 0) prova.tempoLimiteMin * 60 else null,
            )
            if (prova.tempoLimiteMin > 0) iniciarRelogio()
        } else {
            val esp = codigo?.let { repo.conteudo.especialidade(it) } ?: return falhar("Especialidade não encontrada.")
            val qs = repo.conteudo.perguntasAtivas(esp.codigo).shuffled().let { if (quantidade > 0) it.take(quantidade) else it }
            if (qs.isEmpty()) return falhar("Esta especialidade ainda não tem perguntas.")
            _estado.value = EstadoQuiz(carregando = false, titulo = "Treino · ${esp.nome}", codigo = esp.codigo,
                itens = qs.map { embaralhar(it) })
        }
    }

    private fun embaralhar(p: Pergunta) = ItemQuiz(p, p.opcoes.indices.shuffled())

    private fun falhar(msg: String) {
        _estado.value = EstadoQuiz(carregando = false, erro = msg)
    }

    private fun iniciarRelogio() {
        viewModelScope.launch {
            while (true) {
                delay(1000)
                val s = _estado.value
                if (s.tentativaId != null || s.salvando) break
                val r = (s.segundosRestantes ?: break) - 1
                _estado.update { it.copy(segundosRestantes = r) }
                if (r <= 0) { finalizar(); break }
            }
        }
    }

    fun escolher(indiceOriginal: Int) {
        val s = _estado.value
        val p = s.itens.getOrNull(s.atual)?.pergunta ?: return
        if (p.id in s.conferidas) return
        _estado.update { it.copy(escolhas = it.escolhas + (p.id to indiceOriginal)) }
    }

    fun conferir() {
        val s = _estado.value
        val p = s.itens.getOrNull(s.atual)?.pergunta ?: return
        if (p.id in s.escolhas) _estado.update { it.copy(conferidas = it.conferidas + p.id) }
    }

    fun irPara(i: Int) {
        _estado.update { it.copy(atual = i.coerceIn(0, (it.itens.size - 1).coerceAtLeast(0))) }
    }

    fun finalizar() {
        val s = _estado.value
        if (s.salvando || s.tentativaId != null || s.itens.isEmpty()) return
        _estado.update { it.copy(salvando = true) }
        viewModelScope.launch {
            capturar {
                repo.salvarTentativa(
                    usuarioId = usuario.id, codigo = s.codigo, provaId = provaId, modo = modo, inicio = inicio,
                    perguntas = s.itens.map { it.pergunta }, escolhas = s.escolhas, notaMinima = s.notaMinima,
                )
            }.onSuccess { id ->
                _estado.update { it.copy(salvando = false, tentativaId = id) }
            }.onFailure { e ->
                // As respostas continuam na tela; o usuário pode tentar entregar de novo.
                _estado.update { it.copy(salvando = false, falhaAoSalvar = mensagemAmigavel(e, "Não foi possível salvar suas respostas.")) }
            }
        }
    }

    fun dispensarFalha() {
        _estado.update { it.copy(falhaAoSalvar = null) }
    }
}
