# Oiko · Design

Mealheiro digital para um só utilizador, num Samsung Galaxy S24 (One UI). Pacote `com.gaebriu.oiko`.

## Direção

Um mealheiro calmo, onde os números mandam. Cada ecrã tem um número dominante em Google Sans Flex. As formas, a cor e o movimento servem para o tornar legível e para dar identidade a cada saldo.

Referências: o Relógio da Google com Material 3 Expressive (algarismos grandes, formas que mudam ao toque), a Meteorologia do Pixel (um número a ocupar o ecrã) e as Definições do Android 16 (listas agrupadas com cantos grandes por fora e pequenos por dentro).

A ideia visual que manda em tudo é o número grande com algarismos tabulares que rolam quando o valor muda.

## Decisões tomadas contigo

| Tema | Decisão |
|---|---|
| Objetivos | Cada objetivo está ligado a um saldo. O progresso é o valor desse saldo e a moeda vem dele. Um saldo tem no máximo um objetivo. |
| Transferência entre moedas | Indicas os dois valores (saiu 50 €, entrou 54 US$). O segundo campo só aparece quando as moedas são diferentes. Mostro a taxa que resulta. |
| Acertos | Existe "Acertar saldo": escreves o valor real e a app regista um acerto pela diferença. O valor inicial de um saldo novo é o primeiro acerto. |
| Categorias | Não há. Cada movimento tem uma nota opcional. |
| Ecrã principal | Total por moeda em grande, lista de saldos por baixo. |
| Navegação | Short Navigation Bar com Saldos, Movimentos e Objetivos, mais um FAB Menu. A Floating Toolbar aparece no detalhe de um saldo. |
| Cor | Dynamic Color a partir do wallpaper. O modo segue o sistema, com Claro e Escuro nas definições. |
| Valores | Teclado numérico próprio dentro da bottom sheet. |
| Widgets | "Saldos" (2×2 e 4×2) e "Objetivo" (2×2). O + abre a sheet de registo sem abrir a app. |
| Bloqueio | Pede ao abrir e ao voltar depois de mais de 1 minuto em segundo plano. |
| Recentes | Miniatura escondida só com o bloqueio ligado. |
| Widgets com bloqueio | Mostram valores. O + não pede desbloqueio e a sheet aberta pelo widget mostra os nomes dos saldos, sem valores. |
| Assinatura | Chave própria da Oiko, guardada fora do repositório. |
| Ícone | Conceito B, Ómicron. As três camadas são geradas por `design/icon/concepts.mjs`. |
| Primeira abertura | Entra direto no estado vazio. |
| Prazo de um objetivo | Mostra quanto falta por mês. |
| Fonte | Google Sans Flex. |
| Ícones | Material Symbols Rounded, Fill 1, peso 600. |
| Cantos | Sempre squircle, com suavização de 60%. |
| Apagar um saldo com transferências | Do lado do saldo que fica, a transferência passa a entrada ou saída simples. Apagar um saldo nunca muda o valor de outro. |

## Cor

Dynamic Color com `dynamicLightColorScheme` e `dynamicDarkColorScheme`. O S24 tem Android 14 ou mais recente, por isso não há paleta de recurso. Os papéis da cor são estes:

- `onSurface` e `onSurfaceVariant` para números e texto. O número herói é `onSurface`, sem cor de marca.
- `primary` para o FAB, o botão Guardar, o item ativo da barra de navegação e o indicador dos objetivos.
- `secondaryContainer` para as formas dos saldos, com a inicial do nome em `onSecondaryContainer`.
- `tertiary` só para dois estados: objetivo quase cumprido e meta atingida.
- `error` só para valores inválidos e erros de importação.
- `surface` no fundo, `surfaceContainer` nos grupos de lista e `surfaceContainerHigh` nas teclas do teclado.

As entradas e as saídas não usam verde e vermelho. O sinal (+12,50 € ou −3,20 €) diz o tipo, as entradas usam `primary` e as saídas `onSurface`. Assim a informação não depende só da cor.

Sem gradientes, sem sombras coloridas, sem vidro. A elevação faz-se com os tons de `surfaceContainer*`.

## Tipografia

Google Sans Flex variável (licença OFL), um só ficheiro em `res/font`. O texto da licença vai em Definições > Sobre. Todos os estilos de números usam algarismos tabulares (`fontFeatureSettings = "tnum"`). Na fase 1 confirmo no ficheiro da fonte que o `tnum` existe e que o eixo `wdth` chega a 75. O número animado não depende disso: cada algarismo ocupa uma caixa de largura fixa, por isso nunca salta.

| Papel | Tamanho / entrelinha | Peso | Onde |
|---|---|---|---|
| Número herói | 64 / 72 sp | 560 | total no ecrã Saldos, valor no detalhe de um saldo e de um objetivo |
| Número de registo | 56 / 64 sp | 500 | valor na sheet de registo |
| Título expandido | 32 / 40 sp | 600 | top app bars expandidas (Movimentos, Objetivos, Definições) |
| Valor em lista | 18 / 24 sp | 560 | linhas de saldos e de movimentos |
| Nome em lista | 16 / 24 sp | 400 | nome do saldo, nota do movimento |
| Secundário | 14 / 20 sp | 400 | nome do saldo por baixo de um movimento, prazos |
| Rótulo | 12 / 16 sp | 500 | cabeçalhos de dia, chips, barra de navegação |

