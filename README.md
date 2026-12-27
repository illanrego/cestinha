# Cestinha

**Site / download:** https://illanrego.github.io/cestinha/ · **APK:** [cestinha.apk](https://github.com/illanrego/cestinha/releases/latest/download/cestinha.apk)

A minimal NBA companion for Android. Scores, standings, teams and headlines without the noise.
Built for the fan who wants to answer one question in two taps: *is there a game today, and what's the score?*

Um companheiro minimalista da NBA para Android. Placares, classificação, times e notícias sem barulho.
Feito para o torcedor que quer responder uma pergunta em dois toques: *tem jogo hoje, e qual é o placar?*

---

## English

### What it is

Cestinha is a personal, read-only NBA app for Android. No account, no ads, no tracking, no feed
to scroll through. It opens on today's slate, keeps live scores fresh while you watch, and gets
out of the way. Everything is dark, dense where it should be and quiet everywhere else.

It was made for the everyday cases: checking if a game is on before leaving the couch, glancing
at a boxscore mid-game, seeing a team's next games, or finding out which games are on Prime Video
without a League Pass.

### Features

- **Jogos (home):** today's games in live / scheduled / finished groups, scores in big tabular numbers, a live
  pulse with period and clock, pull-to-refresh and a 30-second auto-refresh while a game is
  live. The week strip runs Monday to Sunday with arrows for the previous/next week; tap the
  date to open a calendar for any day and `Hoje` to jump back.
- **Jogo:** quarter-by-quarter scores, team leaders, a stat comparison, the full boxscore
  (starters first, tap a player to expand the full line, DNP reasons), live win probability,
  injuries, venues and broadcasters. Scheduled games show date, venue, records and where to watch.
- **Tabela:** Eastern and Western Conference standings with playoff and play-in zones, record,
  percentage and games behind. A season-phase card shows where the league is (regular season,
  play-in, playoffs) and how many days are left. **Chave** opens a playoff picture projected from
  today's seeds, including the three-game play-in format.
- **Times:** all 30 teams grouped by conference (East, then West) with favorites pinned in a
  Favorites group on top, tagged with their conference. Each team opens a page with its
  classification (seed, division rank, home and road splits, last 10, streak, scoring), next
  games, recent results, and the roster grouped by position with heights in metres and the head
  coach.
- **Notícias:** ESPN headlines in their own tab, with images and relative time, opening in the
  browser. News never leaks into the other screens.
- **Favorites:** star a team to mark it across the app. A **Favoritos primeiro** switch pins its
  games first in Jogos; the Times grid always lists favorites on top. Local notifications fire on
  game day and on the final score. Standings are never reordered, only starred.
- **Marcar pra assistir:** bookmark any upcoming game and pick when to be reminded (15 or 30
  minutes, 1 h, 2 h before tip-off, or a clock time you choose). Reminders arrive as local
  notifications, one per game and reminder.
- **Ajustes (Settings):** language (PT/EN), theme (dark or light), default reminder lead for the
  watchlist, notification status with a shortcut to the system settings, and the Sobre page.
- **Destaques:** the top five individual performances across the day's finished games.
- **Prime Video:** a small badge on Prime Video games (on cards, team schedules and game pages)
  plus a **Só Prime Video** filter on Jogos. Brazil's Prime package is not the US one, so the app
  merges ESPN's US Prime tag with the Brazilian Prime calendar (MIN x GSW, MIA x DAL etc.). When
  the filter finds nothing on a day, a `Próximo no Prime` shortcut jumps to the next Prime game.
- **Two languages:** Portuguese and English, whole app, switched with the `PT · EN` pill in the
  header. First launch follows the device language.
- **Two time zones:** tip-off times show your local time with the original Eastern time in
  parentheses (`14:00 (12:00 ET)`).
- **Offline grace:** the last successful response for each feed is cached on disk, so the app
  still opens with data and tells you when it is stale instead of showing an empty screen.

Deliberately left out: streaming, play-by-play, betting odds, player pages, a home-screen widget.
This is a quick-look app, not a second screen for the broadcast.

### Data

