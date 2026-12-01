package com.dbv.estuda.ui.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbv.estuda.data.EspecialidadeResumo
import com.dbv.estuda.data.Especialidade
import com.dbv.estuda.data.MediaArea
import com.dbv.estuda.data.Modo
import com.dbv.estuda.data.ProvaParaAluno
import com.dbv.estuda.data.Repositorio
import com.dbv.estuda.data.RespostaDetalhe
import com.dbv.estuda.data.TentativaComNome
import com.dbv.estuda.data.Usuario
import com.dbv.estuda.data.UsuarioLogado
import com.dbv.estuda.data.capturar
import com.dbv.estuda.data.mensagemAmigavel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Média das notas, ou null se ainda não há tentativas. */
private fun List<TentativaComNome>.media(): Double? =
    if (isEmpty()) null else map { it.tentativa.nota }.average()

// ---------------- Início do desbravador ----------------

data class EstadoInicio(
    val provas: List<ProvaParaAluno> = emptyList(),
    val ultimas: List<TentativaComNome> = emptyList(),
    val media: Double? = null,
    val tentativas: Int = 0,
    val provasAprovadas: Int = 0,
)

class InicioViewModel(repo: Repositorio, usuario: UsuarioLogado) : ViewModel() {
    /** Junta as duas consultas do Room num estado só; recalcula sempre que uma delas muda. */
    val estado: StateFlow<EstadoInicio> = combine(
        repo.provas.provasDoAluno(usuario.clube, usuario.id),
        repo.desempenho.historico(usuario.id),
    ) { provas, historico ->
        EstadoInicio(
            provas = provas,
            ultimas = historico.take(5),
            media = historico.media(),
            tentativas = historico.size,
            provasAprovadas = historico.count { it.tentativa.modo == Modo.PROVA && it.tentativa.aprovado },
        )
    }.comoEstado(viewModelScope, EstadoInicio())
}

// ---------------- Catálogo de especialidades (busca + filtro) ----------------

data class EstadoCatalogo(
    val lista: List<EspecialidadeResumo> = emptyList(),
    val areasPresentes: List<String> = emptyList(),
)

class CatalogoViewModel(repo: Repositorio) : ViewModel() {
    /*
     * Texto de busca e área ficam em mutableStateOf (e não em StateFlow) porque estão ligados
     * a um TextField: assim a digitação é atualizada na hora, sem o cursor "pular".
     * snapshotFlow transforma esse estado do Compose em Flow para usar no combine.
     */
    var busca by mutableStateOf("")
        private set
    var area by mutableStateOf(TODAS)
        private set

    fun mudarBusca(texto: String) { busca = texto }
    fun mudarArea(a: String) { area = a }

    val estado: StateFlow<EstadoCatalogo> = combine(
        repo.conteudo.especialidades(),
        snapshotFlow { busca },
        snapshotFlow { area },
    ) { todas, texto, areaEscolhida ->
        val chave = Repositorio.normalizar(texto)
        EstadoCatalogo(
            lista = todas.filter { e ->
                (areaEscolhida == TODAS || e.area == areaEscolhida) &&
                    (chave.isBlank() || Repositorio.normalizar(e.nome).contains(chave) || e.codigo.lowercase().contains(chave))
            },
            areasPresentes = todas.map { it.area }.distinct(),
        )
    }.comoEstado(viewModelScope, EstadoCatalogo())

    companion object { const val TODAS = "TODAS" }
}

// ---------------- Desempenho (do próprio desbravador ou visto pelo instrutor) ----------------

data class EstadoDesempenho(
    val usuario: Usuario? = null,
    val historico: List<TentativaComNome> = emptyList(),
    val porArea: List<MediaArea> = emptyList(),
    val media: Double? = null,
    /** % de acertos somando todas as tentativas; null sem dados. */
    val percentualAcertos: Int? = null,
    val provasFeitas: Int = 0,
    val provasAprovadas: Int = 0,
    val treinos: Int = 0,
    /** Notas das últimas 12 tentativas, da mais antiga para a mais nova (para o gráfico). */
    val evolucao: List<Double> = emptyList(),
    /** Melhor tentativa de cada especialidade, da maior nota para a menor. */
    val melhorPorEspecialidade: List<TentativaComNome> = emptyList(),
)