Baseio-me nos estilos emphasized da `Typography` do Material 3 1.5.0 e ajusto os pesos com o eixo `wght`.

Quando um valor não cabe (1 234 567,89 € no herói), primeiro estreito a largura com o eixo `wdth`, de 100 até 75. Só depois baixo o tamanho, até 70%. O número nunca passa para duas linhas nem é cortado com reticências.

Quando o valor muda, o peso respira: vai de 560 a 700 e volta a 560, ao mesmo tempo que os algarismos rolam. O peso anda em passos de 20 para a app não criar um tipo de letra novo em cada frame.

## Formas

### Squircle a 60%

Todos os cantos arredondados usam uma `SmoothCornerShape`, subclasse de `CornerBasedShape`. O contorno vem do `graphics-shapes`: um `RoundedPolygon` com `CornerRounding(raio, smoothing = 0.6f)`. Entra no `MaterialExpressiveTheme(shapes = ...)` em todos os tamanhos, por isso os componentes do Material 3 ficam com squircle sem mais trabalho. O ícone usa o mesmo algoritmo (`design/icon/smooth.mjs` é uma cópia dele em JavaScript).

Escala: extraSmall 4, small 8, medium 12, large 16, largeIncreased 20, extraLarge 28, extraLargeIncreased 32, extraExtraLarge 48 dp. O "full" continua pílula.

Cada coisa tem o seu raio:

| Elemento | Raio |
|---|---|
| Grupo de lista | 28 dp por fora, 6 dp entre linhas (linhas separadas por 2 dp) |
| Bottom sheet | 28 dp em cima |
| Tecla do teclado | pílula em repouso, 16 dp enquanto está carregada |
| FAB | 20 dp, itens do FAB Menu em pílula |
| Campo de texto | 16 dp |
| Chip | 8 dp |
| Widget | 24 dp |

### Onde o squircle precisa de trabalho extra

- Pílulas e círculos ficam iguais. Quando o raio é metade do lado, não há reta para suavizar.
- `MaterialShapes` (formas dos saldos, selo da meta atingida): na 1.5.0, os arredondamentos destas formas são privados, por isso não dá para lhes mudar só o `smoothing`. Copio as definições das 17 formas que uso do código-fonte do Material 3 (licença Apache 2.0) e refaço-as com `smoothing = 0.6`. Ficam com os mesmos nomes e proporções, com os cantos mais suaves. Se preferires a geometria original da Google, é só trocar uma linha.
- O Glance só conhece raios simples. Nos widgets, o fundo, o botão e o anel são máscaras brancas tingidas com `ColorFilter.tint(GlanceTheme.colors.…)`. Assim acompanham o modo escuro e o wallpaper sem atualizar o widget.
- O Material 3 só anima a forma ao carregar quando ela é `RoundedCornerShape`. Com squircle, animo eu o raio com uma spring.

### Formas dos saldos

O seletor mostra 16 `MaterialShapes` numa grelha de 4 colunas: Circle, Square, Slanted, Arch, Pill, Oval, Diamond, Gem, Pentagon, Sunny, Cookie4Sided, Cookie6Sided, Clover4Leaf, Flower, Puffy e Ghostish. Ficam de fora Heart, Arrow e Triangle, que parecem setas de entrada e saída, e as formas pixeladas. Os nomes foram confirmados com `javap` na 1.5.0. A 17.ª forma é a SoftBurst, reservada para o selo da meta atingida.

Dentro da forma vai a inicial do nome, em Google Sans Flex, peso 600.

### Ícones

Material Symbols Rounded com FILL 1, wght 600, GRAD 0 e opsz 24. Gero vector drawables a partir dos SVG oficiais (licença Apache 2.0) e guardo-os em `res/drawable`. Não uso a `material-icons-extended`, que só tem peso 400 e já não é atualizada.

O Fill fica ligado também nos itens não selecionados da barra de navegação. A seleção vê-se pela pílula do indicador e pelo peso do rótulo.

Ícones previstos: `account_balance_wallet` (Saldos), `receipt_long` (Movimentos), `flag` (Objetivos), `add`, `south_west` (entrada), `north_east` (saída), `swap_horiz` (transferência), `balance` (acerto), `edit`, `delete`, `archive`, `unarchive`, `more_vert`, `arrow_back`, `close`, `check`, `backspace`, `calendar_today`, `notes`, `lock`, `download`, `upload`, `settings`, `language`, `drag_indicator`, `search`, `expand_more`. O `savings` fica de fora: é um porquinho-mealheiro.

## Movimento

`MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`. Uso os tokens assim:

- Posição, tamanho e forma: `defaultSpatialSpec` (com algum bounce). Elementos pequenos, como teclas e toggles, usam `fastSpatialSpec`. Transições de ecrã inteiro usam `slowSpatialSpec`.
- Cor e opacidade: `defaultEffectsSpec` e `fastEffectsSpec`, sem bounce.
- Não há durações fixas com easing linear, com duas exceções. A onda dos indicadores wavy avança a velocidade constante, como o próprio Material 3 faz. E no gesto de voltar é o dedo que marca o ritmo.
- A troca entre ecrãs sem nada em comum usa durações fixas, porque uma spring não sabe esperar que o ecrã antigo saia para o novo entrar.

