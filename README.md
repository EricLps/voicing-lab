# Voicing Lab

Aplicativo desktop nativo em Java para estudo prático de **voicings sofisticados para piano/teclado**, condução de vozes (*voice leading*), re-harmonização interativa, dedilhados e percepção auditiva — com suporte a **USB-MIDI**, **teclado do PC (QWERTY)** e modos **sem instrumento**.

---

## Principais Recursos

- **10 Modos de Estudo Integrados**
  1. **Lições (10 módulos / 40 acordes):** comparação *Antes → Depois*, blocos didáticos (*Por que soa bonito*, *Como montar nas mãos* com atalho de professor, *Onde usar*), 5 voicings (`Aberto`, `Fechado`, `Drop-2`, `Rootless`, `Inversão`) e progresso salvo.
  2. **Painel Harmônico:** acordes agrupados por função (*Tônica*, *Subdominante*, *Dominante*), modo *Cego*, construtor de progressão em linha única com sugestões retráteis de dedilhado e acordes de passagem.
  3. **Metrônomo 60fps:** barra de progresso suave, pré-aviso âmbar (`PRÓX`) no último tempo, compassos `4/4`, `3/4` e `2/4`, BPM `50–150` e editor de progressões próprias (2 a 8 compassos).
  4. **Input (Trilhas por Nota):** 12 trilhas (`C` a `B`) cobrindo **todos os 18 acordes** em 3 níveis (*Base*, *Bonitos*, *Avançados*), modo *Aleatório*, `Sustain`, `Dica`, `Auto`, histórico limitado e envio direto para *Dedilhados* ou *Minha Progressão*.
  5. **Tirar de Ouvido:** *Notas Básicas*, *Acordes Básicos* e *Acordes Bonitos*; modos *Sem Input* (digitar cifra BR/US/Jazz ou montar no teclado na tela) e *Com Input* (MIDI/QWERTY ao vivo), arpejo lento, nota tônica e meta de sessão.
  6. **Dedilhados:** 6 padrões com mão (`LH`/`RH`) e dedo sugerido (`1–5`), modo *Loop (Ouvir)* e *Treinar (Input)* nota a nota.
  7. **Voice Leading:** 8 pares essenciais montados com **2 notas na mão esquerda + 3 notas fechadas na direita**, inversão otimizada para maximizar âncoras, curvas Bezier 1-para-1 por mesma mão e **teclas divididas em duas cores** (azul + cor da mão que permanece).
  8. **Re-harmonizar & Passagens:** *Compositor de Cifra* centralizado (digitação ampla + preview ao vivo + seletor visual + estilo + BPM + compasso), substituições com base harmônica por acorde, botões `+` entre acordes com **Acordes de Passagem** e **Dedilhados / Frases de Ligação**.
  9. **Jam & Detector:** reconhecimento instantâneo do acorde tocado + 3 sugestões de continuação.
  10. **Workout 5m:** treino guiado em 2 fases (aquecimento + aceleração automática de `+5 BPM` a cada 2 voltas).

- **Padrão Brasileiro de Cifra por Padrão:** `C7M(9)`, `F7M(#11)`, `G7(13)`, `G7(4/9)`, `C6(9)`, `A7(#9/b13)`, `C(add9)`, `C7M/E` — com alternância instantânea para **US (`maj`)**, **Jazz (`Δ`)** e **`b | #`**.
- **Interface Moderna Arredondada & 5 Temas:** design flat matte com cantos arredondados consistentes, **5 temas trocáveis ao vivo** no botão de paleta da barra superior (**Obsidian**, **Midnight**, **Warm Studio**, **Nordic** e **Studio Light**), preferência salva automaticamente e contraste AAA verificado por teste.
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
└── ui/                         # FlatLaf matte, StudioIcons, PianoDockPanel, MainFrame
    └── views/                  # 10 modos + CifraComposerDialog
```

### Requisitos
- **Java 21+** (JDK 21 LTS ou superior)
- **Maven 3.9+**

---

## Build, Testes e Execução

```bash
# Compilar, executar todos os testes (unitários, integração, segurança e zero-alloc) e gerar o JAR
mvn clean test package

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

No menu superior **Piano ▾ → Som & Notação**, você pode carregar um arquivo `.sf2` ou `.dls` local. O carregamento ocorre em segundo plano fora da thread de interface e valida caminho local (bloqueando caminhos de rede UNC), tamanho máximo (`256 MB`), extensão permitida e cabeçalho `RIFF`/`sfbk` ou `DLS `. Caso falhe, o aplicativo preserva o áudio anterior ou retorna automaticamente ao sintetizador interno.

---

## Atalhos de Teclado

| Tecla | Ação |
|---|---|
| `Espaço` | Ouvir acorde / Play & Pausa (ou limpar notas no Input/Jam) |
| `↑` / `↓` | Transpor tom ±1 semitom |
| `←` / `→` | Passo anterior / próximo nas Lições |
| `V` | Trocar voicing nas Lições |
| `R` | Ocultar / Revelar desafio nas Lições |
| `Z..M` / `Q..U` | Tocar piano pelo teclado do PC (`C3–B4`) |
| `Esc` | Fechar popups / sair do modo Zen / parar reprodução |

---

## Licença

Copyright (c) 2026 **Eric Lopes Winkelmann**. Todos os direitos reservados. Consulte o arquivo [LICENSE](LICENSE).

Dependências de terceiros redistribuídas conforme suas respectivas licenças Apache 2.0 (mantidas em `META-INF/` no JAR): **FlatLaf** e **Gson**.
