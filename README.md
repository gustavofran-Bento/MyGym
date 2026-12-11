# MyGym

App Android feito em Kotlin com **Jetpack Compose** para o Trabalho Final (Compose, ViewModel, corrotinas, Navigation 3 e kotlinx.serialization).

**Versão do app:** 2.0 (`versionCode 2`). A versão 1.0 foi a entrega da Parcial, feita com Android Views (XML).

## Sobre o app

A ideia do MyGym é juntar em um app só o treino e a alimentação. No cadastro a pessoa coloca peso, altura, idade e objetivo, e o app calcula a meta de calorias e de proteína, carboidrato e gordura do dia. Depois é só ir registrando o que comeu em cada refeição, a água e os treinos feitos.

O app tem **uma única Activity** (`MainActivity`) e 4 telas feitas em Compose, ligadas pelo **Navigation 3**:

1. **Login**: entrar ou criar conta. A meta diária aparece enquanto você preenche o cadastro.
2. **Diário** (tela principal): os dias da semana, o resumo da semana com gráfico, o resumo de calorias e macros do dia, a água, as refeições (café, almoço, lanche e jantar), o botão de finalizar o dia e a lista de treinos.
3. **Detalhe do treino**: abre ao tocar em um treino. Dá para marcar os exercícios feitos, adicionar exercício e finalizar o treino.
4. **Adicionar alimento**: abre pelo **+** de uma refeição. Dá para buscar no catálogo (Tabela TACO), escolher a quantidade e ver os macros da porção calculados na hora, ou cadastrar um alimento novo.

Criar treino, adicionar exercício, cadastrar alimento e finalizar o dia abrem em janelas (diálogos do Compose) dentro dessas telas.

## Conta de teste

Na primeira vez que o app abre, ele cria em segundo plano uma conta com alguns dias de exemplo:

- E-mail: `gustavo@mygym.com`
- Senha: `mygym123`

Na tela de login tem o botão **"Preencher com a conta demo"**. Também dá para criar uma conta nova.

Essa conta existe só dentro do app, no próprio celular/emulador. Não é senha de nenhum serviço.

## Como rodar

### Pré-requisitos

