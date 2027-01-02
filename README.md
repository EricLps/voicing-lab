# Voicing Lab

Aplicativo desktop nativo em Java para estudo prático de **voicings sofisticados para piano/teclado**, condução de vozes (*voice leading*), re-harmonização interativa, dedilhados e percepção auditiva — com suporte a **USB-MIDI**, **teclado do PC (QWERTY)** e modos **sem instrumento**.

---

## Principais Recursos

- **Seis áreas no topo:** *Hoje*, *Teoria* (Lições, Exercícios), *Voicings* (Aulas, Trilhas), *Praticar* (Ouvido, Condução, Arpejos, Ritmo), *Compor* (Rearmonizar, Grade, Jam) e *Livre*. Um clique na área abre a última tela usada nela; a barra cinza troca entre as telas irmãs e o botão **i** explica a tela atual. O app abre em *Hoje*, com um plano curto montado a partir do seu progresso real.
- **Telas de estudo**
  1. **Aulas (10 módulos / 40 acordes):** comparação *Antes → Depois*, blocos didáticos (*Por que soa bonito*, *Como montar nas mãos* com atalho de professor, *Onde usar*), 5 voicings (`Aberto`, `Fechado`, `Drop-2`, `Rootless`, `Inversão`) e progresso salvo.
  2. **Grade:** acordes agrupados por função (*Tônica*, *Subdominante*, *Dominante*), modo *Cego*, construtor de progressão em linha única com sugestões retráteis de dedilhado e acordes de passagem.
  3. **Ritmo:** barra de progresso suave, contorno do próximo acorde nas teclas no último tempo, compassos `4/4`, `3/4` e `2/4`, BPM `50–150` e editor de progressões próprias (2 a 8 compassos).
  4. **Trilhas:** mapa dos **18 acordes nos 12 tons**, que enche conforme você avança. Para dominar um acorde: 3 vezes de memória, 2 dentro de uma progressão e 1 nos exercícios, sem dica. Acordes descobertos em versões anteriores valem uma vez de memória.
  5. **Ouvido:** *Notas Básicas*, *Acordes Básicos* e *Acordes Bonitos*; modos *Sem Input* (digitar cifra BR/US/Jazz ou montar no teclado na tela) e *Com Input* (MIDI/QWERTY ao vivo), arpejo lento, nota tônica e meta de sessão.
  6. **Arpejos:** 6 padrões com mão (`LH`/`RH`) e dedo sugerido (`1–5`), modo *Loop (Ouvir)* e *Treinar (Input)* nota a nota.
  7. **Condução:** 8 pares essenciais montados com **2 notas na mão esquerda + 3 notas fechadas na direita**, inversão otimizada para maximizar âncoras, curvas ligando cada voz e **contorno do outro acorde** nas teclas.
  8. **Rearmonizar:** *Compositor de Cifra* centralizado (digitação ampla + preview ao vivo + seletor visual + estilo + BPM + compasso), substituições com base harmônica por acorde, botões `+` entre acordes com **Acordes de Passagem** e **Dedilhados / Frases de Ligação**.
  9. **Livre:** reconhecimento instantâneo do acorde tocado + 3 sugestões de continuação.
  10. **Jam (5 minutos):** treino guiado em 2 fases (aquecimento + aceleração automática de `+5 BPM` a cada 2 voltas).

- **Padrão Brasileiro de Cifra por Padrão:** `C7M(9)`, `F7M(#11)`, `G7(13)`, `G7(4/9)`, `C6(9)`, `A7(#9/b13)`, `C(add9)`, `C7M/E` — com alternância instantânea para **US (`maj`)**, **Jazz (`Δ`)** e **`b | #`**.
- **Aparência:** seis temas trocáveis ao vivo (**Estúdio**, **Azulejo**, **Vinho**, **Noite**, **Nogueira** e **Feltro**), fonte e formato dos botões. O tema fica salvo; todo texto tem contraste de pelo menos 4,5:1 em qualquer tema, verificado por teste. As quatro fontes (Instrument Sans, Bricolage Grotesque, Manrope e Atkinson Hyperlegible) vão dentro do jar, com as licenças em `src/main/resources/fonts`; nada é baixado. No piano, rótulos e marcadores crescem com a largura das teclas.
- **Cor só para as mãos:** azul é a esquerda e laranja a direita, nas teclas e nos marcadores de grau e nota acima do teclado.
- **Áudio de Baixa Latência & SoundFont:** sintetizador interno `StudioSynthEngine` **zero-allocation** (44,1 kHz / 16-bit estéreo, 48 vozes, *Piano*, *Rhodes*, *Felt*, *Pad*, reverb estéreo com bypass em silêncio e soft limiter) + suporte opcional a arquivos locais `.sf2` / `.dls`.
- **Segurança & Privacidade:** 100% offline, sem telemetria ou chamadas de rede, validação estrita de arquivos SoundFont (caminho canônico, bloqueio de UNC, extensão e assinatura RIFF/`sfbk`), limites de entrada no parser de cifras e persistência atômica em `~/.voicing-lab/state.json`.