| Momento | O que acontece |
|---|---|
| Valor muda | Cada coluna de algarismos rola: para cima se o valor sobe, para baixo se desce. Os algarismos que não mudam ficam parados. O peso respira. |
| Lista → detalhe do saldo ou do objetivo | Shared element da forma, do nome e do valor, com um crossfade no resto. O predictive back segue o dedo e desfaz a transição. |
| Entre ecrãs sem nada em comum | O antigo desaparece antes de o novo aparecer, para os textos nunca se sobreporem. |
| Voltar com o gesto, nesses ecrãs | O ecrã encolhe num cartão de cantos redondos e destapa o de baixo, escurecido. No fim do gesto, o cartão sai para o lado para onde o dedo vai, sem se desfazer, para nunca haver dois textos misturados. |
| Sheet que muda de altura | Ao abrir a nota, ou ao passar para uma transferência entre moedas, a sheet cresce ou encolhe até à altura nova, e as teclas com ela. Usa `defaultEffectsSpec`, sem bounce, para o campo da nota não ficar cortado. |
| FAB → FAB Menu | O + passa a × e os itens Entrada, Saída, Transferência e Acerto saem em cascata. |
| Tipo na sheet | Connected button group: o tipo selecionado fica em pílula e os outros com cantos de 8 dp. |
| Tecla carregada | O raio passa de pílula a 16 dp e volta com bounce ao soltar. |
| Valor inválido | O número treme na horizontal (spring), haptic REJECT e aparece o texto de erro. |
| Arrastar saldo | A linha levantada sobe dois tons de superfície, sem sombra colorida. Há um tick háptico em cada troca de posição. Ao largar, desliza até ao lugar. |
| Objetivo quase cumprido (90% ou mais) | Proposta: a onda fica mais alta (amplitude de 3 para 5 dp) e mais apertada (comprimento de 40 para 28 dp), anda ao dobro da velocidade e passa de `primary` para `tertiary`. Percebe-se que falta pouco sem ler nada. |
| Meta atingida | A onda alisa até ficar reta nos 100%. A forma do objetivo faz morph de círculo para SoftBurst, como um selo, com haptic CONFIRM e um toque curto. Aparece "Chegaste aos 1200 €.". Se a meta for atingida noutro ecrã ou pelo widget, aparece um cartão no topo do ecrã onde estás, que desaparece sozinho ao fim de 4 s. |

Com "Remover animações" ligado (`ANIMATOR_DURATION_SCALE` a 0), todas as springs passam a `snap()`, a onda fica parada e os algarismos trocam sem rolar. O Compose já respeita a escala na maior parte das animações, e eu forço-a nas infinitas. O gesto de voltar também não mexe nada: o ecrã ou a sheet fica quieto até largares o dedo. A app segue a opção na hora, mesmo que a ligues com ela aberta.

Ficam de fora as animações de entrada das listas ao abrir um ecrã, o parallax e qualquer animação decorativa no estado vazio.

### Haptics

| Quando | Constante |
|---|---|
| Movimento guardado | `CONFIRM` |
| Valor inválido, dígitos a mais | `REJECT` |
| Tecla do teclado | `KEYBOARD_TAP` (segue a definição do sistema) |
| Começar a arrastar | `LONG_PRESS` |
| Troca de posição a arrastar | `SEGMENT_FREQUENT_TICK` |
| Mudar tipo ou tema | `SEGMENT_TICK` |
| Meta atingida | `CONFIRM` e, se o S24 suportar, `VibrationEffect.Composition` com `PRIMITIVE_THUD` |

## Ecrãs

Os valores nos esboços são exemplos. Os números são sempre formatados pelo ICU segundo o idioma, nunca à mão. Em pt-PT, o separador de milhares só aparece a partir de 5 algarismos (1240,50 €, mas 12 000 JP¥ e 1 234 567,89 €), e o dólar aparece como US$. Os esboços seguem essa regra, mas o formato final confirma-se no telemóvel na fase 1.

### Saldos (início)

O total da moeda principal é o título de uma `LargeFlexibleTopAppBar`. Ao fazer scroll, encolhe para a barra pequena, que continua a mostrar o total. A moeda principal é a do primeiro saldo pela tua ordem. As outras moedas aparecem por baixo, mais pequenas, e nunca se somam.

```
                                     ⚙
Total
1326,70 €
312,00 US$ · 12 000 JP¥

╭────────────────────────────────────╮
│ (C) Conta à ordem        1240,50 € │
├────────────────────────────────────┤
│ (M) Mealheiro              86,20 € │
├────────────────────────────────────┤
│ (R) Revolut              312,00 US$ │
├────────────────────────────────────┤
│ (J) Viagem Japão        12 000 JP¥ │
╰────────────────────────────────────╯

Arquivados (1)                     ▾
                              ╭────╮
                              │ +  │   FAB Menu
                              ╰────╯
 [▣ Saldos]   Movimentos   Objetivos   Short Navigation Bar
```

Estados:

