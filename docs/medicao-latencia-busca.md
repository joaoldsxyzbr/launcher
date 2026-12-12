# Laboratório de latência da busca

## Reprodução

Abra a Action **Laboratório de latência da busca** da branch de experimento. O cenário usa um AVD Pixel 6 API 35, x86_64, aceleração KVM, renderização SwiftShader, animações mantidas. O APK de fixture registra 500 aliases sintéticos com nomes previsíveis; não instala 500 APKs nem simula seus processos. A validação grava número de aliases pré-existentes e a instrumentação grava o total projetado. O aplicativo e seu runner de testes são instalados somente nesse AVD.

A coleta tem 32 consultas/condição (8 aquecimentos excluídos por condição), com ordem rotativa, baseada no mesmo catálogo. A etapa de CPU roda separadamente, confinada à thread principal num lote, olhando o mesmo índice e consultas; não pré-aquece a cache com a próxima consulta da UI. Não há exclusão seletiva de amostra lenta: dados ausentes ou incoerentes falham a execução. Os percentis são nearest rank. O artefato guarda dados brutos, quantis em nanossegundos, catálogo e fingerprint.

- **Tecla**: `KeyEvent` injetado diretamente no EditText. **Acento/typo/ausente**: `InputConnection.commitText` chamado no processo, logo sem custo do teclado do usuário ou IPC de entrada. **Colar**: caminho do menu de contexto do EditText e clipboard criado antes da janela cronometrada.
- **Entrada**: intervalo de fila da instrumentação, de injeção até o TextWatcher, dos TextWatchers (inclui a atualização síncrona da lista) e da chamada completa. Nenhum desses intervalos mede transporte de toque físico.
- **Primeiro**: da injeção até o primeiro commit de frame com a consulta e o resultado esperados (confere linhas do adapter e views visíveis). **Estável**: segundo commit com a mesma lista; a instrumentação pede um quadro adicional para confirmação, não para inferir atraso percebido. Commit indica submissão de frame, não apresentação na tela; não se mede a chegada dos ícones.
- **CPU**: chamada isolada a `Busca.Indice.buscar` via reflexão, exclui IME, TextWatcher, layout e renderização; inclui leve custo do método de instrumentação.

Não comparar números absolutos entre runners, não extrapolar para toque físico e não tratar nomes sintéticos como amostra representativa de todos os celulares. Se o cálculo cruzar o limite de 4 ms no p95, primeiro investigar a relação com quadros lentos no mesmo AVD. Só então considerar implementar um candidato e compará-lo com baseline, intercalando o mesmo fixture no mesmo ambiente.

## Primeiro ensaio validado

[Run AVD Android 15 e dados brutos](https://github.com/joaoldsxyzbr/launcher/actions/runs/48966514545), com 519 atividades projetadas (500 aliases sintéticos e 19 atividades do AVD). 160 consultas UI e 160 chamadas isoladas medidas. Valores em ms, p50 / p95:

| Entrada | Cálculo, relógio de parede | Primeiro frame | Segundo frame coerente |
|---|---:|---:|---:|
| tecla | 0.30 / 5.48 | 104.18 / 188.59 | 173.63 / 339.49 |
| ime_acento | 0.32 / 21.58 | 93.53 / 187.16 | 190.31 / 291.70 |
| ime_typo | 0.41 / 4.26 | 82.03 / 177.36 | 173.45 / 270.69 |
| colar | 0.29 / 1.78 | 68.56 / 193.83 | 170.39 / 341.49 |
| ime_ausente | 0.42 / 13.21 | 94.66 / 166.26 | 146.99 / 243.45 |

O primeiro ensaio não tem atribuição de quadros lentos ao cálculo: seu relógio de parede inclui preempção/espera. Sem evidência causal ou comparativo de um candidato, produção mantida intacta. Um ensaio de controle misturando as duas fases falhou antes de medir CPU ([log](https://github.com/joaoldsxyzbr/launcher/actions/runs/48966932425)); foi detectada consulta vazia na fixture, não um defeito reproduzido no aplicativo. A tentativa de isolar dois blocos e coletar CPU ativa da thread ([log](https://github.com/joaoldsxyzbr/launcher/actions/runs/48967327104)) encerrou sem emitir amostras no AVD. A branch entrega a versão da ferramenta que completou o primeiro ensaio; não apresenta CPU ativa como medida. Se aparecer queixa em aparelho físico, o próximo passo é recolher um traço local de processamento e quadros antes de decidir se o algoritmo deve sair da UI.