Cestinha reads ESPN's public site API (the same JSON the ESPN site and apps use). No API key, no
sign-in, no backend of its own. The app talks to a single `NbaSource` interface, so the data
source can be swapped without touching the UI.

- Unofficial and unaffiliated. ESPN can change these payloads at any time. When something breaks,
  the fix lives in `EspnParser` and the real payloads are kept in `app/src/test/resources/fixtures/`
  as the test contract.
- The playoff bracket is a projection. There is no reachable playoff-series feed, so **Chave**
  builds the play-in and first-round matchups from the current seeds and says so on screen.
- The Brazilian Prime Video schedule (all 142 regular-season games, Brasília times) is read from
  Hoops Brasil's season calendar, because ESPN's broadcasts field only carries the American
  national listings. It is a third-party list: a flexed game can drift until that page is updated,
  and the app then falls back to ESPN's own Prime flag only.
- All team names, scores, headlines and other data belong to ESPN and the NBA. This project is
  not affiliated with or endorsed by either. It is a personal app, sideloaded by its author.

### Tech

- Kotlin 2.2, Jetpack Compose with Material 3, single `:app` module.
- AGP 8.7.3, Gradle 8.9, minSdk 26, targetSdk 35, JDK 17.
- OkHttp + kotlinx.serialization, Coil 3 for images, AppCompat only for the per-app language
  switch, WorkManager for the favorite-team alerts.
- No DI framework, no navigation library, no database. One Activity, a small sealed screen stack,
  view models with `StateFlow`, a plain JSON file cache per feed.
- 92 JVM tests against real captured payloads. No emulator and no Robolectric needed.

### Build and run