- Vazio (primeira abertura): sem total. "Ainda não tens saldos. Cria um para cada sítio onde guardas dinheiro." e o botão "Criar saldo". O FAB não aparece, porque não há onde registar.
- Um só saldo: o total e o saldo mostram o mesmo número, por isso o herói passa a dizer o nome do saldo ("Mealheiro") em vez de "Total".
- Muitos saldos: a lista faz scroll por baixo da barra encolhida e o FAB esconde-se ao descer.
- Valores enormes: estreita e depois encolhe, como descrito na tipografia.
- JPY e outras moedas sem decimais: "12 000 JP¥", sem ",00". A tecla decimal desliga-se no registo.
- Arquivados: grupo fechado no fim, fora dos totais. Um saldo arquivado não recebe movimentos.

### Detalhe de um saldo

```
←                              ✎  ⋮
        ✿                ← forma a 96 dp (shared element)
    Mealheiro
     86,20 €             ← número herói
  Objetivo Viagem · 72 %

Hoje
  Café                        −1,20 €
Ontem
  Acerto                      +3,20 €
Sábado, 19 de dezembro
  De Conta à ordem           +50,00 €

   ╭──────────────────────────────╮
   │ ↙ Entrada  ↗ Saída  ⇄  ⚖    │   Horizontal Floating Toolbar
   ╰──────────────────────────────╯
```

A Floating Toolbar tem Entrada, Saída, Transferir e Acertar, com ícone e rótulo curto. Esconde-se ao descer na lista e volta ao subir. O menu ⋮ tem Arquivar e Apagar.

### Sheet de registo

```
╭──────────────────────────────────────╮
│ [ Entrada ][( Saída )][ Transferência ]│  connected toggle buttons
│                                      │
│               12,50 €                │  número de registo
│                                      │
│  (M) Mealheiro ▾      Hoje ▾    Nota │
│                                      │
│    ( 1 )    ( 2 )    ( 3 )           │
│    ( 4 )    ( 5 )    ( 6 )           │
│    ( 7 )    ( 8 )    ( 9 )           │
│    ( , )    ( 0 )    ( ⌫ )           │
│                                      │
│  [        Guardar        |  ▾ ]      │  Split Button
╰──────────────────────────────────────╯
```

- O Split Button (`SplitButtonLayout`) tem "Guardar" e, no menu, "Guardar e registar outro".
- "Nota" abre um campo de texto com o teclado do sistema, que esconde o teclado numérico enquanto escreves.
- A tecla decimal usa o separador do idioma (vírgula em português, ponto em inglês) e desliga-se em moedas sem decimais. Pressão longa no ⌫ apaga tudo.
- Limite de 12 algarismos inteiros e das casas decimais da moeda. O que passa do limite é rejeitado com haptic.
- Transferência: aparecem "De" e "Para". Se as moedas forem diferentes, aparece um segundo número ("Entrou") e por baixo a taxa: "1 € = 1,08 US$". Tocar num dos números passa o teclado para ele.
- Ao editar um movimento, a sheet abre preenchida e tem um botão Apagar.

### Acertar saldo

Sheet com o teclado e o valor atual já escrito. Por baixo: "Acerto de +3,20 €" ou "Acerto de −1,80 €", que se atualiza enquanto escreves. Se o valor for igual ao atual, o botão Guardar fica desligado e explica "O valor é igual ao atual.".

Ao editar um acerto antigo, escreves o valor que o saldo tinha logo a seguir a esse acerto, e a app recalcula a diferença. A data e a nota não se editam. Se a diferença der zero: "Assim o acerto fica a zero. Se não faz falta, apaga-o."

### Criar e editar saldo

Ecrã inteiro com uma `MediumFlexibleTopAppBar`:

- Pré-visualização da forma a 96 dp, que faz morph para a forma nova quando escolhes outra.
- Nome.
- Moeda: abre uma lista com pesquisa. Em cima aparecem as moedas que já usas, depois todas as ISO 4217 ativas por nome ("Euro · EUR"). A moeda por defeito é a do telemóvel. Depois do primeiro movimento a moeda fica fixa: "A moeda não muda depois do primeiro movimento."
- Forma: a grelha de 16.
- Valor inicial (só ao criar): fica registado como primeiro acerto.

### Movimentos

`MediumFlexibleTopAppBar` "Movimentos". Por baixo há uma fila de chips: "Saldo ▾" e depois Todos, Entradas, Saídas, Transferências e Acertos (escolha única). Os movimentos agrupam-se por dia, com cabeçalhos fixos ao fazer scroll: "Hoje", "Ontem", "Sábado, 19 de dezembro" e, para anos anteriores, "19 de dezembro de 2025".

```
Hoje
  (M) Café                    −1,20 €
      Mealheiro
  (C) Conta à ordem → Revolut
      50,00 € → 54,00 US$
```

O título da linha é a nota ou, sem nota, o tipo ("Saída"). Tocar abre a sheet de edição, já preenchida e com "Apagar" ao lado de "Guardar". Com um saldo escolhido no filtro, e no detalhe de um saldo, as linhas mostram o efeito nesse saldo ("De Conta à ordem", +50,00 €) e não repetem o nome dele. Apagar mostra o snackbar "Movimento apagado" com "Anular". Não há swipe para apagar, para evitar apagar sem querer.

