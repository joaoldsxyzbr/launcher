# Medir fluidez do Launcher

**O celular físico decide se a mudança melhorou a experiência.** O emulador só ajuda a detectar regressões, comparando no mesmo AVD. Não misture números dos dois.

## Preparar

- Use a versão que você realmente usa, de preferência um APK de release; compare dois APKs do mesmo tipo de build e sem depurador anexado.
- Mantenha o mesmo aparelho, versão do Android, taxa de atualização, orientação e lista de apps. Faça as rodadas sem gravação de tela ou downloads em segundo plano; se o aparelho esquentar, espere esfriar. Não limpe os dados da prévia.
- O coletor requer Python 3 e `adb` no PATH. Use somente um celular USB **já autorizado** ou um emulador Android já em execução. O coletor não autoriza conexões, não instala APKs nem troca seu launcher padrão. Use `--alvo emulador` explicitamente no AVD.
- Sem ADB já autorizado, faça primeiro a checagem manual: abra a prévia pelo ícone, espere a lista ficar utilizável, percorra a lista para baixo e para cima e repita o gesto no índice lateral. Compare se os ícones surgem sem piscar e se o índice acompanha o dedo. Sem ADB, não atribua tempos em ms ou FPS a essa checagem.

## Abertura

Execute com a tela desbloqueada e com outro launcher ainda como padrão:

```powershell
py -3 testes/medir-fluidez.py --alvo celular-usb abertura
```

Em macOS/Linux, use `python3` no lugar de `py -3`. Em cada uma das cinco aberturas a frio, `am start -S -W` encerra **somente a prévia** antes de abri-la pelo componente do ícone. O coletor recusa esse teste se detectar a prévia como tela inicial padrão ou não conseguir identificar o estado. Não mede o botão Início nem altera essa preferência.

O resultado mostra os cinco valores de `TotalTime` e sua mediana (TTID: tempo até a primeira tela desenhada). Como a lista de apps carrega depois, isso **não** mede quanto tempo leva para a tela ficar utilizável ou os ícones aparecerem. Confira isso manualmente em separado.

## Rolagem

Abra a prévia normalmente. Use `⋯` para abrir a lista completa, fique no topo e execute:

```powershell
py -3 testes/medir-fluidez.py --alvo celular-usb rolagem
```

Faça uma ida e volta de aquecimento sem contabilizar. Volte ao topo e pressione Enter no terminal. Quando aparecer **JÁ**, role pelo corpo da lista (não pelo índice) seis vezes para baixo e seis para cima, num ritmo consistente, em 15 s. Se um deslize não mover a lista ou outra janela aparecer, descarte a rodada. Faça cinco rodadas por APK; anote também se sentiu travadas. O índice lateral é outro gesto: avalie-o separadamente em vez de misturar as amostras.

O coletor zera a estatística gráfica **só da prévia** antes de cada rodada e mostra o total de quadros, quantos o Android marcou como atrasados, a porcentagem e os percentis p50/p95/p99. Compare a mediana e a variação das cinco rodadas. Menor é melhor, mas um resultado isolado, poucas dezenas de quadros ou diferença menor que a variação normal não comprovam ganho. Os números de renderização não são FPS nem tempo total entre dedo e atualização visível.

## O que fica no aparelho

Não há telemetria, capturas de tela, lista de apps, nomes, serial ou envio automático. O coletor processa a saída do diagnóstico restrito a este pacote e escreve no terminal apenas números, tipo de alvo e cenário. Para comparar, basta guardar ou compartilhar as linhas JSON que você escolher. O script não modifica arquivos do app nem habilita depuração USB.

Teste local do coletor (sem aparelho): `python3 -B -m unittest discover -s testes -p test_medir_fluidez.py`.

Referências do Android: [Tempo de inicialização: TTID e TTFD](https://developer.android.com/topic/performance/vitals/launch-time?hl=pt-br), [Diagnóstico por pacote com gfxinfo](https://developer.android.com/tools/dumpsys?hl=pt-br), [Android Debug Bridge](https://developer.android.com/tools/adb?hl=pt-br).