class DesempenhoViewModel(repo: Repositorio, usuarioId: Long) : ViewModel() {
    val estado: StateFlow<EstadoDesempenho> = combine(
        repo.usuarios.observar(usuarioId),
        repo.desempenho.historico(usuarioId),
        repo.desempenho.mediaPorArea(usuarioId),
    ) { usuario, historico, porArea ->
        val provas = historico.filter { it.tentativa.modo == Modo.PROVA }
        val acertos = historico.sumOf { it.tentativa.acertos }
        val total = historico.sumOf { it.tentativa.total }
        EstadoDesempenho(
            usuario = usuario,
            historico = historico,
            porArea = porArea,
            media = historico.media(),
            percentualAcertos = if (total > 0) acertos * 100 / total else null,
            provasFeitas = provas.size,
            provasAprovadas = provas.count { it.tentativa.aprovado },
            treinos = historico.count { it.tentativa.modo == Modo.TREINO },
            evolucao = historico.take(12).reversed().map { it.tentativa.nota },
            melhorPorEspecialidade = historico.groupBy { it.tentativa.especialidadeCodigo }
                .map { (_, lista) -> lista.maxBy { it.tentativa.nota } }
                .sortedByDescending { it.tentativa.nota },
        )
    }.comoEstado(viewModelScope, EstadoDesempenho())
}

// ---------------- Detalhe da especialidade ----------------

data class EstadoEspecialidade(
    val carregando: Boolean = true,
    val especialidade: Especialidade? = null,
    val qtdPerguntas: Int = 0,
    val minhas: List<TentativaComNome> = emptyList(),
) {
    val melhorNota: Double? get() = minhas.maxOfOrNull { it.tentativa.nota }
}

class EspecialidadeViewModel(repo: Repositorio, codigo: String, usuarioId: Long) : ViewModel() {
    val estado: StateFlow<EstadoEspecialidade> = combine(
        repo.conteudo.observarEspecialidade(codigo),
        repo.conteudo.perguntas(codigo),
        repo.desempenho.historico(usuarioId),
    ) { esp, perguntas, historico ->
        EstadoEspecialidade(
            carregando = false,
            especialidade = esp,
            qtdPerguntas = perguntas.size,
            minhas = historico.filter { it.tentativa.especialidadeCodigo == codigo },
        )
    }.comoEstado(viewModelScope, EstadoEspecialidade())
}

// ---------------- Resultado de uma tentativa ----------------

data class EstadoResultado(
    val carregando: Boolean = true,
    val tentativa: TentativaComNome? = null,
    val respostas: List<RespostaDetalhe> = emptyList(),
    val erro: String? = null,
    /** Só quem fez o treino vê o botão "Treinar de novo" (o instrutor também abre resultados). */
    val podeTreinarDeNovo: Boolean = false,
)

class ResultadoViewModel(
    private val repo: Repositorio,
    private val tentativaId: Long,
    private val usuarioLogadoId: Long?,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoResultado())
    val estado: StateFlow<EstadoResultado> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            // Resultado não muda depois de gravado, então basta ler uma vez (sem Flow).
            capturar { repo.desempenho.tentativa(tentativaId) to repo.desempenho.respostas(tentativaId) }
                .onSuccess { (t, r) ->
                    _estado.value = EstadoResultado(
                        carregando = false, tentativa = t, respostas = r,
                        erro = if (t == null) "Tentativa não encontrada." else null,
                        podeTreinarDeNovo = t != null && t.tentativa.modo == Modo.TREINO &&
                            t.tentativa.usuarioId == usuarioLogadoId,
                    )
                }
                .onFailure { e -> _estado.value = EstadoResultado(carregando = false, erro = mensagemAmigavel(e)) }
        }
    }
}