Estado vazio: "Ainda não há movimentos. Regista o primeiro com o botão +." Com filtros e sem resultados: "Nenhum movimento com estes filtros." e o botão "Limpar filtros".

### Objetivos

Lista agrupada. Cada linha tem o nome, "840 € de 1200 €", um `LinearWavyProgressIndicator` e a linha do prazo. Os objetivos cumpridos ficam num grupo à parte, "Cumpridos", com a forma de selo.

Detalhe: `CircularWavyProgressIndicator` a 240 dp com a percentagem dentro, o valor em número herói por baixo e depois:

- Com prazo: "Faltam 340 € · 85 € por mês até março".
- Sem prazo: "Faltam 340 €".
- No último mês: "Faltam 340 € até 10 de janeiro", porque "por mês" já não diz nada.
- Prazo passado: "O prazo acabou a 31 de março."
- Cumprido: "Chegaste aos 1200 €." e a data em que chegaste.

Quanto por mês: meses que faltam = dias até ao prazo a dividir por 30,4375, arredondado para cima (mínimo 1). O valor por mês arredonda para cima na unidade mínima da moeda. O mês leva o ano quando faltam 11 meses ou mais.

Um objetivo cumprido fica cumprido mesmo que o saldo desça depois (gastaste o dinheiro na viagem, que era a ideia). O menu tem "Reabrir objetivo". Se o saldo já tiver chegado à meta, reabrir pede uma meta nova, senão o objetivo ficava logo cumprido outra vez.

O detalhe tem o botão "Registar entrada", que abre a sheet já com o saldo do objetivo. Só nos objetivos é que os valores redondos aparecem sem cêntimos ("840 €").

Criar objetivo: nome, meta, saldo (só aparecem os saldos sem objetivo, e a moeda vem deles) e prazo opcional com o `DatePicker`. A meta tem de ser maior do que o valor atual do saldo. O saldo não se troca depois, e num objetivo cumprido só se edita o nome. Estado vazio: "Ainda não tens objetivos. Um objetivo segue o valor de um saldo até à meta."

### Definições

`MediumFlexibleTopAppBar` "Definições", com grupos:

- Aspeto: Tema, com um connected button group Sistema, Claro e Escuro.
- Idioma: "Idioma da app" abre o seletor de idioma por app do Android.
- Privacidade: interruptor "Bloquear a app", com a descrição "Pede a impressão digital ou o PIN ao abrir e depois de 1 minuto fora da app.". Para ligar, tens de te autenticar uma vez. Se o telemóvel não tiver bloqueio de ecrã, o interruptor fica desligado com "Configura um bloqueio de ecrã no telemóvel para usares isto."
- Cópia de segurança: "Exportar cópia", "Importar cópia" e "Exportar movimentos (CSV)".
- Sobre: versão e licenças (Google Sans Flex, OFL; Material Symbols, Apache 2.0). Um toque numa licença mostra o texto completo.

### Bloqueio

Enquanto a app está bloqueada, o conteúdo nem chega a ser desenhado. O ecrã mostra o ícone, "A Oiko está bloqueada" e o botão "Desbloquear". O `BiometricPrompt` abre sozinho, com o título "Desbloquear a Oiko", aceita `BIOMETRIC_STRONG` ou a credencial do dispositivo. Se cancelares, não volta a abrir sozinho até saíres da app e voltares: fica o botão.

O minuto conta desde que a app sai do ecrã, com um relógio que não muda com a hora do telemóvel. Rodar o ecrã não bloqueia. Ao desbloquear, voltas ao ecrã onde estavas, mas uma sheet que estivesse aberta fecha-se.

O bloqueio impede que alguém com o teu telemóvel na mão abra a app. Não cifra os dados: isso já é feito pelo Android.

### Importar cópia

O ficheiro escolhido pelo Storage Access Framework é lido e validado antes de mudar alguma coisa. Enquanto lê, aparece um `LoadingIndicator`. Depois abre uma sheet:

```
Substituir os dados?
Esta cópia é de 21 de dezembro de 2026 e tem
4 saldos, 213 movimentos e 2 objetivos.
Tudo o que está agora na app vai ser apagado.

          [Cancelar]   [Substituir]
```

Erros possíveis, cada um com o botão "Escolher outro ficheiro":

- "Este ficheiro não é uma cópia da Oiko."
- "Esta cópia é de uma versão mais recente da Oiko. Atualiza a app primeiro."
- "A cópia está danificada: 3 movimentos apontam para um saldo que não existe."
- "A cópia tem uma moeda desconhecida: XYZ."
- "A cópia está danificada.", para tudo o resto que a app nunca escreveria: um ficheiro cortado, ids repetidos, valores impossíveis, dois objetivos no mesmo saldo.
- "O telemóvel não conseguiu abrir este ficheiro."

A sheet volta a aparecer depois de rodar o ecrã ou de desbloquear a app. No fim, um snackbar diz "Dados substituídos". Se a escrita falhar, os dados ficam como estavam. Um "Anular" que ainda estivesse no ecrã desaparece, para não misturar dados antigos com os novos.

### Widgets

Usam o `GlanceTheme`, que segue as cores dinâmicas.

