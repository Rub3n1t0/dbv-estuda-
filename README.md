Membros do Grupo (Kelly Dantas, Rubens, Iuji, Wesley)

# DBV Estuda+ (Android · Kotlin)

App de perguntas e respostas para Desbravadores: treinar especialidades, aplicar provas e acompanhar o desempenho. Visual baseado no protótipo [Prot_DBV](https://well-2003.github.io/Prot_DBV/) (azul `#0E2A47` e amarelo `#F5B700`).

## Capturas de tela

| Login | Início (versículo do dia) | Treino | Desempenho | Instrutor (tablet) |
|---|---|---|---|---|
| ![Login](docs/telas/login.png) | ![Início](docs/telas/inicio.png) | ![Treino](docs/telas/treino.png) | ![Desempenho](docs/telas/desempenho.png) | ![Instrutor](docs/telas/instrutor-tablet.png) |

## Tecnologias

- **Kotlin** + **Jetpack Compose** (Material 3)
- **Arquitetura MVVM**: um ViewModel por tela, estado exposto em `StateFlow`
- **Room** (SQLite): banco principal; os dados ficam no aparelho, inclusive sem internet
- **Ktor Client** (OkHttp) + **kotlinx.serialization**: consumo da API [bible-api.com](https://bible-api.com/) (versículo do dia)
- Navigation Compose, Coroutines/Flow
- `minSdk 24` (Android 7.0) · `targetSdk 35`

## Requisitos

- Android Studio Ladybug (2024.2) ou mais novo
- JDK 17 (o que vem com o Android Studio serve)
- Emulador ou celular com Android 7.0 ou mais novo
- Internet só para o versículo do dia; o resto funciona offline

## Como abrir e executar

1. Clone o repositório e abra a pasta no **Android Studio** em *File › Open*.
2. Espere o Gradle sincronizar (o wrapper baixa o Gradle 8.14.3 e as dependências).
3. Escolha um emulador ou celular e clique em ▶ **Run**.

Pela linha de comando: `./gradlew assembleDebug` gera `app/build/outputs/apk/debug/app-debug.apk`.

O Android Studio pode sugerir atualizar AGP, Kotlin e bibliotecas. **Não atualize o Kotlin sem atualizar o Ktor junto**: o Ktor 3.1.x combina com o Kotlin 2.1.

## Gerar o APK/AAB assinado

1. Crie a chave uma vez: *Build › Generate Signed App Bundle / APK › Create new…* e salve como `dbv-estuda.jks` na raiz do projeto.
2. Copie `keystore.properties.exemplo` para `keystore.properties` e preencha as senhas e o alias.
   (`keystore.properties` e `*.jks` estão no `.gitignore`: a senha não vai para o GitHub.)
3. Rode `./gradlew assembleRelease` (APK) ou `./gradlew bundleRelease` (AAB).
   Saída: `app/build/outputs/apk/release/app-release.apk` e `app/build/outputs/bundle/release/app-release.aab`.

Ícone em alta resolução (512×512): `app/src/main/ic_launcher-playstore.png`.

## Contas de demonstração

| Papel | Nome | Senha |
|---|---|---|
| Desbravadora | Ana Souza | `aguias2026` |
| Instrutor | Carlos Lima | `instrutor26` |
| Desbravadores | Pedro Henrique, Marina Costa, Júlia Santos | `dbv2026` |

Na primeira abertura o app carrega 14 especialidades com 131 perguntas, cria essas contas, uma prova aberta de Primeiros socorros e um histórico de tentativas para os gráficos aparecerem com dados.

## O que o app faz

**Desbravador**
- *Início*: versículo do dia (buscado na internet e guardado no banco para funcionar offline), provas abertas do clube, média geral e últimas atividades.
- *Especialidades*: catálogo com busca e filtro por área, link para os requisitos oficiais no MDA Wiki.
- *Treino*: escolhe 5, 10, 20 ou todas as perguntas; mostra certo/errado e a explicação depois de cada uma.
- *Prova*: perguntas fixas definidas pelo instrutor, alternativas embaralhadas, tempo limite opcional, uma entrega por pessoa.
- *Resultado*: nota de 0 a 10, aprovado/reprovado e revisão de todas as respostas.
- *Desempenho*: média, % de acertos, evolução das notas, média por área e melhor nota por especialidade.

**Instrutor**
- *Provas*: cria prova (especialidade, nº de perguntas, nota mínima, tempo), abre/fecha, vê notas da turma e % de acerto de cada pergunta (para ver o que a turma mais errou).
- *Turma*: lista dos desbravadores do clube com média e provas aprovadas; toque para ver o desempenho individual.
- *Perguntas*: banco de cada especialidade (criar, editar, excluir), nova especialidade, **importar** e **exportar JSON**.

## Arquitetura

```
UI (Compose)            ViewModel                 Dados
ui/telas/*.kt   ──>  ui/viewmodel/*.kt  ──>  data/Repositorio ──> Room (Daos)
  observa StateFlow     regras + estado     data/VersiculoRepositorio ──> Room (cache)
  chama funções         corrotinas                                 └──> data/remoto/BibliaApi (Ktor)
```

- As telas só desenham o estado e repassam cliques; não acessam o banco nem abrem corrotinas para gravar.
- Cada ViewModel junta os `Flow` do Room com `combine` e expõe um `StateFlow` com o estado da tela.
- `AppContainer` (em `DbvApp.kt`) cria banco, repositórios e o `HttpClient` uma vez só; `viewModelDoApp { }` entrega isso aos ViewModels.

## Tratamento de erros

- `capturar { }` (em `data/Erros.kt`) envolve as operações dos ViewModels; a falha vira mensagem na tela em vez de fechar o app.
- Rede: timeout, sem internet, HTTP 4xx/5xx e JSON inesperado viram mensagens diferentes (`VersiculoRepositorio.mensagemDeRede`). Sem internet, o card mostra o último versículo salvo.
- Entradas inválidas (cadastro, nova prova, editor de pergunta, importação de JSON) mostram o motivo na tela.
- Se a entrega de uma prova falhar ao gravar, as respostas não se perdem e dá para tentar de novo.

## Banco de dados

```
usuarios ─┐
          └─< tentativas ─< respostas >─ perguntas >─ especialidades
provas ─< prova_perguntas >─ perguntas          provas >─ especialidades
```

- Perguntas excluídas ficam inativas, e uma pergunta já respondida que é editada vira uma nova versão. Assim o histórico e as revisões continuam corretos.
- A senha é guardada como hash SHA-256.
- Tabela `versiculo`: cache do último versículo baixado (uma linha só). Entrou na versão 2 do banco, com `Migration(1, 2)`; quem já tinha o app não perde dados.
- Arquivo: `dbv_estuda.db` (ver em *App Inspection › Database Inspector* no Android Studio).

## Adicionar perguntas por JSON

Use a aba **Perguntas › Importar JSON** do instrutor. Mesmo formato de `app/src/main/assets/perguntas.json`:

```json
{
  "especialidades": [
    {
      "codigo": "AR-024",
      "nome": "Vida silvestre",
      "area": "AR",
      "nivel": 2,
      "descricao": "Opcional",
      "perguntas": [
        {
          "enunciado": "Texto da pergunta?",
          "opcoes": ["A", "B", "C", "D"],
          "correta": 1,
          "explicacao": "Aparece no treino e na revisão."
        }
      ]
    }
  ]
}
```

- `correta` é o índice da alternativa certa, começando em **0**.
- Aceita de 2 a 6 alternativas.
- Perguntas com o mesmo enunciado na mesma especialidade são ignoradas, então dá para importar o mesmo arquivo de novo sem duplicar.
- Áreas: `ID` Ideais, `AD` ADRA, `HM` Artes e Habilidades Manuais, `AA` Agrícolas, `AM` Missionárias, `AM-EB` Estudos Bíblicos, `AP` Profissionais, `AR` Recreativas, `CS` Ciência e Saúde, `EN` Estudo da Natureza, `HD` Domésticas, `ME` Mestrados.

As perguntas iniciais foram escritas a partir dos temas de cada especialidade. Vale um instrutor revisar e completar com os requisitos oficiais do [MDA Wiki](https://mda.wiki.br/).

## Estrutura

```
app/src/main/java/com/dbv/estuda/
├── DbvApp.kt              # Application + AppContainer (banco, repositórios, HttpClient)
├── MainActivity.kt        # NavHost: navegação entre telas
├── data/
│   ├── Entidades.kt       # Tabelas Room e resultados de consultas
│   ├── Daos.kt            # Consultas (inclui relatórios de desempenho)
│   ├── AppDatabase.kt     # Banco Room (versão 2) e migração
│   ├── Repositorio.kt     # Login, provas, notas, importar/exportar, dados demo
│   ├── VersiculoRepositorio.kt  # API + cache, tradução dos erros de rede
│   ├── Erros.kt           # capturar { } e mensagens de erro para o usuário
│   ├── Sessao.kt          # Usuário logado (SharedPreferences)
│   └── remoto/
│       ├── ClienteHttp.kt # HttpClient do Ktor (timeout, JSON, expectSuccess)
│       └── BibliaApi.kt   # Serviço da bible-api.com e DTOs
└── ui/
    ├── theme/Tema.kt
    ├── comum/             # Componentes, gráficos, EstruturaComAbas (bottom bar / rail)
    ├── viewmodel/         # Um ViewModel por tela + fábrica viewModelDoApp
    └── telas/             # Acesso, Desbravador, Especialidade, Quiz, Instrutor
```

## Próximos passos possíveis

- Sincronizar entre aparelhos (Firebase/Firestore ou um backend próprio): hoje cada aparelho tem seu próprio banco. Exportar/importar JSON serve para compartilhar o banco de perguntas.
- Lições de estudo por especialidade e as seis etapas do protótipo (planejamento → investidura).
- Papéis de secretaria e diretoria do protótipo.
