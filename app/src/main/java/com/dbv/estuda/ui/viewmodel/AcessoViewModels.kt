package com.dbv.estuda.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dbv.estuda.data.Repositorio
import com.dbv.estuda.data.Sessao
import com.dbv.estuda.data.Usuario
import com.dbv.estuda.data.capturar
import com.dbv.estuda.data.mensagemAmigavel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado das telas de login e cadastro. [usuario] != null significa "entrou, pode navegar". */
data class EstadoAcesso(
    val processando: Boolean = false,
    val erro: String? = null,
    val usuario: Usuario? = null,
)

class LoginViewModel(private val repo: Repositorio, private val sessao: Sessao) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoAcesso())
    val estado: StateFlow<EstadoAcesso> = _estado.asStateFlow()

    fun entrar(nome: String, senha: String) {
        if (_estado.value.processando) return
        _estado.update { it.copy(processando = true, erro = null) }
        viewModelScope.launch {
            capturar { repo.entrar(nome, senha) }
                .onSuccess { u ->
                    if (u == null) {
                        _estado.update { it.copy(processando = false, erro = "Nome ou senha incorretos.") }
                    } else {
                        sessao.entrar(u)
                        _estado.update { it.copy(processando = false, usuario = u) }
                    }
                }
                .onFailure { e -> _estado.update { it.copy(processando = false, erro = mensagemAmigavel(e)) } }
        }
    }

    fun limparErro() = _estado.update { it.copy(erro = null) }
}

class CadastroViewModel(private val repo: Repositorio, private val sessao: Sessao) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoAcesso())
    val estado: StateFlow<EstadoAcesso> = _estado.asStateFlow()

    /** Clubes já cadastrados, para sugerir na tela. */
    val clubes: StateFlow<List<String>> = repo.usuarios.clubes().comoEstado(viewModelScope, emptyList())

    fun cadastrar(nome: String, senha: String, papel: String, clube: String, classe: String?) {
        if (_estado.value.processando) return
        _estado.update { it.copy(processando = true, erro = null) }
        viewModelScope.launch {
            // As regras (nome mínimo, senha mínima, nome repetido) ficam no Repositorio,
            // que lança IllegalArgumentException com a mensagem pronta.
            capturar { repo.cadastrar(nome, senha, papel, clube, classe) }
                .onSuccess { u ->
                    sessao.entrar(u)
                    _estado.update { it.copy(processando = false, usuario = u) }
                }
                .onFailure { e -> _estado.update { it.copy(processando = false, erro = mensagemAmigavel(e)) } }
        }
    }
}