```
Saldos 2×2          Saldos 4×2                       Objetivo 2×2
╭──────────╮        ╭──────────────────────────╮      ╭──────────╮
│ Total    │        │ Conta à ordem  1240,50 € │      │  ◜72%◝   │
│ 1326,70 €│        │ Mealheiro        86,20 € │      │  Viagem  │
│      [+] │        │ Revolut       312,00 US$ │      │ faltam   │
╰──────────╯        │                     [+]  │      │ 340 € [+]│
                    ╰──────────────────────────╯      ╰──────────╯
```

- O widget "Saldos" é um só, redimensionável (`SizeMode.Responsive`). Mostra até 4 saldos pela tua ordem.
- O widget "Objetivo" pede o objetivo quando o adicionas. O anel de progresso é uma máscara com a onda, tingida com as cores do tema, porque o Glance não tem indicador wavy. A onda não se mexe no widget.
- Tocar no corpo abre a app. O + abre uma activity transparente com a sheet de registo por cima do ecrã principal. Essa sheet mostra os nomes dos saldos mas não os valores.
- Os widgets atualizam-se sempre que os dados mudam.
- A letra é a do sistema, porque o Android não deixa um widget usar uma letra própria. As cores seguem o modo escuro do sistema, mesmo que a app tenha outro tema escolhido.
- Um valor nunca aparece cortado: se não couber, a letra diminui. Com a letra do sistema muito grande, o "Saldos" mostra menos saldos e o anel do "Objetivo" encolhe para dar lugar ao texto. A exceção é mudares a letra ou o idioma com a app fechada: o widget só se refaz quando a app voltar a correr, por exemplo ao abri-la ou ao registar pelo +.
- Se o objetivo for apagado, o widget pede outro. Se anulares, volta sozinho.

## Textos

Português de Portugal e inglês, com todos os textos em `strings.xml` (`values/` em inglês, `values-pt/` em português), `plurals` para contagens e moeda formatada pelo locale (`android.icu.text.NumberFormat`).

Glossário fixo: saldo / balance, movimento / transaction, entrada / money in, saída / money out, transferência / transfer, acerto / adjustment, objetivo / goal, meta / target, anular / undo, cópia (de segurança) / backup.

| Onde | Português | English |
|---|---|---|
| Saldos vazio | Ainda não tens saldos. Cria um para cada sítio onde guardas dinheiro. | No balances yet. Create one for each place you keep money. |
| Botão | Criar saldo | Create balance |
| Movimentos vazio | Ainda não há movimentos. Regista o primeiro com o botão +. | No transactions yet. Add the first one with the + button. |
| Objetivos vazio | Ainda não tens objetivos. Um objetivo segue o valor de um saldo até à meta. | No goals yet. A goal follows one balance until it reaches the target. |
| Meta atingida | Chegaste aos 1200 €. | You reached €1,200. |
| Falta | Faltam 340 € · 85 € por mês até março | €340 to go · €85 a month until March |
| Prazo passado | O prazo acabou a 31 de março. | The deadline was March 31. |
| Apagar saldo | Apagar Revolut? Vão também 12 movimentos e o objetivo Viagem. | Delete Revolut? Its 12 transactions and the goal Viagem go too. |
| Transferências | As 2 transferências com Conta à ordem ficam lá como movimentos simples. | The 2 transfers with Conta à ordem stay there as regular transactions. |
| Nota criada ao apagar | Transferência para Revolut (apagado) | Transfer to Revolut (deleted) |
| Snackbar | Mealheiro apagado · Anular | Mealheiro deleted · Undo |
| Snackbar | Movimento apagado · Anular | Transaction deleted · Undo |
| Valor inválido | Escreve um valor maior que zero. | Enter an amount above zero. |
| Transferência | Escolhe dois saldos diferentes. | Pick two different balances. |
| Arquivar com valor | Mealheiro ainda tem 86,20 €. Enquanto estiver arquivado, fica fora dos totais. | Mealheiro still holds €86.20. While archived, it stays out of the totals. |
| Bloqueio | A Oiko está bloqueada | Oiko is locked |
| Botão | Desbloquear | Unlock |

Sem pontos de exclamação, sem emojis. Os botões começam por um verbo.

## Acessibilidade

