# GyroMouse — mouse virtual giroscópico

[English](../README.md) | [简体中文](README.zh-CN.md) | [繁體中文](README.zh-TW.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Español](README.es.md) | [Italiano](README.it.md) | **Português** | [Русский](README.ru.md)

**Traga de volta à vida um telefone com a tela sensível ao toque quebrada.**

O GyroMouse é um aplicativo de acessibilidade que permite operar completamente um telefone Android sem nunca tocar na tela: **incline o telefone** para mover um ponteiro, use as **teclas de volume** para tocar e arrastar, e **dê um movimento rápido** no telefone para acionar Voltar e Início. Funciona em qualquer aparelho Android 8.0+ com a tela sensível ao toque quebrada mas o display intacto, desde que a configuração inicial possa ser feita com um mouse externo ou ADB.

## Recursos

| Ação | Gesto |
|------|-------|
| Mover o ponteiro | Inclinar o telefone (o ponteiro rola para o lado abaixado; mais inclinação = mais rápido) |
| Tocar | Volume +, toque curto |
| Pressão longa | Volume +, toque longo (≥ 0,45 s) |
| Arrastar / deslizar | **Segurar volume − + inclinar** (soltar = levantar o dedo) |
| Recentralizar | Volume −, toque curto (a pegada atual vira o neutro; o ponteiro volta ao centro) |
| Voltar | Movimento rápido para a esquerda |
| Início | Movimento rápido para baixo |

Outros destaques:

- **Independente do aparelho**: tamanho e velocidade do ponteiro são escalados por densidade (dp) — mesma sensação em qualquer resolução; retrato e paisagem suportados
- **Configurações no app**: sensibilidade (30–300%), gestos rápidos liga/desliga, força de acionamento (50–200%) — efeito imediato
- **Multilíngue**: 17 idiomas, com inglês como reserva
- **Sobrevivência agressiva**: notificação permanente + wake lock + watchdog (reativa o serviço se o sistema o matar) + início automático no boot
- **Compatível com Direct Boot**: após reiniciar, o ponteiro funciona **antes do primeiro desbloqueio** — essencial para digitar o PIN
- **Zero dependências**: Java puro, sem bibliotecas de terceiros, APK minúsculo

## Como funciona

- **Overlay do ponteiro**: uma janela de acessibilidade `TYPE_ACCESSIBILITY_OVERLAY` que não intercepta eventos de toque
- **Detecção de postura**: `TYPE_GAME_ROTATION_VECTOR` (fusão giroscópio + acelerômetro, sem deriva de magnetômetro; reserva em `TYPE_ROTATION_VECTOR`); a inclinação relativa à postura neutra calibrada vira velocidade via zona morta e ganho
- **Injeção de entrada**: `AccessibilityService.dispatchGesture()` para toques, pressões longas e arrastos contínuos (`StrokeDescription.continueStroke`) — sem root
- **Captura das teclas de volume**: filtragem de eventos de tecla da acessibilidade (`FLAG_REQUEST_FILTER_KEY_EVENTS`)
- **Detecção de movimentos rápidos**: um listener giroscópico permanente monitora a velocidade angular; pico positivo em Z = esquerda (Voltar), pico negativo em X = baixo (Início). Os limiares padrão vêm de dados de gestos reais gravados e ficam bem acima do uso normal; após acionar, o ponteiro congela por 0,7 s e um período refratário de 0,9 s evita acionamentos duplos

## Requisitos

- Android 8.0 (API 26) ou mais recente
- Sensor de vetor de rotação (praticamente todos os telefones; gestos rápidos exigem também giroscópio)
- **Uma** das opções abaixo para a configuração inicial:
  - Mouse USB-C / OTG (o mais simples — plug-and-play, suportado nativamente pelo Android)
  - Computador com ADB (a depuração USB precisa ter sido ativada antes da tela quebrar)

## Instalação

### Opção A: mouse externo (sem computador)

