# Ícones opcionais

- Segure um aplicativo no launcher → **Ícone** → **Escolher imagem local**. Use PNG, JPEG ou WebP de até 2 MB e 4096 pixels por lado. O Android abre o seletor de arquivos locais. O launcher redimensiona e guarda uma cópia PNG na área privada do app; não conserva acesso ao arquivo original.
- Em **Configurações → Pacote de ícones**, escolha um pacote instalado anunciado para ADW/Nova com `appfilter.xml`. O launcher não inicia o pacote nem carrega código dele. Esta primeira versão usa apenas PNG/JPEG/WebP já empacotados como recursos; vetores, ícones animados e relógios/calendários dinâmicos ficam no ícone padrão.
- Um ícone individual tem prioridade sobre o pacote. Se faltar o ícone ou não der para ler o arquivo/recurso, o launcher volta ao ícone original, quando disponível. Remover só o ícone individual não desinstala nem modifica o outro app.

## Como validar

- Rode `python3 testes/icones_contrato.py` e o comando no cabeçalho de `testes/IconeDadosTeste.kt`.
- No emulador ou telefone de teste, selecione uma imagem pequena para um app, reabra o launcher e confirme que o ícone continua. Escolha um arquivo inválido ou grande e confirme que o ícone anterior não mudou.
- Escolha um pacote raster compatível instalado e confira um app mapeado e outro ausente. O ícone individual continua ganhando do pacote; remova o individual e confira o retorno ao pacote. Selecione **Usar ícones do Android** e confirme o original. Não é preciso conceder permissão geral de armazenamento.
