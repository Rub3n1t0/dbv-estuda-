package com.dbv.estuda

import android.app.Application
import android.util.Log
import com.dbv.estuda.data.AppDatabase
import com.dbv.estuda.data.Repositorio
import com.dbv.estuda.data.Sessao
import com.dbv.estuda.data.capturar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Dependências compartilhadas pelo app inteiro (injeção de dependência manual). */
class AppContainer(app: Application) {
    val db = AppDatabase.obter(app)
    val repo = Repositorio(db)
    val sessao = Sessao(app)
}

class DbvApp : Application() {
    lateinit var container: AppContainer
        private set

    val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        escopo.launch {
            // Uma exceção não tratada aqui fecharia o app logo na abertura.
            // Como a carga é feita numa transação, se falhar ela é refeita na próxima abertura.
            capturar { container.repo.semearSeNecessario(this@DbvApp) }
                .onFailure { Log.e("DbvApp", "Falha na carga inicial dos dados", it) }
        }
    }
}