| O que | Versão |
|---|---|
| Android Studio | **Otter (2025.2) ou mais novo**. Testei no Android Studio Rabbit 2 (2026.2.2) |
| Android SDK | **36** (o Android Studio oferece para instalar, se faltar) |
| Emulador ou celular | Android **8.0 (API 26)** ou mais novo. Testei num emulador Pixel com Android 16 (API 36) |
| Java (JDK) | **17 ou mais novo**. O Android Studio já vem com um JDK embutido e o projeto usa ele. Se o Gradle Sync der erro de Java, veja [Se der erro de Java](#se-der-erro-de-java) |
| Internet | Na primeira vez, para baixar o Gradle e as dependências |

Versões usadas no build:

| Ferramenta | Versão |
|---|---|
| Gradle (wrapper) | **8.13**. O `gradlew` baixa sozinho na primeira vez |
| Android Gradle Plugin (AGP) | **8.13.0**. Pede Gradle 8.13 ou mais novo e JDK 17 ou mais novo |
| Kotlin | 2.2.21 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 (Android 8.0) |
| Versão do Java do código | 17 |
| Compose BOM | 2025.11.00 |
| Navigation 3 | 1.0.0 |
| Lifecycle | 2.10.0 |
| kotlinx.serialization | 1.9.0 |

O projeto **não usa API externa, chave de API nem senha de serviço**, então não precisa criar `secrets.properties` nem nenhum arquivo de configuração. É só clonar e rodar.

### Passo a passo

1. Clonar o repositório:
   ```bash
   git clone https://github.com/gustavofran-Bento/MyGym.git
   ```
2. Abrir a pasta `MyGym` no Android Studio (**File → Open**).
3. Esperar o Gradle Sync terminar. Na primeira vez demora alguns minutos porque ele baixa o Gradle 8.13 e as dependências.
4. Se o Android Studio pedir para instalar o **Android SDK 36**, aceitar.
5. Escolher um emulador (Android 8.0 ou mais novo), conferir se ao lado do botão **Run ▶** está selecionada a configuração **`app`** e clicar em **Run ▶**.

Se o Android Studio sugerir atualizar o Android Gradle Plugin ("AGP Upgrade Assistant"), **não é preciso**: o projeto foi testado com as versões acima.

### Se der erro de Java

O Gradle **não baixa o Java sozinho**. Ele usa o JDK configurado no Android Studio, que precisa ser o 17 ou mais novo. Se o Gradle Sync reclamar do Java (por exemplo, "requires Java 17" ou "Invalid Gradle JDK configuration"):

1. Abrir as configurações: **Android Studio → Settings** no Mac, ou **File → Settings** no Windows/Linux.
2. Ir em **Build, Execution, Deployment → Build Tools → Gradle**.
3. Em **Gradle JDK**, escolher o JDK embutido do Android Studio (aparece como **jbr-21** ou **Embedded JDK**).
4. Se não aparecer nenhum JDK 17 ou mais novo na lista, escolher **Download JDK...**, selecionar a versão **21** (ou 17) e confirmar.
5. Clicar em **OK** e depois em **File → Sync Project with Gradle Files**.

### Pelo terminal (opcional)

O jeito mais simples é pelo Android Studio, que já traz o JDK e configura o SDK. Para compilar pelo terminal também precisa de:

- um **JDK 17 ou mais novo** instalado e configurado na variável `JAVA_HOME` (o Gradle não instala o Java);
- o caminho do Android SDK: abrir o projeto uma vez no Android Studio (ele cria o arquivo `local.properties`) **ou** definir a variável de ambiente `ANDROID_HOME`.

Na pasta do projeto:
```bash
./gradlew assembleDebug        # gera o APK em app/build/outputs/apk/debug
./gradlew testDebugUnitTest    # roda os testes
```
(No Windows: `gradlew.bat assembleDebug`.)

O `local.properties` é gerado em cada computador e **não vai para o GitHub** (está no `.gitignore`).

## Roteiro rápido para testar

1. Na tela de login, tocar em **"Preencher com a conta demo"** e depois em **Entrar**.
2. No Diário, tocar nos dias da semana e nas setas para ver outras semanas. A semana passada não tem registros e mostra a mensagem de lista vazia.
3. Em uma refeição, tocar no **+**, buscar um alimento (ex.: "ovo"), escolher a quantidade e tocar em **Adicionar**.
4. Remover um alimento pela lixeira e tocar em **Desfazer** na mensagem que aparece embaixo.
5. Abrir o **Treino A**, marcar alguns exercícios e tocar em **Finalizar**.
6. Criar um **Novo treino** (ele abre vazio) e adicionar um exercício.
7. Tocar em **Finalizar o dia** para ver o resultado das metas.
8. Sair pelo ícone no canto de cima e criar uma conta nova em **Criar conta**.

## Requisitos do Trabalho Final

| Requisito | Como fiz |
|---|---|
| 3 telas ou mais, só em Compose, sem layouts XML | 4 telas: `LoginScreen`, `DiaryScreen`, `WorkoutDetailScreen` e `AddFoodScreen`. O projeto não tem a pasta `res/layout` |
| `LazyColumn` / `LazyRow` | O Diário é uma `LazyColumn` e os dias da semana são uma `LazyRow`. As listas de exercícios e de alimentos também são `LazyColumn` |
| `ViewModel` | Cada tela tem o seu (`LoginViewModel`, `DiaryViewModel`, `WorkoutDetailViewModel` e `AddFoodViewModel`). O estado fica num `StateFlow` e a tela só chama as funções do ViewModel |
| Operação assíncrona com corrotinas | Os repositórios usam funções `suspend`. Ler e salvar roda em `Dispatchers.IO`, o hash da senha (PBKDF2, que é pesado) em `Dispatchers.Default`, a busca de alimentos espera você parar de digitar e cancela a busca anterior, e a conta demo é criada em segundo plano |
| Feedback para cada estado | `UiState` com **Carregando**, **Vazio**, **Sucesso** e **Erro** (com botão "Tentar novamente"). Os botões mostram carregamento enquanto salvam, e os campos mostram o erro embaixo |
| Navigation 3 em uma única Activity | `MainActivity` + `navigation/MyGymApp.kt` (`NavDisplay` e `rememberNavBackStack`). As telas são chaves `NavKey` em `navigation/NavKeys.kt` (o detalhe do treino recebe só o id do treino) |
| Tratar `String?` e `Int?` | Erros dos formulários são `String?` (null = campo válido), `Exercise.notes: String?`, `WorkoutData.workoutIdFor(): Int?` (null = dia de descanso), `Validators.parseNumber(): Double?`, `currentUser(): User?` e `closingFor(): DayClosing?`. Tudo tratado com `?.`, `?:`, `let` e `takeIf`, sem nenhum `!!` |
| `kotlinx.serialization` | Tudo o que o app salva (contas, diário, água, fechamentos, alimentos e treinos) é convertido para JSON e lido de volta com kotlinx.serialization. Os modelos `@Serializable` ficam na camada de dados (`data/local/JsonModels.kt`) e o `LocalStorage.kt` faz a leitura e a gravação. As chaves de navegação também são `@Serializable` |
| Dados sensíveis fora do GitHub | Não tem chave nem senha de serviço no projeto. `local.properties`, `secrets.properties`, `.env` e keystores estão no `.gitignore` |
| Dados sensíveis fora dos logs | O app não escreve nada no Logcat (não tem `Log.*` nem `println`). As mensagens de erro são genéricas e o `toString()` do estado do login não mostra a senha |

## Boas práticas

| O que | Como fiz |
|---|---|
| Nomenclatura | Código em inglês e em camelCase (variáveis, funções e classes), sem misturar com português. Os arquivos de `res` estão em snake_case (`ic_add.xml`, `data_extraction_rules.xml`...). Só os textos que aparecem na tela e os comentários estão em português |
| Camadas separadas | Os modelos do domínio (`model/`) não dependem de nada do Android nem do JSON. O JSON fica só na camada de dados (`data/local/JsonModels.kt`), com funções `toJson()` e `toModel()` para converter. As telas só falam com o ViewModel, e o ViewModel com os repositórios |
| Passar o mínimo de dados entre as telas | A tela de detalhe recebe só o **id** do treino e a de adicionar alimento recebe só a **data** e a **refeição**. Cada tela busca o resto no repositório |
| Avisos do Android Studio | Rodei o **Code → Inspect Code** no projeto inteiro: **0 erros e 0 avisos de código**. Os únicos avisos que aparecem são de "existe versão mais nova" das bibliotecas, do Gradle e do Android Gradle Plugin: mantive versões estáveis e testadas de propósito, porque as mais novas exigem o Android Studio mais recente e o projeto poderia não abrir em versões um pouco mais antigas |

## Bibliotecas usadas

| Biblioteca | Para que usei |
|---|---|
| Jetpack Compose (BOM) + Material 3 | Toda a interface |
| Navigation 3 (`navigation3-runtime` e `navigation3-ui`) | Navegação entre as telas |
| Lifecycle ViewModel (`viewmodel-compose` e `viewmodel-navigation3`) | ViewModels, um para cada tela da pilha |
| kotlinx.serialization (JSON) | Salvar e ler os dados; chaves de navegação |
| kotlinx.coroutines | Operações assíncronas |
| androidx.core e activity-compose | Base da Activity e funções de apoio |
| JUnit | Testes |

## Como o código está organizado

```
app/src/main/java/com/gustavobento/mygym/
├── MainActivity.kt   a única Activity
├── navigation/       as telas (NavKeys) e o NavDisplay (MyGymApp)
├── model/            data classes do domínio (User, Food, Macros, DiaryEntry, Workout...)
├── data/             LocalStorage e JsonModels (JSON), repositórios e dados de exemplo (mocks)
├── di/               AppContainer, que cria os repositórios
├── util/             cálculos (metas, macros, IMC), validações e hash da senha
└── ui/               telas e ViewModels: auth, diary, workout, food, componentes, estado e tema
```

Algumas decisões:
- Toda a interface é Compose. Os únicos XML que sobraram são os que todo app Android precisa: o `AndroidManifest.xml`, os ícones (vetores), o nome do app e a cor de fundo da janela.
- A navegação é uma pilha de chaves: abrir uma tela é adicionar a chave e voltar é tirar a última. Ao entrar, a pilha é trocada pelo Diário, então "voltar" não volta para o login.
- O que o usuário registra é salvo no próprio celular (SharedPreferences, em JSON), para não perder ao fechar o app.
- A senha não é salva: guardo só um hash dela (PBKDF2 com salt aleatório).
- As metas são calculadas pela fórmula de Mifflin-St Jeor. As calorias de um alimento novo são proteína × 4 + carboidrato × 4 + gordura × 9.

## Testes

São 41 testes de unidade em `app/src/test`: cálculo das metas, validações, senha, finalizar o dia, catálogo de alimentos e a conversão para JSON com kotlinx.serialization.

## Autor

Gustavo Francisco Bento
