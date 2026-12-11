# Medir a abertura e os gestos da prévia

No Android 15, o workflow "Medição e regressão de teclado Android" roda com animações ligadas, 50 atividades sintéticas, launcher de sistema antes de medir abertura e cinco amostras `am start -S -W` (TTID frio). Ele então inicia, cinco vezes, uma instrumentação de teste e guarda marcos separados:

- **Linhas:** primeiro frame submetido com linhas de app visíveis e habilitadas, após o catálogo inicial. Registra o tamanho da coorte.
- **Ícones:** o primeiro frame submetido com essa coorte ligada aos ícones finais da geração atual. A mesma chave pode aparecer numa View reciclada. Se um dos componentes da coorte não estiver visível ou não tiver o ícone final, a amostra não é aceita em vez de contar o placeholder.
- Os dois últimos tempos começam na entrada de `Activity.onCreate` (microssegundos). O teste não chama `reportFullyDrawn`; não são o TTFD oficial nem podem ser subtraídos do TTID, que vem de outra execução e tem outra origem. Frame submetido ainda não quer dizer pixels exibidos.

O relatório `medicoes/interacao-api35.json` separa durações de frame da régua, rolagem e abertura da busca por navegação Android. Cada janela começa com reset de `gfxinfo`; o p95 vem da janela, a mediana é dos p95, e o jank é ponderado pelo número de frames. A janela inclui quadros da animação perto do gesto, não é latência do dedo até o pixel nem inclui a renderização do processo do teclado. O relatório não serve para comparação entre máquinas ou promessa de FPS.

Nos ciclos de teclado, o teste abre Configurações do Android, aciona Home, faz o gesto de busca do Launcher e requer campo focado e IME visível **antes** de injetar texto; não toca no campo nem nas teclas. Verifica o texto e o resultado. O teste tenta os overlays de navegação de gestos e três botões do AVD e registra o acionamento de cada Home. Se a injeção de gesto/botão do sistema do AVD não voltar ao Launcher, usa `KEYCODE_HOME` para ainda exercitar o teclado nesse modo e registra `keyevent` (esse ciclo **não** valida o retorno por gesto/botão real). Modos indisponíveis são listados como não verificados.

## Telefone real

Use o coletor manual `testes/medir-fluidez.py` com ADB USB aprovado; nomes/ícones exigem a instrumentação equivalente de laboratório. Faça pelo menos 5 tentativas por cenário, antes/depois no mesmo aparelho, mesma taxa de atualização e escala de animação, sem carga de fundo, deixando o aparelho esfriar entre blocos. Para p95/jank, use a mesma janela de gestos. Para teclado: volte de um app por gesto ou botão, deslize de baixo para cima, confirme que o teclado abriu sem tocar no campo e digite. Registre falhas por modo e teclado. Não mude os overlays do aparelho com o script de AVD.

Referências: [FrameCommitCallback](https://developer.android.com/reference/android/view/ViewTreeObserver#registerFrameCommitCallback(java.lang.Runnable)), [TTID/TTFD](https://developer.android.com/topic/performance/vitals/launch-time), [gfxinfo](https://developer.android.com/topic/performance/vitals/render).
