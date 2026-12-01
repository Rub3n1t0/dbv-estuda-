package com.dbv.estuda.ui.comum

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/** Uma aba da navegação principal. */
data class Aba(val titulo: String, val icone: ImageVector)

/** 600 dp é onde o Material 3 separa telas "compactas" (celular em pé) das "médias" (tablet, celular deitado). */
private const val LARGURA_MEDIA_DP = 600

/** Largura máxima do conteúdo: em tablet as listas não esticam de ponta a ponta. */
private val LARGURA_MAXIMA_CONTEUDO = 840.dp

/**
 * Estrutura das telas com abas (desbravador e instrutor).
 * - Tela estreita: NavigationBar embaixo.
 * - Tela larga: NavigationRail na lateral, que aproveita melhor o espaço horizontal.
 * Como LocalConfiguration muda ao girar o aparelho, a troca acontece sozinha na rotação.
 */
@Composable
fun EstruturaComAbas(
    abas: List<Aba>,
    selecionada: Int,
    aoSelecionar: (Int) -> Unit,
    topBar: @Composable () -> Unit,
    floatingActionButton: @Composable () -> Unit = {},
    conteudo: @Composable () -> Unit,
) {
    val larga = LocalConfiguration.current.screenWidthDp >= LARGURA_MEDIA_DP

    Scaffold(
        topBar = topBar,
        floatingActionButton = floatingActionButton,
        bottomBar = {
            if (!larga) NavigationBar {
                abas.forEachIndexed { i, aba ->
                    NavigationBarItem(i == selecionada, { aoSelecionar(i) }, { Icon(aba.icone, null) }, label = { Text(aba.titulo) })
                }
            }
        },
    ) { pad ->
        Row(Modifier.padding(pad).fillMaxSize()) {
            if (larga) NavigationRail {
                abas.forEachIndexed { i, aba ->
                    NavigationRailItem(i == selecionada, { aoSelecionar(i) }, { Icon(aba.icone, null) }, label = { Text(aba.titulo) })
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = LARGURA_MAXIMA_CONTEUDO).fillMaxSize()) { conteudo() }
            }
        }
    }
}
