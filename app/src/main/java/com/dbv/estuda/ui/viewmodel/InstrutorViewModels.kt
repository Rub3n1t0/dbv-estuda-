package com.dbv.estuda.ui.viewmodel

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbv.estuda.data.AREAS
import com.dbv.estuda.data.AcertoPergunta
import com.dbv.estuda.data.DesbravadorResumo
import com.dbv.estuda.data.Especialidade
import com.dbv.estuda.data.EspecialidadeResumo
import com.dbv.estuda.data.Pergunta
import com.dbv.estuda.data.Prova
import com.dbv.estuda.data.ProvaResumo
import com.dbv.estuda.data.Repositorio
import com.dbv.estuda.data.ResultadoAluno
import com.dbv.estuda.data.UsuarioLogado
import com.dbv.estuda.data.capturar
import com.dbv.estuda.data.mensagemAmigavel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------- Painel do instrutor (abas Provas, Turma e Perguntas) ----------------

/** Diálogo "Nova especialidade": null = fechado. */
data class EstadoNovaEspecialidade(val erro: String? = null, val salvando: Boolean = false)

class InstrutorViewModel(private val repo: Repositorio, private val usuario: UsuarioLogado) : ViewModel() {
    val provas: StateFlow<List<ProvaResumo>> =
        repo.provas.provasDoClube(usuario.clube).comoEstado(viewModelScope, emptyList())

    val turma: StateFlow<List<DesbravadorResumo>> =
        repo.desempenho.turma(usuario.clube).comoEstado(viewModelScope, emptyList())

    /** Aviso rápido para a tela mostrar (importação, exportação...). */
    private val _mensagem = MutableStateFlow<String?>(null)
    val mensagem: StateFlow<String?> = _mensagem.asStateFlow()

    private val _novaEspecialidade = MutableStateFlow<EstadoNovaEspecialidade?>(null)
    val novaEspecialidade: StateFlow<EstadoNovaEspecialidade?> = _novaEspecialidade.asStateFlow()

    fun mensagemMostrada() { _mensagem.value = null }

    /** Lê o arquivo escolhido pelo usuário e importa as perguntas. */
    fun importar(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            capturar {
                // Ler arquivo é operação de disco: sai da thread principal.
                val texto = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalArgumentException("Não foi possível abrir o arquivo.")
                }
                repo.importarJson(texto, usuario.id)
            }.onSuccess { r ->
                _mensagem.value = "Importado: ${r.perguntasNovas} pergunta(s) nova(s) em ${r.especialidades} especialidade(s). ${r.ignoradas} ignorada(s)."
            }.onFailure { e ->
                _mensagem.value = "Não foi possível importar. " + mensagemAmigavel(e, "Verifique o arquivo.")
            }
        }
    }

    fun exportar(resolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            capturar {
                val json = repo.exportarJson()
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(json) }
                        ?: throw IllegalArgumentException("Não foi possível criar o arquivo.")
                }
            }.onSuccess {
                _mensagem.value = "Banco de perguntas exportado."
            }.onFailure { e ->
                _mensagem.value = "Falha ao exportar. " + mensagemAmigavel(e, "")
            }
        }
    }

    fun abrirNovaEspecialidade() { _novaEspecialidade.value = EstadoNovaEspecialidade() }
    fun fecharNovaEspecialidade() { _novaEspecialidade.value = null }

    fun criarEspecialidade(codigo: String, nome: String, descricao: String) {
        val cod = codigo.trim().uppercase()
        val area = Repositorio.areaDoCodigo(cod)
        if (cod.length < 4 || area !in AREAS || nome.isBlank()) {
            _novaEspecialidade.update { it?.copy(erro = "Preencha um código válido e o nome.") }
            return
        }
        _novaEspecialidade.update { it?.copy(salvando = true, erro = null) }
        viewModelScope.launch {
            capturar {
                require(repo.conteudo.especialidade(cod) == null) { "Esse código já existe." }
                repo.conteudo.salvarEspecialidade(Especialidade(cod, nome.trim(), area, 1, descricao.trim()))
            }.onSuccess {
                _novaEspecialidade.value = null
                _mensagem.value = "Especialidade $cod criada."
            }.onFailure { e ->
                _novaEspecialidade.update { it?.copy(salvando = false, erro = mensagemAmigavel(e)) }
            }
        }
    }
}

