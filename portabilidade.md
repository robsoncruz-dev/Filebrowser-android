# Filebrowser Android — Planejamento de Portabilidade

## 1. Visão Geral
O objetivo é portar o **Filebrowser** (originalmente um launcher Spotlight rápido para PDFs no Linux) para o ecossistema Android. A essência do aplicativo permanece a mesma: **encontrar e abrir PDFs de forma instantânea**, suportando arquivos locais e em nuvem, com uma interface minimalista.

## 2. Adaptação de Funcionalidades

| Funcionalidade (Linux) | Adaptação para Android | Justificativa / Abordagem |
| :--- | :--- | :--- |
| **Atalho de Teclado Global** | **Widget e Quick Settings Tile** | No Android, atalhos de teclado não são o foco. Um Widget na tela inicial (estilo barra do Google) e um Tile nas Configurações Rápidas simulam a experiência de invocação rápida de 1 toque do Spotlight. |
| **Interface Flutuante (GTK 4)** | **Jetpack Compose (Tela Cheia / Bottom Sheet)** | A interface será nativa, construída com Kotlin e Jetpack Compose, priorizando a barra de busca no topo e os resultados roláveis logo abaixo. O teclado virtual deve abrir automaticamente. |
| **Indexação Local (`os.walk`)** | **MediaStore API** | Utilização da API MediaStore (`IS_PENDING = 0`, `MIME_TYPE = 'application/pdf'`) para consultar PDFs de  forma quase **instantânea**, terceirizando a indexação ao próprio SO para altíssimo desempenho, sem precisar varrer pastas recursivamente através da árvore de arquivos. |
| **Banco de Dados (SQLite puro)** | **Room Database** | Mantido para cache rápido de metadados, buscas com texto (FTS - Full Text Search se necessário) e para salvar resultados de provedores externos via SAF, com suporte nativo a fluxos reativos (`Flow`) do Kotlin. |
| **Indexação Assíncrona (Threads)** | **Coroutines & WorkManager** | Consultas à MediaStore respondem em milissegundos via Coroutines. O WorkManager será usado para sincronização periódica apenas em pastas específicas concedidas via SAF, operando nos padrões de restrição de bateria do Android. |
| **Abrir PDF (`zathura`)** | **`Intent.ACTION_VIEW` (`application/pdf`)** | O sistema universal de Intents delegará a abertura para o leitor preferido (Drive PDF Viewer, Adobe, etc.), concedendo a permissão `FLAG_GRANT_READ_URI_PERMISSION`. |
| **Nuvem (rclone)** | **Storage Access Framework (SAF) / Document Providers** | Esquece a integração manual de APIs. Aplicativos de nuvem (Drive, OneDrive, Dropbox, Nextcloud) expõem provedores SAF para o SO. O usuário seleciona a pasta da nuvem via `ACTION_OPEN_DOCUMENT_TREE`, e utilizamos `DocumentFile` para indexar esses arquivos. A própria aplicação da nuvem gerencia cache, credenciais e downloads sob demanda (ao abrir a URI com `ACTION_VIEW`), maximizando estabilidade e **delegando totalmente a rede ao SO.** |
| **System Tray (Background)** | **Nenhum Foreground Service (Apenas WorkManager)** | Um Foreground Service drena bateria e notifica o usuário na tela de bloqueio o tempo inteiro (o app seria mal avaliado). Como a MediaStore já indexa arquivos nativamente e o uso do SAF/Provider responde à requisição do usuário, o escaneamento ativo constante será substituído pela sincronização intermitente do WorkManager (ex: quando carregando), focando em não gastar bateria. |
| **Configuração (`config.toml`)** | **Jetpack DataStore (Preferences)** | Uma tela de Opções nativa que salva pastas monitoradas (URI Grants) e preferências de UI de forma assíncrona. |

## 3. Arquitetura Proposta

- **Linguagem Principal:** Kotlin.
- **Desenvolvimento da Interface:** Jetpack Compose (Material Design 3 focado em animações fluidas e temas de sistema, ex: Dark Mode / Monet).
- **Padrão de Arquitetura:** MVVM (Model-View-ViewModel) + Clean Architecture.
- **Injeção de Dependências:** Dagger Hilt.
- **Persistência Local (Índice):** Room Database + Flow.
- **Processamento em Segundo Plano:** Kotlin Coroutines & Android WorkManager.

## 4. Fases de Implementação (Roadmap)

### Fase 1: MVP Local (Minimum Viable Product)
- [ ] Configuração do boilerplate do projeto Android.
- [ ] Tela Principal com barra de pesquisa (`TextField` com foco e teclado automático).
- [ ] Busca inicial de PDFs locais utilizando a API MediaStore do Android.
- [ ] Lista reativa de resultados (`LazyColumn`) mostrando nome e diretório de raiz amigável.
- [ ] Abertura do PDF selecionado (integração de Intent com mimetype `application/pdf`).

### Fase 2: Indexação e Sincronização Inteligente
- [ ] Criação do banco de dados relacional com Room para armazenar o cache de PDFs.
- [ ] Permissão de pastas personalizadas pelo usuário via Storage Access Framework.
- [ ] Escaneamento de pastas com Coroutines inserindo gradualmente arquivos no Room para feedback responsivo.
- [ ] Integração com barra de progresso linear e indicativo de porcentagem ao longo da listagem.

### Fase 3: Integração Completa e Nuvem
- [ ] Suporte a busca no Google Drive via API nativa ou integração profunda com SAF Providers.
- [ ] Implementação do WorkManager para escanear a nuvem e diretórios densos em segundo plano esporadicamente (sync diário / via Wi-Fi).

