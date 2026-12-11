# Backup local

Em **⋯ → Configurações → Backup local**, exporte para um documento de texto pelo seletor do Android. O Launcher não pede permissão de armazenamento, não usa conta e não acessa a rede; se você escolher um provedor em nuvem no seletor do sistema, o arquivo fica com esse provedor. O arquivo contém identificadores dos aplicativos favoritos; não compartilhe se não quiser expor essa lista.

Para restaurar, selecione o arquivo em **Importar backup**. A tela de revisão mostra quantos favoritos você tem, quantos há no arquivo e o lado atual e novo do índice, com uma amostra da ordem do backup. A restauração só acontece após tocar em **Substituir**. Cancelar a escolha ou a revisão, fechar a tela ou escolher um arquivo inválido não muda os dados. Os favoritos de apps que não estão instalados ficam no backup restaurado e aparecem quando voltarem ao aparelho.

## Contrato da versão 1

O texto UTF-8 começa com `MeusAppsBackup/1`, seguido por `indice=esquerda` ou `indice=direita` e `favoritos=N`. Cada `favorito=PACOTE/ATIVIDADE` subsequente representa um favorito na ordem da lista. A lista pode ser vazia e deve corresponder à quantidade informada. A última linha termina com quebra de linha. Arquivos malformados, duplicatas, versões desconhecidas, campos desconhecidos e arquivos acima de 512 KiB são recusados antes da confirmação.

A restauração altera apenas as duas chaves conhecidas nessa versão: `favoritos` e `indice_esquerdo`. A seleção de tela inicial padrão, o histórico de recentes e qualquer outra preferência permanecem como estão. Novas opções (apps ou sugestões ocultos, nomes personalizados etc.) exigem expansão explícita do contrato e uma migração compatível, sem limpar as preferências.

## Verificar

Validação JVM sem Android:

```bash
kotlinc app/src/main/java/br/com/joaolds/launcher/BackupLocal.kt testes/BackupLocalTeste.kt -include-runtime -d /tmp/launcher-backup-teste.jar
java -jar /tmp/launcher-backup-teste.jar
```

No Android, fixe dois apps e inverta a ordem e o lado do índice. Exporte pelo seletor, altere a ordem ou o lado novamente, importe e cancele na revisão: nada deve mudar. Repita e confirme: ambos devem ser restaurados. Reabra o Launcher para verificar persistência. Em seguida importe um arquivo inválido e confira se os dados continuam intactos. Teste ainda a restauração com lista vazia e com um favorito não instalado, e se os recentes existentes são preservados.
