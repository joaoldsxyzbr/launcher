# Plano: medição e regresso à busca do Launcher

> Agentes: execute as partes em ordem, mantendo as verificações reproduzíveis.

**Objetivo:** medir abertura em fases e fluidez de gestos; verificar se a busca abre o teclado após voltar de um app.
**Arquitetura:** execução isolada a partir da prévia `43ed9ed`, usando uma fixture do APK de testes e ferramentas ADB. Preservar `am start -S -W` para TTID. Não adicionar sondas à produção; o marco do catálogo não será rotulado como o TTFD oficial do Android.
**Spec:** `docs/medir-desempenho-ab.md`, mais a exigência de repetir app → Home → gesto → digitar sem tocar no campo.

## Restrições e pontos de revisão

- Android 15 no CI; nenhum ajuste de tema, permissão, atualização, main, release ou dados do usuário. Só o AVD descartável pode receber mudanças de navegação.
- Placeholder, cache obsoleto e ausência de uma amostra não são conclusão do marco. Coorte é a primeira leva de linhas de app habilitadas e visíveis na Home, sem forçar prefetch. Usar o caminho real de renderização e obter marca de frame, sem estimar a partir de polling do host.
- Separar TTID (Android) dos marcos internos com origem explícita, e duração de frame dos gestos de latência input→display; não inferir ganho no aparelho.
- Não confundir campo com foco ou injeção bem-sucedida com teclado visível. A fixture deve verificar os dois e o resultado de busca; falhas de navegação do ambiente não são tratadas como defeito de teclado.
- Nenhuma alteração em `Inicio.kt` sem reproduzir falha, avisar a frente de snapshot e criar teste red/green.

## Execução

1. [ ] Escrever contratos dos parsers e do relatório (marcos em ordem, campo ausente e janela de frames sem amostras). Rodar testes unitários antes do coletor; preservar coleta TTID já existente.
2. [ ] Instrumentar marcos de linhas/ícones no APK de teste, observar a coorte/associações e usar callback de frame submetido; registrar métricas numéricas com origem `elapsedRealtimeNanos` na criação da Activity, sem dados de catálogo. Validar no Android 15.
3. [ ] Coletar p95 e quadros com jank por janela de gesto em `gfxinfo`, entre reset/execução, sem misturar resultados de rolagem, busca e régua. Guardar relatórios no artefato do CI e documentar protocolo manual físico.
4. [ ] Automatizar retorno de app → Home → gesto de busca → IME visível → texto/resultados, repetido, testando navegação por gesto e três botões se os overlays do AVD estiverem disponíveis. Só corrigir abertura do IME se a sequência falhar por motivo reproduzido.
5. [ ] Rodar suíte e Android 15, verificar logs/artifacts, informar teste realizado e limites: sem resultado de fluidez no telefone sem medida comparável feita nele.
