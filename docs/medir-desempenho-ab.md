# Comparar o desempenho da prévia A/B

## Executar TTID

Use um **AVD descartável, não o celular**. Mantenha o mesmo Android, perfil, RAM, resolução, animações, processador gráfico, launcher de sistema como HOME e mesma carga do computador nas duas versões. Use Android 15/API 35 e o mesmo tipo de build e assinatura. Compile A no commit `1460cea18be27d5e77d2e2be9df439e3d6e60dae` e B na integração candidata, em diretórios isolados. Guarde os dois SHAs de origem e APKs; o roteiro registra o SHA-256 de cada binário.

```bash
for n in 0 50 250 500; do
  AVD_DESCARTAVEL=1 bash testes/medir-ab.sh base.apk candidato.apk "$n" "ttid-$n.jsonl"
done
```

O roteiro troca **apenas** o APK do Launcher no AVD (os dados do Launcher de teste são apagados em cada troca), usa a fixture apenas se necessário, compara em blocos ABBA/BAAB e remove a fixture no fim. São 20 amostras frias por variante e cenário: processo reiniciado, não boot frio do Android. Cenário 0 é a imagem do AVD sem a fixture; 50/250/500 são **atividades sintéticas adicionais**, não o número total de apps da pessoa. A fixture usa um pacote, aliases com nomes distintos e um ícone de sistema comum; exercita tamanho de catálogo, não custo representativo de metadados e ícones de centenas de APKs independentes. O roteiro registra a contagem de atividades preexistentes reportada pelo shell, sem nomes; compare somente blocos com contagens iguais. No aparelho real, colecione separadamente conforme [medir-fluidez.md](medir-fluidez.md).

## Interpretar fases separadas

- **Primeiro desenho (TTID):** `TotalTime` de `am start -S -W` é o número coletado. Menor TTID não prova que a lista ficou utilizável nem que os ícones apareceram.
- **Nomes interativos:** em builds de medição, registrar uma vez depois do primeiro frame do catálogo publicado com pelo menos uma linha de app anexada, visível e habilitada no adaptador. Confirmar clique real separadamente usando uma atividade de teste, sem impactar a amostra. `notifyDataSetChanged` sozinho não prova a fase; XML de UI Automator é bom para afirmar estado, não para datar o primeiro frame.
- **Ícones visíveis:** registrar primeiro frame em que a coorte de linhas visíveis no início do cenário tem ícones finais aplicados à associação correta. Não contar placeholder como ícone final nem esperar todo o catálogo. Sem prefetch disparado pelo observador. Na base, como não há pipeline assíncrono equivalente, a coorte só conta depois do bind do drawable final; use o mesmo critério de coorte e frame.
- As duas fases acima ainda não têm sondas no roteiro A/B. Se forem necessárias, aplique sondas **equivalentes e somente em APKs de laboratório nas duas versões**, use `elapsedRealtimeNanos` com origem comum por tentativa e escreva apenas IDs de cenário e marcas numéricas. Separe `COLD`, `WARM` (processo vivo, Activity recriada) e `HOT` (Activity reutilizada), verificando a classificação do Android na coleta. O roteiro atual só aceita o procedimento frio. Ausência de uma fase, falha da sonda ou ícone final indisponível não é zero.
- Para busca, repetir mesma sequência (acentos, apagamento, nenhum resultado, aliases e prefixos) por cenário; separar tempo do algoritmo após aquecimento de pronta na tela. Para recargas, separar pedidos, execuções e publicações, injetando a mesma rajada no ambiente de teste. Para régua, use os testes funcionais e conte atualizações redundantes antes de propor otimização; tempo de gesto à imagem pede instrumentação separada. Não trate tempo do teste ou tempo de um dump como latência percebida.

Compare mediana e variação entre amostras e entre blocos, não um melhor valor. Se a alteração for menor que a variação normal ou se a ordem inverter o ganho, trate como inconclusiva. O AVD serve para detectar regressões, não para prometer fluidez no telefone.

## Regressões da régua

A prévia Android 15 instala a fixture de 50 atividades depois dos testes atuais e executa a instrumentação. Ela envia D sem MOVE, D→F na mesma passagem antes do layout, segundo dedo e CANCEL. Verifica estado APPS/foco, a bolha separadamente e o primeiro cabeçalho **dentro do ListView**. O teste não mede latência, vibração ou sensação no telefone. Testes UI Automator existentes seguem cobrindo limites e mudança de lado.

Referência: [TTID/TTFD no Android](https://developer.android.com/topic/performance/vitals/launch-time?hl=pt-br).