### Fase 4: Polimento Nativo
- [ ] Desenvolvimento do Widget de tela inicial de busca.
- [ ] Criação de "Quick Setting Tile" configurável.
- [ ] Design robusto do Material You (ícones temáticos, cores dinâmicas adaptativas ao papel de parede do usuário).
- [ ] Histórico de atalho e contagem visual da indexação.

## 5. Estrutura Padrão de Diretórios (Layout)

```text
Filebrowser-android/
├── app/
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/bluezchips/filebrowser/
│   │   │   │   ├── ui/          # Telas (SearchScreen, SettingsScreen) e componentes
│   │   │   │   ├── viewmodel/   # Componentes reativos (SearchViewModel)
│   │   │   │   ├── data/        # Room db (dao, entities), Repositories e APIs
│   │   │   │   ├── worker/      # Sincronização em Background (WorkManager)
│   │   │   │   └── util/        # Constants, Extensions e Intents
│   │   │   └── res/
│   │   │       ├── values/      # Strings globais, cores, temas base
│   │   │       └── mipmap/      # Launcher icons
│   ├── build.gradle.kts         # Dependências do módulo (Compose, Room, etc.)
├── build.gradle.kts             # Dependências no nível do projeto
└── portabilidade.md             # Este arquivo de planejamento
```

## 6. Avaliação de Desempenho de Compilação e Alternativas (Post-Mortem)

**A Dinâmica da Lentidão (Por que demora tanto?)**
O desenvolvimento Android nativo moderno é extremamente pesado para a máquina local. O processo de build envolve:
1. **Gradle Daemon:** Processo Java rodando em segundo plano que exige muita memória RAM para coordenar o build e suas dependências.
2. **Kotlin + Jetpack Compose:** O compilador do Kotlin atua em conjunto com o plugin do Jetpack Compose, que precisa varrer e transformar todas as funções de interface (UI) durante a compilação. É algo que exige altíssimo poder computacional comparado ao antigo sistema XML.
3. **Dexing (D8), R8 e AAPT2:** O código não roda diretamente, ele precisa ser convertido do bytecode tradicional do Java para a máquina virtual do Android (Dalvik/ART), enquanto os recursos (ícones, strings) são empacotados.
Tudo isso faz com que as primeiras compilações dominem 100% da CPU e RAM de uma máquina Linux com hardware limitado, causando pausas (o "congelamento" de ontem).

**Avaliação das Escolhas do Projeto:**
As escolhas feitas até aqui (**Kotlin + Jetpack Compose + MVVM**) representam a **melhor opção possível para o aplicativo final** no celular. Isso criará um App minimalista, com animações fluidas e acesso instantâneo ao MediaStore com máxima performance para o usuário final. 
No entanto, é a **pior escolha para um computador fraco**, pois frameworks declarativos nativos "cobram o pedágio" na hora de compilar. 

**Existem formas melhores e mais rápidas de criar esse APK?**

Aqui estão as alternativas de melhoria contínua, da mais simples para as drásticas:

1. **Aceleração Local via `gradle.properties` (Já aplicada neste momento):**
   Adicionei ao projeto um arquivo `gradle.properties` configurando o Gradle para ter mais RAM reservada (`-Xmx4g`), trabalhar com deamon persistente e fazer forte uso de **cache de compilação** (`org.gradle.caching=true`). Assim, a primeira compilação do dia será lenta, mas as próximas acontecerão em questão de segundos.

2. **Delegação para Nuvem com GitHub Actions (A Solução Definitiva e Gratuita):**
   A melhor forma de evitar o esgotamento do seu computador atual é delegar o trabalho. Criar um fluxo de CI/CD (GitHub Actions) significa que você apenas edita os arquivos de texto e puxa (push) as alterações para o GitHub. Lá, os servidores robustos da Microsoft geram o Android Build (APK) silenciosamente em dois ou três minutos e você simplesmente baixa o APK pronto pela página do projeto, poupando 100% da sua máquina local. 
   **Custo e Privacidade:** O uso é totalmente **gratuito**. O GitHub te dá **2.000 minutos grátis por mês** para Repositórios Privados (onde só você tem acesso ao código e aos documentos inteiros). Se quiser que o app seja um Repositório Público (visível para outros), você continua não pagando nada, e nós utilizamos o arquivo `.gitignore` para proibir o Git de enviar os seus documentos de planejamento (como este `portabilidade.md`) e segredos de arquitetura para a internet. Assim, apenas o código estrito do Android fica público, enquanto as suas métricas e decisões ficam restritas apenas ao seu disco rígido local.

3. **Retorno ao XML (Redução Térmica sem Perder Performance):**
   Se o PC continuar sem capacidade de lidar com o Compose, podemos reimplementar a interface usando o antigo "Android Views (XML)". Isso removes o plugin pesado do Compose. A compilação fica bem mais rápida e a performance nativa permanece, apenas perdemos produtividade moderna (código ficará mais difícil de manter/aprimorar no futuro, já que a Google recomenda Compose).

4. **Frameworks Web/Híbridos (Tauri, Flutter, Ionic) (Evitar para eese caso):**
   Eles fariam a compilação local ser mais rápida e fácil. Por outro lado, perderíamos o principal pilar do projeto: "Indexação via **API MediaStore** instantânea" – pois o acesso nativo perfeito a arquivos de Android requer SDK nativo puro. Isso invalidaria o "Filebrowser", tornando-o apenas mais um app lento e mal otimizado dentro do celular.

**Conclusão:** 
Recomendo **mantermos** todas as escolhas arquiteturais e **migrarmos o processo de BUILD para o GitHub Actions** num futuro próximo, mantendo também ativas as configurações de cache locais. Com isso, evitamos "fritar" a máquina e garantimos o resultado Premium esperado em telas Android.
