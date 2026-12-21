# Oiko · Plano

O design está no [DESIGN.md](DESIGN.md). Este plano diz por que ordem se constrói e como se verifica cada fase.

## Como fecho cada fase

1. `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease`, com `JAVA_HOME` a apontar para o JDK do Android Studio.
2. Instalo a build de teste no S24 com `adb install -r`. Se o telemóvel não estiver ligado, uso o emulador `Medium_Phone` (API 37) e aviso-te.
3. Tiro capturas com `adb exec-out screencap -p` (claro, escuro, fonte a 200% quando a fase mexe em ecrãs) e gravo as animações com `adb shell screenrecord`. Vejo-as eu e corrijo o que estiver mal antes de dar a fase por feita.
4. Copio a APK de release para `../apk/oiko-<versão>.apk`. Nas fases 5, 6 e 7 e no fim, instalo também essa APK no emulador e faço um teste rápido. O R8 pode partir a serialização, os widgets e a biometria só na release, e é essa a APK que vais usar.
5. Faço um commit de git com a mensagem `Fase N: ...`.

### Duas builds, para não misturar dados (decisão minha)

- A build de teste (`debug`) usa o pacote `com.gaebriu.oiko.dev` e chama-se "Oiko Dev". É nessa que ponho dados de exemplo e tiro capturas. Fica ao lado da app verdadeira e nunca toca nos teus dados.
- A build verdadeira (`release`) usa o pacote `com.gaebriu.oiko`, tem o R8 ligado, é assinada com a chave da Oiko e é a que vai para `apk/`. Instalo-a no S24 no fim, ou mais cedo se me pedires.

A chave fica em `C:\Users\gabri\.android\oiko-release.jks` e as credenciais em `~/.gradle/gradle.properties`, em entradas `OIKO_*`, fora do repositório. Guarda uma cópia das duas coisas noutro sítio. Se a chave se perder, a app não pode ser atualizada sem apagar os dados.

## Fases

### 1. Base, tema e dados

- `git init`, projeto Gradle com version catalog (`gradle/libs.versions.toml`) e as versões da tabela do DESIGN.md.
- Keystore da Oiko e as duas builds.
- Tema: `MaterialExpressiveTheme` com Dynamic Color, `MotionScheme.expressive()`, Google Sans Flex (descarregada do repositório oficial do Google Fonts, com a licença OFL), escala tipográfica, `SmoothCornerShape` e as `Shapes` todas a squircle 60%.
- Ícones: script que gera os vector drawables dos Material Symbols Rounded (Fill 1, peso 600) a partir dos SVG oficiais.
- Dados: entidades Room, DAOs, repositório, `Money` (converter texto em unidades mínimas e formatar pelo locale), DataStore das definições, `AppContainer`.
- Navegação 3 com a Short Navigation Bar e os três destinos vazios, cada um com o seu estado vazio. Predictive back ligado no manifesto.
- Confirmar no ficheiro da Google Sans Flex que existem o `tnum` e o eixo `wdth` até 75, e no emulador o formato do ICU em pt-PT e en (separador de milhares, US$, JP¥).
- `MaterialShapes` com squircle a 60%: copiar as definições das 17 formas do código-fonte do Material 3 1.5.0 com `smoothing = 0.6`.
- Testes unitários (Kotlin puro com `java.util.Currency`): conversão de texto para unidades mínimas em EUR, JPY e BHD, limites de algarismos, valor de um saldo com os quatro tipos de movimento. Teste instrumentado para a formatação do ICU.

### 2. Saldos e movimentos

- Criar, editar, arquivar e apagar saldos (com contagem do que vai junto e "Anular"). Ao apagar, as transferências com outros saldos passam a movimentos simples do lado que fica. Reordenar com pressão longa e arrastar, com ticks hápticos.
- Seletor de moeda e seletor de forma com morph.
- Ecrã Saldos com o total por moeda na top app bar flexível e o grupo de arquivados.
- Sheet de registo com o teclado próprio, os toggles de tipo, o Split Button e a transferência entre moedas com a taxa.
- Acertar saldo.
- Detalhe do saldo com shared element e Floating Toolbar.
- Número animado (algarismos que rolam e peso que respira), com o seu próprio componente.
- Testes: limites de introdução no teclado, taxa de câmbio, apagar um saldo com transferências sem mudar o valor do outro saldo, e anular.

