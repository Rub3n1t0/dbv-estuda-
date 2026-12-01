@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.dbv.estuda.ui.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dbv.estuda.data.nomeArea
import com.dbv.estuda.ui.comum.BarraTopo
import com.dbv.estuda.ui.comum.Carregando
import com.dbv.estuda.ui.comum.Insignia
import com.dbv.estuda.ui.comum.Titulo
import com.dbv.estuda.ui.comum.Vazio
import com.dbv.estuda.ui.comum.fmtNota
import com.dbv.estuda.ui.theme.AzulClaro
import com.dbv.estuda.ui.theme.Cinza
import com.dbv.estuda.ui.theme.corDaNota
import com.dbv.estuda.ui.viewmodel.EspecialidadeViewModel
import com.dbv.estuda.ui.viewmodel.viewModelDoApp
import kotlinx.coroutines.launch
import java.net.URLEncoder

/** Detalhe da especialidade para o desbravador: descrição, link dos requisitos e treino. */
@Composable
fun TelaEspecialidade(codigo: String, aoVoltar: () -> Unit, treinar: (String, Int) -> Unit, abrirResultado: (Long) -> Unit) {
    val vm = viewModelDoApp(chave = codigo) { c ->
        EspecialidadeViewModel(c.repo, codigo, usuarioId = c.sessao.atual.value?.id ?: -1)
    }
    val estado by vm.estado.collectAsState()
    val minhas = estado.minhas
    var qtd by rememberSaveable { mutableIntStateOf(10) }
    val uri = LocalUriHandler.current
    val snackbar = remember { SnackbarHostState() }
    val escopo = rememberCoroutineScope()

    Scaffold(
        topBar = { BarraTopo(estado.especialidade?.nome ?: "Especialidade", aoVoltar) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (estado.carregando) { Column(Modifier.padding(pad)) { Carregando() }; return@Scaffold }
        val e = estado.especialidade ?: run {
            Column(Modifier.padding(pad)) { Vazio("Especialidade não encontrada.") }; return@Scaffold
        }
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Insignia(e.codigo, e.area, 64.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(e.nome, style = MaterialTheme.typography.headlineSmall)
                        Text("${e.codigo} · ${nomeArea(e.area)} · nível ${e.nivel}", color = Cinza)
                    }
                }
            }
            if (e.descricao.isNotBlank()) item { Text(e.descricao) }
            item {
                OutlinedButton(onClick = {
                    val link = "https://mda.wiki.br/index.php?search=" + URLEncoder.encode("Especialidade de ${e.nome}", "UTF-8")
                    // openUri lança exceção se o aparelho não tiver navegador; sem o try o app fecharia.
                    try {
                        uri.openUri(link)
                    } catch (ex: Exception) {
                        escopo.launch { snackbar.showSnackbar("Nenhum navegador disponível para abrir o link.") }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Ver requisitos oficiais no MDA Wiki") }
            }
            item {
                Surface(color = AzulClaro, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Treinar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${estado.qtdPerguntas} perguntas no banco. No treino você vê a resposta certa e a explicação depois de cada pergunta.",
                            style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 20, 0).forEach { n ->
                                FilterChip(qtd == n, { qtd = n }, label = { Text(if (n == 0) "Todas" else "$n") })
                            }
                        }
                        Button(onClick = { treinar(codigo, qtd) }, enabled = estado.qtdPerguntas > 0,
                            modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Começar treino") }
                    }
                }
            }
            item { Titulo("Minhas tentativas nesta especialidade") }
            if (minhas.isEmpty()) item { Vazio("Nenhuma ainda.") }
            else item {
                val melhor = estado.melhorNota ?: 0.0
                Text("Melhor nota: ${fmtNota(melhor)}", color = corDaNota(melhor), fontWeight = FontWeight.Bold)
            }
            items(minhas, key = { it.tentativa.id }) { t -> LinhaTentativa(t) { abrirResultado(t.tentativa.id) } }
        }
    }
}
