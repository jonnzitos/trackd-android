# Trackd

**Seu backlog de mídias, direto na tela inicial.**

[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![No AndroidX](https://img.shields.io/badge/AndroidX-none-161618)](#arquitetura)
[![Release APK](https://img.shields.io/badge/release%20APK-~96%20KB-F2F2F2)](#como-compilar)
[![License](https://img.shields.io/badge/license-MIT-blue)](LICENSE)

**Português (BR) · [English](README.en.md)**

Trackd é um app Android nativo e **100% offline** para acompanhar o que você está consumindo
agora — livros, jogos e séries — com um **widget interativo de tela inicial**
para ajustar o progresso sem abrir o app.

---

## Sumário

- [Destaques](#destaques)
- [Funcionalidades](#funcionalidades)
  - [App](#app)
  - [Regras de progresso](#regras-de-progresso)
  - [Widget](#widget)
  - [Personalização por widget](#personalização-por-widget)
  - [Idiomas](#idiomas)
- [Privacidade e leveza](#privacidade-e-leveza)
- [Arquitetura](#arquitetura)
- [Estrutura do repositório](#estrutura-do-repositório)
- [Como compilar](#como-compilar)
- [Testes e qualidade](#testes-e-qualidade)
- [Instalação e assinatura](#instalação-e-assinatura)
- [Limitações conhecidas](#limitações-conhecidas)
- [Licença](#licença)

---

## Destaques

- **Offline de verdade**: sem login, nuvem, anúncios, APIs ou permissão de internet.
- **Sem dependências em runtime**: só Kotlin + SDK do Android (Views/XML, `SQLiteOpenHelper`,
  `SharedPreferences`, `RemoteViews`). Sem AndroidX, Compose, Room, Hilt ou Coil.
- **Widget interativo e adaptativo**: 1 coluna com linhas completas ou 2 a 4 colunas em grade
  compacta priorizando capas, além de resumo por categoria, com botões `−/+` que gravam direto
  no banco.
- **Personalização por widget**: 6 estilos prontos, cor de fundo e destaque, transparência e
  tom do texto, com prévia ao vivo.
- **Visual escuro**: app em cinza/preto com texto branco e ícone adaptativo nas mesmas cores.
- **Leve**: APK release com R8 em torno de **96 KB**.
- **Bilíngue**: português (padrão) e inglês.

## Funcionalidades

### App

- **Ativos / Backlog / Concluídos**: três filtros na tela principal com lista de capas, título,
  subtítulo (categoria + progresso) e barra de progresso.
- **Catálogo manual**: título, categoria (3 fixas), unidade de progresso, total, progresso
  atual, passo dos botões `−/+` e capa opcional.
- **Categorias**: Livros (`páginas`), Jogos (`minutos`) e Séries (`episódios`). Também é
  possível usar `porcentagem` em qualquer uma.
- **Migração da v1.0.0**: ao atualizar, itens das antigas categorias Filmes e Podcasts são
  excluídos do banco (banco v2) junto com suas capas.
- **Capas**: imagem escolhida da galeria pelo seletor do sistema (sem permissão de
  armazenamento), recortada em 3:4 e salva como PNG 384×512 com cantos arredondados em
  `filesDir/covers`. Sem capa, o app gera um marcador com a inicial do título e a cor da
  categoria.
- **Ações de status**: iniciar agora, concluir, voltar ao backlog, reabrir no backlog
  (progresso 0) e excluir (remove também a capa).

### Regras de progresso

| Regra | Comportamento |
|---|---|
| Limite de ativos | No máximo **4**. Ao criar ou iniciar um 5º item, ele vai para o backlog e o app avisa. |
| Percentual | Arredondado para **baixo**; só chega a 100% quando `atual >= total`. |
| Botões `−/+` | Aplicam o passo do item (`atual ± passo`), sempre limitado entre `0` e o total. |
| 100% | O item **continua ativo** até você tocar em “Concluir”. |
| Reabrir | Volta para o backlog com progresso `0`. |

As regras ficam em `ProgressRules`, uma classe sem dependências do Android, coberta por testes
JVM.

### Widget

- Mostra a contagem de ativos, estado vazio e um rodapé com a contagem de ativos por categoria
  (Livros, Jogos e Séries).
- **Layout responsivo** (`WidgetRenderer.planFor`):
  - **1 coluna**: linhas completas com capa, título, subtítulo, barra e botões `−/+`.
  - **2 a 4 colunas**: grade compacta em que a **capa é a protagonista**; o título some em
    colunas estreitas, a barra vira uma versão fina ao lado da porcentagem e, em células mais
    estreitas ainda, fica só a porcentagem. O cabeçalho é ocultado quando isso libera espaço
    para mais uma linha da grade (ex.: os 4 ativos em 2×2 num widget 2×2).
  - O rodapé só aparece quando sobra altura; o contador sempre mostra o total de ativos.
- **Adaptativo**: colunas, linhas, cabeçalho e rodapé dependem da largura e da altura
  disponíveis (redimensionável na horizontal e na vertical). Em tamanho desconhecido mostra
  todos os itens em 1 coluna.
- **Interativo sem abrir o app**:
  - `−/+` ajustam o progresso direto no SQLite e atualizam o widget;
  - tocar na linha ou na célula abre o formulário daquele item;
  - `+` abre o cadastro rápido e a paleta abre a personalização daquele widget (quando o
    cabeçalho está visível).
- **Multi-widget**: cada widget tem sua própria configuração, identificada pelo `appWidgetId`.

### Personalização por widget

Configuração salva por `appWidgetId` em `SharedPreferences`:

- **6 estilos prontos**:

  | Estilo | Fundo | Destaque |
  |---|---|---|
  | Vinho (padrão) | `#4B1018` | `#F6C6C0` |
  | Grafite | `#1E1F22` | `#9AD1FF` |
  | Azul | `#10233F` | `#8FC7FF` |
  | Verde | `#173327` | `#A8E6B8` |
  | Rosé | `#F3D7D6` | `#9C3D58` |
  | Papel | `#F3EFE7` | `#2F5D50` |

- **Cor de fundo e de destaque**: atalhos de cores + seletor HSV com campo hexadecimal próprio.
- **Transparência**: de 0% a 100%, aplicada só como alfa (sem blur).
- **Texto**: Automático (contraste calculado), Claro ou Escuro.
- **Prévia ao vivo**: a tela de configuração renderiza o widget com o mesmo `WidgetRenderer`
  do widget real; se ainda não houver itens ativos, usa itens de exemplo.

### Idiomas

- Todo texto visível (app e widget) vem de recursos de string.
- **Português (pt-BR)** é o padrão em `app/src/main/res/values/strings.xml`.
- **Inglês** fica em `app/src/main/res/values-en/strings.xml`.
- O sistema escolhe pelo idioma do aparelho; qualquer outro idioma cai no português.
- Ao mudar o idioma do sistema, o widget é re-renderizado (`ACTION_LOCALE_CHANGED`).
- Para adicionar um idioma, crie `app/src/main/res/values-<código>/strings.xml` com as
  mesmas 110 chaves.

## Privacidade e leveza

| Item | Configuração |
|---|---|
| Permissões | Nenhuma — nem `INTERNET` |
| Backup em nuvem | Desligado (`allowBackup=false`, `fullBackupContent=false`) |
| Transferência entre aparelhos | Bloqueada via `res/xml/data_extraction_rules.xml` |
| Conta / login | Inexistente |
| Bibliotecas em runtime | Nenhuma além da Kotlin stdlib |
| Dados | SQLite local (`trackd.db`), capas em `filesDir/covers`, preferências locais |

## Arquitetura

```
┌──────────────────────────────┐        ┌──────────────────────────────┐
│ Activities / Widget receivers│        │ WidgetConfigActivity         │
│ MainActivity, ItemFormActivity│       │ (prévia ao vivo + tema)      │
└──────────────┬───────────────┘        └──────────────┬───────────────┘
               │                                        │
               ▼                                        ▼
        ┌──────────────────────────────────────────────────────┐
        │                    AppGraph (TrackdApp)              │
        │   ExecutorService único ("trackd-io") + Handler main │
        │   repository · coverStore                            │
        └──────────────┬───────────────────────┬───────────────┘
                       │                       │
                       ▼                       ▼
            ┌─────────────────────┐   ┌──────────────────┐
            │  TrackdRepository   │   │    CoverStore    │
            │  fonte única de     │   │ PNGs 3:4, LRU,   │
            │  escrita            │   │ placeholders     │
            └──────────┬──────────┘   └──────────────────┘
                       │
          ┌────────────┴────────────┐
          ▼                         ▼
  ┌───────────────┐       ┌────────────────────┐
  │ TrackdDbHelper│       │   WidgetUpdater    │
  │  SQLite       │       │        │           │
  └───────────────┘       │        ▼           │
                          │  WidgetRenderer    │
                          │  WidgetBitmaps     │
                          │  WidgetConfigStore │
                          │        │           │
                          │        ▼           │
                          │  RemoteViews       │
                          └────────────────────┘
```

**Decisões de projeto**

- **Stack mínima**: Kotlin 2.0.21, AGP 8.7.3, Gradle 8.9, `compileSdk`/`targetSdk` 35,
  `minSdk` 26, Java 17. Sem AndroidX — inclusive rotação e edge-to-edge são tratados com APIs
  do SDK (`Ui.edgeToEdge`).
- **Fonte única de escrita**: todo o CRUD passa por `TrackdRepository`, que roda na thread de
  IO única e dispara a atualização dos widgets após cada mudança.
- **Widget sem XML complexo**: fundo, tiles, botões, círculos e barra de progresso são bitmaps
  pequenos gerados por `WidgetBitmaps`; linhas e grades são adicionadas dinamicamente com
  `removeAllViews`/`addView` (`widget_row.xml` em 1 coluna, `widget_grid_row.xml` com 4 células
  fixas em 2–4 colunas). As capas usam 120×160 px nas linhas e 84×112 px na grade.
- **Textos do widget em `dp`**: as alturas de linha (50 dp), grade (44 dp) e rodapé (38 dp) são
  fixas; usar `dp` evita corte quando o usuário aumenta a fonte do sistema.
- **Tema do app**: paleta em `values/colors.xml` (quase preto/cinza com texto branco) e o mesmo
  esquema no ícone adaptativo. O widget mantém seus próprios presets personalizáveis.
- **Tema por widget**: `WidgetTheme.kt` concentra presets e a matemática de cor/contraste
  (`ThemeResolver`), usada tanto no widget quanto na prévia.
- **R8 + shrinkResources** no release remove o que não é usado.

## Estrutura do repositório

```text
.
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/jonn/trackd/
│       │   │   ├── TrackdApp.kt              Application + AppGraph (IO única, repositório)
│       │   │   ├── data/
│       │   │   │   ├── Models.kt             MediaItem, categorias, unidades, status, ações
│       │   │   │   ├── ProgressRules.kt      Percentual, passo, subtítulo e validação
│       │   │   │   ├── TrackdDbHelper.kt     SQLite (tabela items, migração v1→v2)
│       │   │   │   ├── TrackdRepository.kt   CRUD + regras de status + update dos widgets
│       │   │   │   └── CoverStore.kt         Capas 3:4 em PNG, placeholders e cache LRU
│       │   │   ├── theme/
│       │   │   │   └── WidgetTheme.kt        Presets e matemática de cor/contraste
│       │   │   ├── ui/
│       │   │   │   ├── MainActivity.kt       Lista + filtros + botão flutuante +
│       │   │   │   ├── MediaListAdapter.kt   ListView com capas assíncronas
│       │   │   │   ├── ItemFormActivity.kt   Cadastro/edição, capa, ações e exclusão
│       │   │   │   ├── WidgetConfigActivity.kt  Personalização com prévia ao vivo
│       │   │   │   ├── ColorPickerDialog.kt  Seletor de cor HSV + hexadecimal
│       │   │   │   ├── ItemText.kt           Textos localizados de itens e erros
│       │   │   │   └── Ui.kt                 Edge-to-edge manual com insets
│       │   │   └── widget/
│       │   │       ├── TrackdWidgetProvider.kt  AppWidgetProvider (update, resize, idioma)
│       │   │       ├── WidgetActionReceiver.kt  Cliques −/+ (exported=false)
│       │   │       ├── WidgetRenderer.kt     Monta o RemoteViews (widget e prévia)
│       │   │       ├── WidgetBitmaps.kt      Bitmaps de fundo, tiles, barra e botões
│       │   │       ├── WidgetUpdater.kt      Atualiza todos os widgets na thread de IO
│       │   │       └── WidgetConfigStore.kt  Tema por appWidgetId (JSON em prefs)
│       │   └── res/
│       │       ├── drawable/                 Fundos, ícones vetoriais, ícone adaptativo
│       │       ├── layout/                   Telas, linhas, grade, diálogo e layouts do widget
│       │       ├── mipmap-anydpi-v26/        Ícone adaptativo + monocromático
│       │       ├── values/                   Cores, estilos e strings em português
│       │       ├── values-en/                Strings em inglês
│       │       └── xml/                      trackd_widget_info + data_extraction_rules
│       └── test/java/com/jonn/trackd/
│           ├── ProgressRulesTest.kt
│           ├── WidgetThemeTest.kt
│           └── WidgetRendererLayoutTest.kt
├── gradle/wrapper/                           Gradle 8.9
├── build.gradle.kts                          Plugins (AGP 8.7.3, Kotlin 2.0.21)
├── settings.gradle.kts                       rootProject = "Trackd"
├── gradle.properties
├── .gitattributes / .gitignore
├── LICENSE                                   MIT
├── README.md                                 Este arquivo (pt-BR)
└── README.en.md                              English README
```

## Como compilar

**Requisitos**

- JDK 17
- Android SDK com `platforms;android-35` e `build-tools;35.0.0`
- O caminho do SDK é lido de `local.properties` (não versionado):
  `sdk.dir=C\:\\Users\\<usuario>\\AppData\\Local\\Android\\Sdk`

**Comandos**

```powershell
# Windows (PowerShell) — ajuste os caminhos se necessário
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot'

.\gradlew.bat assembleDebug          # APK de teste instalável
.\gradlew.bat testDebugUnitTest      # testes JVM
.\gradlew.bat assembleRelease        # release com R8 + shrinkResources
.\gradlew.bat lintDebug              # relatório de lint
```

No Linux/macOS use `./gradlew` com os mesmos nomes de tarefa.

**Saídas**

| Variante | Arquivo | Tamanho aproximado | Observação |
|---|---|---|---|
| Debug | `app/build/outputs/apk/debug/app-debug.apk` | ~1,0 MB | Assinado com a chave de debug; instalável |
| Release | `app/build/outputs/apk/release/app-release-unsigned.apk` | ~96 KB | **Não assinado**; precisa assinar para instalar |

> O release é pequeno porque não há dependências além da Kotlin stdlib e o R8 remove o que
> não é usado. O `local.properties` e as pastas de build estão no `.gitignore`.

## Testes e qualidade

**20 testes JVM** (JUnit 4), todos passando:

| Suíte | Testes | Cobertura |
|---|---|---|
| `ProgressRulesTest` | 6 | Percentual com piso e exceção em 100%, passo limitado, duração, subtítulos por unidade em pt e en, validação com erros específicos |
| `WidgetThemeTest` | 6 | Contraste automático de texto, transparência, tom manual, cor sobre destaque, funções de cor |
| `WidgetRendererLayoutTest` | 8 | Colunas 1–4, cabeçalho compacto em grade apertada, rodapé, corte de título/barra por largura da célula |

- `lintDebug`: **0 erros** (os avisos restantes são cosméticos — textos fixos em pt-BR,
  sugestões de performance e atributos de API 31+).
- `ProgressRules` é Kotlin puro, sem APIs do Android, para rodar direto na JVM.
- O APK release foi inspecionado com `aapt2`/`dexdump`: sem permissões, componentes mantidos
  pelo R8, `onReceive`/`onUpdate`/`onCreate` presentes e locales `pt` + `en`.

## Instalação e assinatura

**Debug** (já assinado):

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

**Release**: o APK gerado é não assinado. Assine com sua chave antes de instalar:

```powershell
$bt = "$env:ANDROID_HOME\build-tools\35.0.0"
& "$bt\zipalign.exe" -p -f 4 app-release-unsigned.apk app-release-aligned.apk
& "$bt\apksigner.bat" sign --ks minha-chave.jks --out app-release.apk app-release-aligned.apk
adb install -r app-release.apk
```

Para gerar um APK release já assinado pelo Gradle, configure `signingConfigs` em
`app/build.gradle.kts` (não versione o `.jks` nem as senhas).

## Limitações conhecidas

- **Não validado em aparelho/emulador neste ambiente**: não havia dispositivo conectado nem
  emulador instalado. Foram verificados build debug/release, testes JVM, lint e inspeção do
  APK. Vale testar manualmente em um aparelho real: adicionar/redimensionar o widget no
  launcher, cliques `−/+`, seletor de capa e seletor de cor.
- Itens das categorias Filmes e Podcasts criados na v1.0.0 são excluídos ao atualizar para a
  v1.0.1 (sem backup, por escolha de privacidade).
- O formulário preserva o que foi digitado ao girar a tela (`configChanges`); se o processo
  for encerrado em segundo plano, edições não salvas são perdidas.
- A interface está somente em português (pt-BR) e inglês (en).
- A capa vem apenas da galeria (recorte central 3:4), sem busca online.
- Não há exportação/importação de dados nem backup — por escolha de privacidade.
- O seletor de cor próprio usa HSV + hexadecimal (sem paleta de terceiros).

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE).
