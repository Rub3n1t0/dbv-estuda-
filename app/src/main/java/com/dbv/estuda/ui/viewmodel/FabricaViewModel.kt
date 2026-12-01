package com.dbv.estuda.ui.viewmodel

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.dbv.estuda.AppContainer
import com.dbv.estuda.ui.comum.container
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Cria (ou reaproveita) um ViewModel que precisa do [AppContainer] no construtor.
 *
 * O ViewModel fica guardado no "dono" atual (a entrada da pilha de navegação),
 * então sobrevive a rotação de tela e só é destruído quando a tela sai da pilha.
 * Por isso [criar] só é chamado na primeira vez.
 *
 * [chave] diferencia ViewModels da mesma classe no mesmo dono (ex.: um por usuário).
 */
@Composable
inline fun <reified VM : ViewModel> viewModelDoApp(
    chave: String? = null,
    crossinline criar: (AppContainer) -> VM,
): VM {
    val c = container()
    return viewModel(key = chave, factory = viewModelFactory { initializer { criar(c) } })
}

/**
 * Transforma um Flow do Room em StateFlow para a tela.
 * WhileSubscribed(5000): para de ouvir o banco 5 s depois que a tela some
 * (os 5 s evitam reiniciar a consulta numa simples rotação de tela).
 */
fun <T> Flow<T>.comoEstado(escopo: CoroutineScope, inicial: T): StateFlow<T> =
    stateIn(escopo, SharingStarted.WhileSubscribed(5_000), inicial)