- Com letra grande, o valor passa para baixo do nome nas linhas de saldos e de movimentos. Conta como grande acima de 130% num ecrã de 360 dp, ou menos se o tamanho do ecrã estiver ampliado.
- Nas sheets com teclado, o teclado e os botões estão sempre à vista. Se o ecrã for baixo ou a letra grande, a parte de cima desliza.
- TalkBack: uma linha de saldo lê-se "Mealheiro, 86,20 euros". O valor por extenso vem do `NumberFormatter` do ICU com `UnitWidth.FULL_NAME`. As formas são decorativas (sem descrição) e a linha inteira é um só elemento.
- A sheet de registo anuncia o valor enquanto o escreves ("Valor, 12,50 euros"), através de uma live region. As teclas têm descrições ("Apagar último algarismo").
- Os objetivos leem-se "Viagem, 840 de 1200 euros, 70 por cento".
- Com o TalkBack ou o Switch Access ligados, o "+" e a barra de ações do saldo não se escondem ao deslizar. O TalkBack passa por eles antes da lista.
- Arrastar um saldo para mudar a ordem tem alternativa no menu de ações do TalkBack: "Mover para cima" e "Mover para baixo".
- Os erros são lidos assim que aparecem. Títulos e datas são cabeçalhos, e as escolhas únicas leem-se como botões de opção.
- Alvos de toque com 48 dp no mínimo. As teclas do teclado têm 64 dp, ou 48 dp em ecrãs com menos de 700 dp de altura (840 dp numa transferência entre moedas).
- Contraste AA nos dois temas: texto a 4,5:1 e formas, ondas e campos a 3:1. As cores são do sistema, por isso uso só pares que o Material garante. As formas por escolher usam `outline`. O contorno dos chips e o fundo dos avatares ficam abaixo de 3:1, mas o texto que levam dentro passa.
- Fonte a 200%: os textos usam `sp` e o Android 14 já escala os tamanhos grandes de forma não linear. As linhas das listas crescem em altura, nada é cortado e o número herói usa a regra de estreitar e encolher. O teclado mantém o tamanho das teclas e só o texto cresce. Três sítios têm teto, porque o texto não cabia: a barra de ações do saldo (130%, ou 120% com o ecrã ampliado ao máximo), a barra de navegação (150%) e o calendário (150%, e reduzido para caber abaixo de 360 dp de largura, onde os dias ficam um pouco abaixo dos 48 dp).

## Dados

Dinheiro sempre em `Long`, nas unidades mínimas da moeda. As casas decimais vêm de `java.util.Currency.defaultFractionDigits` (EUR 2, JPY 0, BHD 3). Nunca uso `Double` nem `Float`. O teclado constrói o valor algarismo a algarismo como texto e converte-o para `Long` sem passar por vírgula flutuante.

Tabelas Room:

- `balance`: id, nome, código da moeda, chave da forma, posição, arquivado, criado em.
- `movement`: id, tipo (IN, OUT, TRANSFER, ADJUST), saldo, valor (positivo; no ADJUST tem sinal), saldo de destino e valor de destino (só TRANSFER), data (dia), nota, criado em.
- `goal`: id, nome, meta, saldo (único), prazo, cumprido em, posição, criado em.

Valor de um saldo = entradas − saídas − transferências que saem + valores de destino das transferências que entram + acertos. O cálculo é uma soma em SQL e chega à UI como `Flow`.

Apagar um saldo apaga os movimentos só dele e o objetivo ligado. As transferências com outros saldos não desaparecem desses saldos: do lado que fica, passam a saída (se o dinheiro saiu dele) ou entrada (se entrou), com o valor desse lado e a nota "Transferência para Revolut (apagado)" ou "Transferência de Revolut (apagado)". Assim, apagar um saldo nunca muda o valor de outro. O "Anular" repõe tudo como estava, incluindo as transferências.

A lógica do dinheiro (converter texto em unidades mínimas, somar, calcular quanto falta por mês, validar a cópia) é Kotlin puro com `java.util.Currency` e tem testes unitários na JVM. A formatação para o ecrã usa o ICU do Android, que não corre nesses testes, por isso verifico-a no telemóvel e num teste instrumentado.

Definições no DataStore: tema, bloqueio ligado.

### Formato da cópia (JSON, versão de esquema 1)

```json
{
  "app": "oiko",
  "schemaVersion": 1,
  "exportedAt": "2026-12-21T14:00:00Z",
  "balances": [{ "id": 1, "name": "Mealheiro", "currency": "EUR", "shape": "flower", "position": 0, "archived": false, "createdAt": "..." }],
  "movements": [{ "id": 1, "type": "ADJUST", "balanceId": 1, "amount": 8620, "toBalanceId": null, "toAmount": null, "date": "2026-12-01", "note": null, "createdAt": "..." }],
  "goals": [{ "id": 1, "name": "Viagem", "target": 120000, "balanceId": 1, "deadline": "2027-03-31", "reachedAt": null, "position": 0, "createdAt": "..." }]
}
```

Ao importar, valido: `app`, versão de esquema igual ou inferior à da app, ids únicos, referências que existem, moedas ISO 4217 válidas, valores dentro dos limites e no máximo um objetivo por saldo. A substituição corre numa só transação Room: ou entra tudo, ou nada.

O CSV dos movimentos segue a RFC 4180, em UTF-8, com as colunas `date,type,balance,currency,amount,to_balance,to_currency,to_amount,note`. A ordem é a das datas, da mais antiga para a mais recente, e o tipo é o do JSON (`IN`, `OUT`, `TRANSFER`, `ADJUST`). As datas vão em ISO e os valores em decimal com ponto, para abrir em qualquer folha de cálculo sem depender do idioma.

Nomes dos ficheiros: `oiko-2026-12-21.json` e `oiko-movimentos-2026-12-21.csv` (em inglês, `oiko-transactions-...`).

## Stack técnica

| Peça | Versão |
|---|---|
| Android Gradle Plugin | 9.5.3 (Kotlin integrado) |
| Kotlin | 2.5.0, com KSP 2.3.16 |
| Compose BOM | 2026.12.00 (Material 3 1.5.0, UI 1.13.1) |
| Navigation 3 | 1.2.2 (predictive back e shared elements) |
| Lifecycle | 2.11.1 |
| Activity Compose | 1.13.1 |
| Room | 2.8.5 |
| DataStore | 1.3.0 |
| kotlinx.serialization | 1.13.0 |
| Coroutines | 1.11.0 |
| Glance | 1.2.0 |
| graphics-shapes | 1.1.0 |
| JUnit | 4.13.2 |