// ---------------- Nova prova ----------------

data class EstadoNovaProva(
    val salvando: Boolean = false,
    val erro: String? = null,
    /** id da prova criada; quando preenchido a tela navega para o detalhe. */
    val provaCriada: Long? = null,
)

class NovaProvaViewModel(private val repo: Repositorio, private val usuario: UsuarioLogado) : ViewModel() {
    /** Só especialidades que têm perguntas podem virar prova. */
    val especialidades: StateFlow<List<EspecialidadeResumo>> = repo.conteudo.especialidades()
        .map { lista -> lista.filter { it.qtdPerguntas > 0 } }
        .comoEstado(viewModelScope, emptyList())

    private val _estado = MutableStateFlow(EstadoNovaProva())
    val estado: StateFlow<EstadoNovaProva> = _estado.asStateFlow()

    fun criar(titulo: String, codigo: String?, qtd: Int, notaMinima: Int, tempoMin: Int) {
        if (_estado.value.salvando) return
        val cod = codigo ?: return _estado.update { it.copy(erro = "Escolha a especialidade.") }
        if (titulo.isBlank()) return _estado.update { it.copy(erro = "Dê um título à prova.") }

        _estado.update { it.copy(salvando = true, erro = null) }
        viewModelScope.launch {
            // criarProva usa require(...) se a especialidade não tiver perguntas; vira mensagem na tela.
            capturar { repo.criarProva(titulo, cod, qtd, notaMinima, tempoMin, usuario) }
                .onSuccess { id -> _estado.update { it.copy(salvando = false, provaCriada = id) } }
                .onFailure { e -> _estado.update { it.copy(salvando = false, erro = mensagemAmigavel(e)) } }
        }
    }
}

// ---------------- Detalhe da prova ----------------

data class EstadoProvaDetalhe(
    val carregando: Boolean = true,
    val prova: Prova? = null,
    val resultados: List<ResultadoAluno> = emptyList(),
    val acertos: List<AcertoPergunta> = emptyList(),
) {
    val media: Double? get() = if (resultados.isEmpty()) null else resultados.map { it.nota }.average()
    val aprovados: Int get() = resultados.count { it.aprovado }
}

class ProvaDetalheViewModel(private val repo: Repositorio, private val provaId: Long) : ViewModel() {
    val estado: StateFlow<EstadoProvaDetalhe> = combine(
        repo.provas.observarProva(provaId),
        repo.provas.resultadosDaProva(provaId),
        repo.provas.acertosPorPergunta(provaId),
    ) { prova, resultados, acertos ->
        EstadoProvaDetalhe(carregando = false, prova = prova, resultados = resultados, acertos = acertos)
    }.comoEstado(viewModelScope, EstadoProvaDetalhe())

    private val _excluida = MutableStateFlow(false)
    val excluida: StateFlow<Boolean> = _excluida.asStateFlow()

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    fun erroMostrado() { _erro.value = null }

    fun definirAberta(aberta: Boolean) {
        viewModelScope.launch {
            capturar { repo.provas.definirAberta(provaId, aberta) }
                .onFailure { _erro.value = mensagemAmigavel(it, "Não foi possível alterar a prova.") }
        }
    }

    fun excluir() {
        viewModelScope.launch {
            capturar { repo.provas.excluir(provaId) }
                .onSuccess { _excluida.value = true }
                .onFailure { _erro.value = mensagemAmigavel(it, "Não foi possível excluir a prova.") }
        }
    }
}

// ---------------- Banco de perguntas de uma especialidade ----------------