**Download:** [cestinha.apk](https://github.com/illanrego/cestinha/releases/latest/download/cestinha.apk) (always the newest build; versioned copies live on the [Releases](https://github.com/illanrego/cestinha/releases) page). Open it on the phone and allow "install unknown apps" once. No Play Store, no account.

You need JDK 17 and the Android SDK (platform 35, build-tools 35). Point Gradle at the SDK with
`ANDROID_HOME` or a `local.properties` file (`sdk.dir=/path/to/Android/Sdk`).

```bash
./gradlew :app:testDebugUnitTest      # JVM tests
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

Public builds are release-signed with a key kept outside the repo, configured in
`~/.android/cestinha-release.properties` (`storeFile`, `storePassword`, `keyAlias`,
`keyPassword`). Without that file a release build falls back to the debug key so anyone can still
compile; the APKs on Releases are signed with the release key (certificate CN=Illan Rego).

Install the APK on a phone (sideload or `adb install -r app/build/outputs/apk/debug/app-debug.apk`).
Android 13 and newer will ask for notification permission the first time you star a team.

### Project layout

```
app/src/main/java/br/com/cestinha/
  CestinhaApp.kt        Application, AppContainer (OkHttp, cache dir, repository, favorites)
  MainActivity.kt       edge-to-edge host, screen stack, bottom bar, favorites + alerts wiring
  data/                 NbaSource, EspnNbaSource, EspnParser, NbaRepository, Models,
                        Favorites (sorting), Alerts, Highlights, News, TeamColor
  ui/                   theme, components (TeamLogo, StatusPill, PrimeVideoBadge, icons),
                        scoreboard, game, standings, teams, news, nav, Locale
  work/                 GameAlertWorker + scheduler + notification builder
app/src/test/java/      JVM tests, fixtures in app/src/test/resources/fixtures
docs/                   phase briefs, review notes, reports (how it was built)
```

### License

Code is [MIT](LICENSE). Cestinha is an unofficial fan project: the license covers the source only,
not NBA team names and logos, ESPN or Amazon Prime Video brands, or league data. See the note at
the bottom of the LICENSE file.

### Known limits

- Notifications are periodic background checks, not push. Android may delay or batch them,
  especially with battery optimization on.
- The bracket only exists as a projection until a real playoff-series feed is available.
- Team names and headlines stay in English inside the Portuguese UI, because they come from ESPN.

---

## Português

### O que é

O Cestinha é um app pessoal da NBA para Android, só de leitura. Sem conta, sem anúncio, sem
rastreamento, sem feed para rolar. Abre direto nos jogos de hoje, mantém o placar atualizado
enquanto você assiste e não atrapalha. Tudo escuro, denso onde precisa e discreto no resto.

Foi feito para o uso do dia a dia: ver se tem jogo antes de sair do sofá, espiar um boxscore no
meio da partida, ver os próximos jogos de um time ou descobrir quais jogos estão no Prime Video
sem precisar de League Pass.

### Recursos

- **Jogos (início):** jogos de hoje em grupos ao vivo / agendados / encerrados, placares em números grandes, pulso
  de ao vivo com período e cronômetro, puxar para atualizar e atualização automática a cada 30
  segundos enquanto há jogo ao vivo. A faixa da semana vai de segunda a domingo, com setas para
  a semana anterior/seguinte; toque na data para abrir um calendário e escolher qualquer dia, e
  `Hoje` volta para hoje.
- **Jogo:** placar por período, líderes de cada time, comparação de estatísticas, boxscore
  completo (titulares primeiro, toque no jogador para abrir a linha inteira, motivo de quem não
  jogou), probabilidade de vitória ao vivo, desfalques, ginásio e transmissões. Jogos agendados
  mostram data, local, campanha e onde assistir.
- **Tabela:** classificação das Conferências Leste e Oeste com zonas de playoffs e play-in,
  campanha, aproveitamento e jogos atrás. Um cartão de fase mostra onde a temporada está
  (temporada regular, play-in, playoffs) e quantos dias faltam. **Chave** abre uma projeção dos
  playoffs a partir das seeds atuais, incluindo o play-in de três jogos.
- **Times:** os 30 times agrupados por conferência (Leste, depois Oeste), com os favoritos
  fixados no topo num grupo Favoritos e marcados com a conferência. Cada time abre uma página
  com classificação (seed, posição na divisão, campanha em casa e fora, últimos 10, sequência,
  pontuação), próximos jogos, resultados recentes e o elenco agrupado por posição com altura em
  metros e o técnico.
- **Notícias:** manchetes da ESPN em uma aba própria, com imagem e tempo de publicação, abrindo
  no navegador. Notícia nunca aparece no meio das outras telas.
- **Favoritos:** marque um time com a estrela para destacá-lo no app inteiro. O botão
  **Favoritos primeiro** fixa os jogos dele no topo de Jogos; a aba Times sempre lista os
  favoritos no topo. Notificações locais chegam no dia do jogo e no placar final. A
  classificação nunca é reordenada, só marcada.
- **Marcar pra assistir:** marque qualquer jogo futuro e escolha quando avisar (15 ou 30 minutos,
  1h, 2h antes ou um horário do relógio). Os lembretes chegam como notificação local, um por jogo
  e por lembrete.
- **Ajustes:** idioma (PT/EN), tema (escuro ou claro), antecedência padrão do lembrete de
  "marcar pra assistir", status das notificações com atalho para os ajustes do sistema e a
  página Sobre.
- **Destaques:** as cinco melhores atuações individuais entre os jogos encerrados do dia.
- **Prime Video:** um selo nos jogos do Prime Video (cards, agenda do time e página do jogo)
  além do filtro **Só Prime Video** em Jogos. O pacote brasileiro do Prime não é o mesmo dos EUA,
  então o app junta o selo americano da ESPN com o calendário brasileiro do Prime (MIN x GSW,
  MIA x DAL etc.). Quando o filtro não encontra nada no dia, um atalho `Próximo no Prime` pula
  para o próximo jogo do Prime.
- **Dois idiomas:** português e inglês no app inteiro, trocados pelo botão `PT · EN` no topo.
  Na primeira abertura o app segue o idioma do aparelho.
- **Dois fusos:** horários de início aparecem no seu fuso local com o horário original do Leste
  entre parênteses (`14:00 (12:00 ET)`).
- **Tolerância a ficar offline:** a última resposta de cada feed fica guardada em disco, então o
  app ainda abre com dados e avisa que estão desatualizados, em vez de mostrar tela vazia.

Ficou de fora de propósito: streaming, lance a lance, odds, páginas de jogador e widget de tela
inicial. É um app de consulta rápida, não uma segunda tela da transmissão.

### Dados

O Cestinha lê a API pública do site da ESPN (o mesmo JSON que o site e os apps da ESPN usam).
Sem chave de API, sem login, sem backend próprio. O app conversa com uma única interface
`NbaSource`, então a fonte de dados pode ser trocada sem mexer na interface.

- Não oficial e sem vínculo. A ESPN pode mudar esses formatos a qualquer momento. Quando algo
  quebra, o conserto fica no `EspnParser` e as respostas reais capturadas ficam em
  `app/src/test/resources/fixtures/`, como contrato dos testes.
- A chave dos playoffs é uma projeção. Não existe feed de séries de playoffs acessível, então a
  **Chave** monta o play-in e a primeira rodada com as seeds atuais e diz isso na tela.
- A grade brasileira do Prime Video (os 142 jogos da temporada regular, horários de Brasília) é
  lida do calendário da temporada publicado pelo Hoops Brasil, porque o campo de transmissões da
  ESPN só traz a grade nacional americana. É uma lista de terceiros: um jogo remarcado pode
  ficar desatualizado até a página ser corrigida, e aí o app volta a usar só o selo da ESPN.
- Nomes de times, placares, manchetes e o restante dos dados pertencem à ESPN e à NBA. Este
  projeto não é afiliado nem endossado por nenhuma das duas. É um app pessoal, instalado pelo
  próprio autor por sideload.

### Tecnologia

- Kotlin 2.2, Jetpack Compose com Material 3, um único módulo `:app`.
- AGP 8.7.3, Gradle 8.9, minSdk 26, targetSdk 35, JDK 17.
- OkHttp + kotlinx.serialization, Coil 3 para imagens, AppCompat só para a troca de idioma e
  WorkManager para os avisos dos times favoritos.
- Sem framework de DI, sem biblioteca de navegação, sem banco de dados. Uma Activity, uma pilha
  de telas selada, view models com `StateFlow` e um cache em arquivo JSON por feed.
- 92 testes JVM contra respostas reais capturadas. Sem emulador e sem Robolectric.

### Como compilar

**Download:** [cestinha.apk](https://github.com/illanrego/cestinha/releases/latest/download/cestinha.apk) (sempre a versão mais nova; cópias com número de versão ficam na página de [Releases](https://github.com/illanrego/cestinha/releases)). Abra no celular e permita "instalar apps desconhecidos" uma vez. Sem Play Store, sem conta.

Você precisa de JDK 17 e do SDK Android (plataforma 35, build-tools 35). Aponte o Gradle para o
SDK com `ANDROID_HOME` ou um arquivo `local.properties` (`sdk.dir=/caminho/para/Android/Sdk`).

```bash
./gradlew :app:testDebugUnitTest      # testes JVM
./gradlew :app:assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

As builds públicas são assinadas com uma chave guardada fora do repositório, configurada em
`~/.android/cestinha-release.properties` (`storeFile`, `storePassword`, `keyAlias`,
`keyPassword`). Sem esse arquivo o build de release cai na chave de debug para qualquer um
conseguir compilar; os APKs em Releases usam a chave de release (certificado CN=Illan Rego).

Instale o APK no celular (sideload ou `adb install -r app/build/outputs/apk/debug/app-debug.apk`).
No Android 13 ou mais novo, o sistema pede permissão de notificação na primeira vez que você
marca um time como favorito.

### Licença

O código é [MIT](LICENSE). O Cestinha é um projeto de torcedor, não oficial: a licença cobre só o
código, não os nomes e escudos dos times da NBA, nem as marcas da ESPN ou do Amazon Prime Video,
nem os dados da liga. Veja a observação no fim do arquivo LICENSE.

### Limitações conhecidas

- As notificações são verificações periódicas em segundo plano, não push. O Android pode
  atrasá-las ou agrupá-las, principalmente com otimização de bateria ligada.
- A chave só existe como projeção enquanto não houver um feed real de séries de playoffs.
- Nomes de times e manchetes ficam em inglês dentro da interface em português, porque vêm da ESPN.