minSdk 33, targetSdk e compileSdk 37. Injeção de dependências feita à mão, com um `AppContainer` na `Application`. A app não pede a permissão `INTERNET`, e confirmo isso no manifesto final. Declara para si a `VIBRATE`, por causa do toque de meta atingida, e a `USE_BIOMETRIC`, por causa do bloqueio. O WorkManager, de que o Glance precisa para desenhar os widgets, junta `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `RECEIVE_BOOT_COMPLETED` e `FOREGROUND_SERVICE`. O Android não pergunta nada sobre nenhuma delas, e sem `INTERNET` a app continua sem acesso à rede.

Na 1.5.0, `MaterialExpressiveTheme`, `MotionScheme`, Floating Toolbar, FAB Menu, Split Button, Button Group, Toggle Buttons, indicadores wavy, Short Navigation Bar e as top app bars flexíveis já são estáveis. Partes de `LoadingIndicator` e de `MaterialShapes` ainda pedem `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.

## Decisões que tomei sozinho

Revê estas, porque não as perguntei:

1. Formas dos saldos com a inicial do nome lá dentro.
2. Entradas em `primary` e saídas em `onSurface`, sem verde e vermelho.
3. As `MaterialShapes` também ficam com squircle a 60%, refeitas a partir do código-fonte do Material 3.
4. Saldo arquivado fica fora dos totais e não recebe movimentos. Os que já tem podem ser corrigidos ou apagados.
5. A moeda de um saldo fica fixa depois do primeiro movimento ou objetivo.
6. Objetivo cumprido fica cumprido mesmo que o saldo desça, e pode ser reaberto.
7. Editar e apagar movimentos com toque na linha, sem swipe.
8. "Guardar e registar outro" no Split Button.
9. Com um só saldo, o herói mostra o nome do saldo em vez de "Total".
10. CSV com ponto decimal e datas ISO, igual em qualquer idioma.
11. A cópia de segurança leva os dados mas não as definições (tema, bloqueio).
12. Duas builds: "Oiko Dev" para testes e a app verdadeira, para os meus dados de teste nunca se misturarem com os teus (ver PLAN.md).
13. A meta tem de ser maior do que o valor atual do saldo, ao criar e ao reabrir.
14. Botão "Registar entrada" no detalhe de um objetivo.
15. Um acerto edita-se pelo valor com que o saldo ficou, e não pela diferença: o teclado não tem sinal de menos.
16. A Floating Toolbar do saldo usa a cor do botão +, porque na cor das superfícies confundia-se com as linhas por baixo.
17. O + do widget "Saldos" abre a sheet em Saída. O do widget "Objetivo" abre em Entrada, já no saldo do objetivo.
18. No widget, um objetivo cumprido mostra o selo e fica sem o +, como no ecrã do objetivo.
19. Quando um registo pelo widget atinge a meta, o cartão aparece por cima do ecrã principal. Um toque no cartão abre a app e um toque ao lado fecha-o.
20. O bloqueio usa o `BiometricPrompt` do próprio Android e não a biblioteca do AndroidX: a partir do Android 13 faz o mesmo, com menos uma dependência.
21. Se tirares o bloqueio de ecrã do telemóvel, a Oiko deixa de pedir desbloqueio. De outra forma não havia maneira de te autenticares e ficavas sem acesso aos teus dados. Quando o voltares a pôr, volta a pedir.
22. Desligar o bloqueio não pede autenticação, porque para chegares ao interruptor a app já está desbloqueada.
23. A cópia não é cifrada: quem tiver o ficheiro consegue lê-lo, e a linha "Exportar cópia" diz isso. Uma palavra-passe esquecida deixava a cópia inútil.
24. O seletor de ficheiros mostra todos os ficheiros e não só os JSON, porque há sítios que guardam um `.json` sem dizer o que é. Se escolheres outra coisa, a app diz que não é uma cópia.
25. O widget "Objetivo" segue o número interno do objetivo. Depois de importares uma cópia de outro telemóvel, pode passar a mostrar outro objetivo, ou nenhum. Para escolheres outro, mantém o dedo no widget e toca no botão de configurar.
26. O tema é aplicado pela app e não pelo Android. Na 0.6.0 era o Android, e isso fazia-o esquecer o idioma escolhido para a app sempre que o telemóvel reiniciava.
27. O símbolo do ícone ficou a 88% do tamanho do conceito, com as mesmas proporções. No tamanho original enchia o círculo e parecia maior do que os ícones da Google ao lado.
28. O crossfade ficou só entre uma lista e o seu detalhe, onde há elementos que voam de um ecrã para o outro. Nas Definições, nas licenças e nos ecrãs de editar só misturava dois textos, e saiu.
29. As etiquetas da barra de navegação, da barra de ações do saldo e do calendário não chegam aos 200%. A 200% as palavras tocavam-se ou saíam do ecrã.
30. No seletor de forma, as formas por escolher passaram de `secondaryContainer` para `outline`. Antes mal se distinguiam do fundo.