class BancoPerguntasViewModel(private val repo: Repositorio, codigo: String) : ViewModel() {
    val especialidade: StateFlow<Especialidade?> =
        repo.conteudo.observarEspecialidade(codigo).comoEstado(viewModelScope, null)

    val perguntas: StateFlow<List<Pergunta>> =
        repo.conteudo.perguntas(codigo).comoEstado(viewModelScope, emptyList())

    private val _erro = MutableStateFlow<String?>(null)
    val erro: StateFlow<String?> = _erro.asStateFlow()

    fun erroMostrado() { _erro.value = null }

    /** "Excluir" só desativa: respostas antigas continuam apontando para a pergunta. */
    fun excluir(p: Pergunta) {
        viewModelScope.launch {
            capturar { repo.conteudo.desativarPergunta(p.id) }
                .onFailure { _erro.value = mensagemAmigavel(it, "Não foi possível excluir a pergunta.") }
        }
    }
}

// ---------------- Editor de pergunta ----------------

/**
 * O formulário fica no ViewModel (em mutableStateOf), e não na tela,
 * porque precisa ser preenchido a partir do banco ao editar e sobreviver à rotação.
 */
class EditorPerguntaViewModel(
    private val repo: Repositorio,
    private val codigo: String,
    private val perguntaId: Long,
    private val autorId: Long,
) : ViewModel() {
    var enunciado by mutableStateOf("")
    val opcoes = mutableStateListOf("", "", "", "")
    var correta by mutableIntStateOf(0)
    var explicacao by mutableStateOf("")

    var carregada by mutableStateOf(perguntaId == 0L)
        private set
    var erro by mutableStateOf<String?>(null)
        private set
    var salva by mutableStateOf(false)
        private set
    var salvando by mutableStateOf(false)
        private set

    /** Pergunta original quando é edição; null quando é pergunta nova. */
    var original by mutableStateOf<Pergunta?>(null)
        private set

    init {
        if (perguntaId != 0L) viewModelScope.launch {
            capturar { repo.conteudo.pergunta(perguntaId) }
                .onSuccess { p ->
                    if (p == null) {
                        erro = "Pergunta não encontrada."
                    } else {
                        original = p
                        enunciado = p.enunciado
                        opcoes.clear(); opcoes.addAll(p.opcoes); while (opcoes.size < 4) opcoes.add("")
                        correta = p.correta
                        explicacao = p.explicacao
                    }
                }
                .onFailure { erro = mensagemAmigavel(it) }
            carregada = true
        }
    }

    fun adicionarAlternativa() { if (opcoes.size < 6) opcoes.add("") }

    fun salvar() {
        if (salvando) return
        // Remove alternativas vazias mantendo "correta" apontando para o texto certo.
        val textoCorreto = opcoes.getOrNull(correta)?.trim().orEmpty()
        val validas = opcoes.map { it.trim() }.filter { it.isNotEmpty() }
        erro = when {
            enunciado.isBlank() -> "Escreva o enunciado."
            validas.size < 2 -> "Informe pelo menos 2 alternativas."
            textoCorreto.isEmpty() -> "A alternativa marcada como correta está vazia."
            validas.toSet().size != validas.size -> "Há alternativas repetidas."
            else -> null
        }
        if (erro != null) return

        salvando = true
        viewModelScope.launch {
            capturar {
                val idx = validas.indexOf(textoCorreto)
                val o = original
                if (o == null) {
                    repo.conteudo.inserirPergunta(
                        Pergunta(especialidadeCodigo = codigo, enunciado = enunciado.trim(), opcoes = validas,
                            correta = idx, explicacao = explicacao.trim(), criadaPor = autorId)
                    )
                } else {
                    repo.editarPergunta(o.copy(enunciado = enunciado.trim(), opcoes = validas,
                        correta = idx, explicacao = explicacao.trim()))
                }
            }.onSuccess { salva = true }
                .onFailure { erro = mensagemAmigavel(it, "Não foi possível salvar a pergunta.") }
            salvando = false
        }
    }
}
