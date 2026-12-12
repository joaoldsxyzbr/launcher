# Laboratório de latência da busca

## Reprodução

Abra a Action **Laboratório de latência da busca** da branch de experimento. O cenário usa um AVD Pixel 6 API 35, x86_64, aceleração KVM, renderização SwiftShader, animações mantidas. O APK de fixture registra 500 aliases sintéticos com nomes previsíveis; não instala 500 APKs nem simula seus processos. A validação grava número de aliases pré-existentes e a instrumentação grava o total projetado. O aplicativo e seu runner de testes são instalados somente nesse AVD.

A coleta tem 32 consultas/condição (8 aquecimentos excluídos por condição), com ordem rotativa, baseada no mesmo catálogo. A etapa de CPU roda separadamente, confinada à thread principal num lote, olhando o mesmo índice e consultas; não pré-aquece a cache com a próxima consulta da UI. Não há exclusão seletiva de amostra lenta: dados ausentes ou incoerentes falham a execução. Os percentis são nearest rank. O artefato guarda dados brutos, quantis em nanossegundos, catálogo e fingerprint.

- **Tecla**: `KeyEvent` injetado diretamente no EditText. **Acento/typo/ausente**: `InputConnection.commitText` chamado no processo, logo sem custo do teclado do usuário ou IPC de entrada. **Colar**: caminho do menu de contexto do EditText e clipboard criado antes da janela cronometrada.
- **Entrada**: intervalo de fila da instrumentação, de injeção até o TextWatcher, dos TextWatchers (inclui a atualização síncrona da lista) e da chamada completa. Nenhum desses intervalos mede transporte de toque físico.
- **Primeiro**: da injeção até o primeiro commit de frame com a consulta e o resultado esperados (confere linhas do adapter e views visíveis). **Estável**: segundo commit com a mesma lista; a instrumentação pede um quadro adicional para confirmação, não para inferir atraso percebido. Commit indica submissão de frame, não apresentação na tela; não se mede a chegada dos ícones.
- **CPU**: chamada isolada a `Busca.Indice.buscar` via reflexão, exclui IME, TextWatcher, layout e renderização; inclui leve custo do método de instrumentação.

Não comparar números absolutos entre runners, não extrapolar para toque físico e não tratar nomes sintéticos como amostra representativa de todos os celulares. Se o cálculo cruzar o limite de 4 ms no p95, primeiro investigar a relação com quadros lentos no mesmo AVD. Só então considerar implementar um candidato e compará-lo com baseline, intercalando o mesmo fixture no mesmo ambiente.