1. Instale o APK com o mouse (compile você mesmo ou baixe das Releases)
2. Abra o GyroMouse, toque em «Abrir configurações de acessibilidade» e ative o serviço **Ponteiro GyroMouse**
3. Quando o ponteiro aparecer, desconecte o mouse — inclinação + teclas de volume assumem

### Opção B: ADB (sem hardware extra)

```bash
# Instalar
adb install app-debug.apk

# Ativar o serviço sem tocar na tela
adb shell settings put secure enabled_accessibility_services com.gyromouse.app/com.gyromouse.app.GyroMouseService
adb shell settings put secure accessibility_enabled 1
```

### Fortemente recomendado: reforço via ADB (sobrevivência e autorrecuperação)

Estes comandos únicos permitem que o watchdog reative o serviço após ser morto e isentam o app dos cortes de economia de bateria. Sobrevivem a atualizações:

```bash
# Permitir que o app reescreva a configuração de acessibilidade
adb shell pm grant com.gyromouse.app android.permission.WRITE_SECURE_SETTINGS

# Exibir a notificação permanente
adb shell pm grant com.gyromouse.app android.permission.POST_NOTIFICATIONS

# Lista branca de otimização de bateria + isenções em segundo plano
adb shell dumpsys deviceidle whitelist +com.gyromouse.app
adb shell cmd appops set com.gyromouse.app RUN_ANY_IN_BACKGROUND allow
adb shell cmd appops set com.gyromouse.app RUN_IN_BACKGROUND allow
```

### Sistemas Android fortemente personalizados

Alguns fabricantes trazem gerenciadores agressivos de inicialização de apps que matam serviços em segundo plano apesar das configurações acima. Se o seu sistema tem uma tela de «gerenciamento de inicialização de apps» / «início automático», mude o GyroMouse para **gerenciamento manual** e permita início automático, início secundário e atividade em segundo plano.

## Dicas

- Depois de mudar a forma de segurar o telefone, toque curto em volume − para recentralizar na nova pegada
- Gestos rápidos disparando sem querer (ou nunca)? Ajuste a «força de acionamento» no app, ou desligue-os
- Entrada de texto: clique no teclado da tela com o ponteiro; ditado por voz funciona bem para textos longos
- Na mesa, o [scrcpy](https://github.com/Genymobile/scrcpy) espelha e controla o telefone pelo computador; o GyroMouse cobre o resto

## Compilando do código-fonte

Um projeto Android Gradle padrão — abra no Android Studio, ou:

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Sem dependências de terceiros; `compileSdk 36 / minSdk 26 / targetSdk 34`.

## Ajuste dos gestos rápidos (avançado)

Os limiares variam de pessoa para pessoa. O serviço pode gravar dados brutos dos sensores para análise offline:

```bash
# Iniciar gravação (giroscópio + aceleração linear, ~400 Hz, CSV)
adb shell am broadcast -a com.gyromouse.RECORD_START --es label mygesture
# ... realize o gesto várias vezes ...
adb shell am broadcast -a com.gyromouse.RECORD_STOP

# Recuperar os dados (formato: timestamp_ns,type(G/A),x,y,z)
adb pull /storage/emulated/0/Android/data/com.gyromouse.app/files/
```

Analise o eixo dominante e o pico de cada gesto, depois ajuste `FLICK_BACK_Z` / `FLICK_HOME_X` em `GyroMouseService.java`. Arrasto e detecção de gestos ficam suspensos durante a gravação.

## Limitações conhecidas

- A autorização inicial de acessibilidade não pode ser totalmente contornada — é o design de segurança do Android; um telefone sem depuração USB e sem mouse OTG não pode ser configurado
- Eventos de teclas de volume injetados via ADB (`input keyevent`) driblam o filtro de teclas — teste com os botões físicos
- O wake lock permanente prioriza «nunca ser morto» sobre a bateria; o aparelho alvo costuma ficar na tomada
- O ponteiro funciona no teclado de PIN da tela de bloqueio (Direct Boot), mas algumas telas de bloqueio de fabricantes podem restringir gestos injetados

## Licença

[MIT License](../LICENSE)
