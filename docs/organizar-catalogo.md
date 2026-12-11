# Apelidos e apps ocultos

- Segure um aplicativo para renomeá-lo apenas no launcher. O nome original ainda pode ser usado na busca. Remova o apelido no mesmo diálogo. O apelido tem 1–40 caracteres úteis em uma linha.
- Ao confirmar **Ocultar do launcher**, o item some da lista, busca (inclusive recentes e sugestões) e favoritos visíveis. Isso não desinstala nada nem apaga sua posição nos favoritos. Em **Configurações → Apps ocultos**, toque no item para restaurá-lo.
- O controle fica local e usa o mesmo identificador de componente dos favoritos. As preferências persistem após reabrir. Ocultar não é controle de segurança: o Android continua exibindo o app nas próprias configurações.
- Rode `python3 testes/organizar_catalogo.py` depois de `previa_android.py` no mesmo emulador. O primeiro fluxo deixa Chrome e Camera fixados; o segundo renomeia Chrome, tenta apelido inválido, reinicia, busca pelo nome original, oculta, revê a busca e restaura.