---

## Arquitetura

```text
src/main/java/com/ericlopes/voicinglab/
├── VoicingLabApp.java          # Entry point (--version, --self-test, EDT launch)
├── theory/                     # Motor harmônico imutável (zero dependências de UI)
├── audio/                      # StudioSynthEngine (zero-alloc DSP) e SoundFontLoader
├── midi/                       # MidiInputManager (USB-MIDI EDT-safe com rate limit)
├── persistence/                # AppState sanitizado e StateRepository atômico (JSON)
└── ui/                         # FlatLaf matte, StudioIcons, StudioPopover, PianoDockPanel, MainFrame
    └── views/                  # Telas de estudo + ProgressionEditor
```

### Requisitos
- **Java 21+** (JDK 21 LTS ou superior)
- **Maven 3.9+**

---

## Build, Testes e Execução

```bash
# Compilar, executar todos os testes (unitários, integração, segurança e zero-alloc) e gerar o JAR
mvn clean test package

# Os testes de janela precisam de uma tela; em servidor Linux, use um display virtual
xvfb-run -a mvn test

# Verificar versão e diagnóstico headless (áudio + 216 voicings + persistência)
java -jar target/voicing-lab-1.0.0.jar --version
java -jar target/voicing-lab-1.0.0.jar --self-test

# Iniciar o aplicativo desktop
java -jar target/voicing-lab-1.0.0.jar
```

---

## Empacotamento Comercial (Windows `.exe` / `.msi`)

Com JDK 21+ instalado (`jpackage` incluído no JDK):

```bash
jpackage ^
  --type app-image ^
  --name "Voicing Lab" ^
  --app-version 1.0.0 ^
  --vendor "Eric Lopes" ^
  --input target ^
  --main-jar voicing-lab-1.0.0.jar ^
  --main-class com.ericlopes.voicinglab.VoicingLabApp ^
  --dest dist ^
  --java-options "-Xms64m" ^
  --java-options "-Xmx256m" ^
  --java-options "-XX:+UseG1GC" ^
  --java-options "-XX:MaxGCPauseMillis=10"
```

Para gerar instalador `.msi` ou `.exe`, troque `--type app-image` por `--type exe` (ou `--type msi`, requer WiX Toolset no Windows).

---

## SoundFont Opcional (`.sf2` / `.dls`)

No botão **Som e cifra** do topo, você pode carregar um arquivo `.sf2` ou `.dls` local. O carregamento ocorre em segundo plano fora da thread de interface e valida caminho local (bloqueando caminhos de rede UNC), tamanho máximo (`256 MB`), extensão permitida e cabeçalho `RIFF`/`sfbk` ou `DLS `. Caso falhe, o aplicativo preserva o áudio anterior ou retorna automaticamente ao sintetizador interno.

---

## Atalhos de Teclado

| Tecla | Ação |
|---|---|
| `Z..M` / `Q..U` | Tocar piano pelo teclado do PC (`C3` a `B4`), em qualquer tela |
| `Espaço` | Ouvir o acorde ou iniciar e parar |
| `↑` / `↓` | Transpor o tom em 1 semitom |
| `←` / `→` | Acorde anterior ou próximo em Aulas; em Trilhas as quatro setas andam pelo mapa |
| `Shift+V` | Trocar a abertura nas Aulas |
| `Shift+R` | Esconder ou mostrar as notas nas Aulas |
| `Tab` | Navegar pelos controles; `Espaço` e as setas passam a agir no controle em foco |
| `Esc` | Fechar o painel aberto, sair do modo Zen ou parar a reprodução |

---

## Licença

Copyright (c) 2026 **Eric Lopes Winkelmann**. Todos os direitos reservados. Consulte o arquivo [LICENSE](LICENSE).

Dependências de terceiros redistribuídas conforme suas respectivas licenças Apache 2.0 (mantidas em `META-INF/` no JAR): **FlatLaf** e **Gson**.