### 3. Objetivos

- Criar, editar, apagar e reabrir objetivos.
- Lista com `LinearWavyProgressIndicator` e detalhe com `CircularWavyProgressIndicator`.
- Estado "quase cumprido" (amplitude, comprimento da onda, velocidade e cor).
- Momento de meta atingida: morph para SoftBurst, haptic e texto. Cartão quando acontece noutro ecrã.
- Quanto por mês e prazos passados.
- Testes: progresso, quanto por mês com arredondamento para cima, deteção de meta atingida uma só vez.

### 4. Histórico

- Ecrã Movimentos agrupado por dia, com cabeçalhos fixos.
- Filtros por tipo e por saldo.
- Histórico dentro do detalhe de cada saldo.
- Editar e apagar com "Anular".

### 5. Widgets

- Widget "Saldos" responsivo (2×2 e 4×2) e widget "Objetivo" (2×2) com o ecrã de configuração.
- Fundos e anel wavy como máscaras brancas com o squircle, tingidas com `ColorFilter.tint(GlanceTheme.colors.…)`. Confirmo no emulador que mudam com o modo escuro sem atualizar o widget.
- Activity transparente para registar pelo +, sem valores dos saldos.
- Atualização dos widgets sempre que os dados mudam.

### 6. Bloqueio

- `BiometricPrompt` com `BIOMETRIC_STRONG` ou a credencial do dispositivo.
- Pede ao abrir e depois de mais de 1 minuto em segundo plano.
- `setRecentsScreenshotEnabled(false)` com o bloqueio ligado. Confirmo no S24 que a One UI respeita isto. Se não respeitar, digo-te antes de mudar para `FLAG_SECURE`.
- Interruptor nas definições, com autenticação para ligar.

### 7. Backup

- Exportar e importar o JSON pelo Storage Access Framework, com a sheet de pré-visualização e os erros.
- Exportar os movimentos em CSV.
- Testes: exportar e importar devolve exatamente os mesmos dados; cada tipo de ficheiro inválido dá o erro certo.

### 8. Ícone final

- Conceito B em vector drawable, com as camadas foreground, background e monochrome, geradas com o mesmo algoritmo de suavização.
- Verificação a 48 dp no ecrã do S24, ao lado dos ícones da Google, e com os ícones temáticos ligados.

### 9. Polimento de motion

- Rever cada transição em gravação, frame a frame quando for preciso.
- Predictive back em todas as navegações, incluindo sheets.
- "Remover animações" ligado: tudo continua a funcionar sem nada a mexer.
- Cortar o que não ajuda a perceber o que aconteceu.

### 10. Acessibilidade e fecho

- TalkBack em todos os ecrãs.
- Fonte a 200% e tamanho de ecrã no máximo.
- Contraste e alvos de toque.
- Os textos todos passados pelas skills humanizer e escrita-sem-ai-slop, sem nenhum texto escrito no código. Confirmo que não falta nenhuma string em `values-pt/`.
- Lint sem avisos graves e `INTERNET` ausente do manifesto final.
- APK final em `apk/`.

## Riscos

- O S24 tem de estar ligado por USB com a depuração USB ativa. Sem ele, as capturas da One UI (widgets, ícone temático, recentes) ficam por confirmar no telemóvel.
- Animar o peso de uma fonte variável cria tipos de letra novos. Limito isso com passos de 20 e, se mesmo assim houver quebras de frames, troco a respiração do peso por uma escala ligeira e digo-te.
- O Glance tem limites de forma e de animação. Os widgets terão squircle e onda, mas sem animação.
- Copiar as `MaterialShapes` para lhes mudar a suavização prende-as à versão 1.5.0. Se a Google as mudar numa versão futura, as da Oiko não acompanham.
