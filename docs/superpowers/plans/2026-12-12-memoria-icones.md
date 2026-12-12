# Memória dos ícones e retorno ao Início: plano de execução

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans. Steps use checkbox syntax.

**Objetivo:** medir o custo de memória e o tempo de retorno ao Início no mesmo AVD Android 15, sem presumir que o cache atual precise de ajuste.

**Arquitetura:** APK sintético separado fornece 240 atividades-alias com imagens independentes. Um teste de instrumentação no APK de teste aciona a UI e mede amostras; o launcher de produção não recebe novos controles/telemetria. A coleta de PSS usa dumpsys, separado dos trechos cronometrados.

**Base:** `850d7c23e253c6e277f4bb092b9e4064a3906c76`.
**Escopo:** somente branch `experiencia/memoria-icones`; sem main, release, APK para o usuário, mudanças visuais, serviços ou permissões. Não limpar ícones em todo pause e não usar callback obsoleto.

### 1. Fixture e métricas
- [ ] Em `testes/gerar-catalogo-icones.py`, gerar APK separado com 240 aliases, alternando originais distintos e, em uma segunda variante, rasters dimensionados; não reutilizar um bitmap por todos. Conferir unicidade dos recursos e aliases no teste `testes/test_catalogo_icones.py`.
- [ ] Medir PSS total, native, Java, graphics com `dumpsys meminfo` e, quando mensurável, bytes de alocação dos bitmaps por identidade; não apresentar PSS do processo como tamanho do cache.
- [ ] Definir p95 por nearest rank (`ceil(0.95*n)`); verificar teste com 20 amostras, entradas vazias e resultados incompletos.

### 2. Rodada no AVD Android 15
- [ ] Em `app/src/androidTest/java/br/com/joaolds/launcher/MemoriaIcones.kt`, medir Home real com a role Home atribuída apenas no AVD. Cronometrar desde antes de keyevent Home até janela em foco e linha favorita realmente desenhada com ícone; registrar 20 retornos por variante. Registrar timeouts separadamente e invalidar trocas de PID. Não chamar isso de TTID.
- [ ] Registrar PSS inicial e após três percursos de ida e volta de lista, estabilização e 20 retornos. Verificar que o conjunto navegado atravessa 96 entradas e o catálogo expõe 240 aliases. Instalar e repetir A/B no mesmo AVD/imagem/densidade, alternando ordem quando viável.
- [ ] Rodar testes do harness e CI de emulador; registrar JSON, SHA, ambiente e limitações. Com fixture sintético não afirmar ganho em aparelho real.

### 3. Decisão
- [ ] Mudar representação do cache apenas se a economia superar o ruído em rodadas repetidas e o retorno p95 não piorar mais que 1 frame do AVD, sem regressão de visual. Se diferença não puder ser atribuída ao cache, preservar integralmente a produção e registrar lacunas. Não confundir limite 96 ou ConstantState com vazamento.
