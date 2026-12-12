# Laboratório de memória dos ícones

**Não há mudança no cache em produção.** Rode apenas pela ação **Laboratório de memória de ícones**, na branch `experiencia/memoria-icones`. O executor troca o Home padrão e limpa os dados da prévia, por isso confirma antes que o alvo é um AVD descartável Android 15. O artefato guarda números e logs, não APKs.

## Como ler a medição

- O launcher é o mesmo nos quatro blocos (192 → 96 → 96 → 192). O tratamento é a resolução de entrada dos PNGs; não comparamos dois algoritmos de cache. Um único APK de fixture cria 240 aliases, cada qual com um PNG distinto. Isso não substitui 240 apps reais, pacotes de ícones, vetores, ícones adaptativos ou aparelho físico.
- Foram separados bytes alocados por objetos `Bitmap` distintos no cache, bytes em vistas e PSS do processo. Estados que não são `BitmapDrawable` ficam na contagem, mas não nos bytes diretos (não contam sua árvore interna). PSS não é tamanho do cache.
- O p95 de retorno quente só existe se houver 20 ciclos confirmados por bloco: do início da injeção de Home até o frame com o favorito desenhado, incluindo a injeção e a confirmação do frame. Não é TTID. Qualquer timeout mantém a medição de memória e invalida o p95 daquele bloco.

## Evidência preliminar

| AVD, PNG 192² | Ícones distintos observados | Estados após rolagem | Bitmaps diretos | PSS início → pós-rolagem |
|---|---:|---:|---:|---:|
| [Rodada 48966764179](https://github.com/joaoldsxyzbr/launcher/actions/runs/48966764179) | 167 | 96 | 12,94 MiB (92) | 73.779 → 83.150 KiB |
| [Rodada 48967163503](https://github.com/joaoldsxyzbr/launcher/actions/runs/48967163503) | 207 | 96 | 12,52 MiB (89) | 80.236 → 72.197 KiB |

As duas séries acima terminaram sem p95 de Home. A alocação direta dos bitmaps foi observada; o PSS variou em direções opostas, então não é evidência isolada de vazamento nem de economia. Nos quatro blocos concluídos em uma rodada posterior, a diferença de bytes diretos foi consistente; veja abaixo.

Não purgar ícones em todo `onPause` nem trocar a política do cache com base nesses blocos. Uma alteração real requer benefício em um teste que transforme os mesmos ícones, verificação visual de máscaras/densidade e retorno quente sem regressão. Referências: [ConstantState](https://developer.android.com/reference/android/graphics/drawable/Drawable.ConstantState), [gerenciamento de memória](https://developer.android.com/topic/performance/memory/manage-app-memory) e [PSS por dumpsys](https://developer.android.com/tools/dumpsys).

## A/B/B/A de memória completo (pós-rolagem)

Dados dos quatro blocos, na ordem de execução, nos [logs do run 48967585649](https://github.com/joaoldsxyzbr/launcher/actions/runs/48967585649). O CI desse run ficou vermelho por não atingir os ciclos de Home. As memórias pós-rolagem foram coletadas **antes** do timeout e podem ser comparadas separadamente.

| PNG | Ícones distintos observados | Estados | Bitmaps diretos | PSS |
|---|---:|---:|---:|---:|
| 192² | 207 | 96 | 12,66 MiB (90) | 68.857 KiB |
| 96² | 205 | 96 | 3,20 MiB (91) | 102.305 KiB |
| 96² | 219 | 96 | 3,13 MiB (89) | 70.304 KiB |
| 192² | 219 | 96 | 12,52 MiB (89) | 119.793 KiB |

Os recursos de 96px reduziram em cerca de **75%** os bytes dos bitmaps no cache. Os PSS não dão uma redução consistente nessa amostra, e isso ainda não é uma comparação entre duas políticas de cache do app. A janela do Launcher recebeu foco após Home; a instância monitorada pelo teste ficou sem foco e sem linhas. Em vez de publicar dados inválidos, o harness foi atualizado para seguir a Activity efetivamente retomada e registrar se mudou de instância. A correção compilou e os três testes Python passaram. As tentativas Android seguintes não confirmaram a janela de medição: [48968309217](https://github.com/joaoldsxyzbr/launcher/actions/runs/48968309217) parou no frame de aquecimento, verificação retirada dos saltos; [48968682218](https://github.com/joaoldsxyzbr/launcher/actions/runs/48968682218) parou no favorito inicial. Não há p95 de retorno para publicar. Próxima validação: sincronizar o preparo do favorito e a Activity inicial antes do cronômetro, repetir os quatro blocos no AVD e então validar um cenário real.
