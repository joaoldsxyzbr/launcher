# Favoritos em lote e sugestões recentes

- **Editar favoritos:** abra os três pontos → **Editar favoritos**, marque ou desmarque vários apps e toque em **Salvar**. **Cancelar** não grava nada. A ordem dos favoritos mantidos não muda; os novos entram ao final.
- **Ocultar uma sugestão recente:** na busca sem texto, segure o app → **Ocultar da busca vazia**. Isso não apaga o histórico, não mexe nos favoritos e não exclui o app da busca digitada.
- **Restaurar:** com a busca vazia, abra os três pontos → **Restaurar sugestões ocultas**. Marque as sugestões desejadas e toque em **Restaurar**. Elas voltam a ser elegíveis para aparecer, conforme a ordem e o limite de sugestões.
- Nenhuma ação adiciona botão à tela inicial ou exige permissão.

## Teste no emulador

Execute `python3 testes/organizar_favoritos.py` após `testes/previa_android.py`, no mesmo aparelho. A prévia deve ter fixado Camera e Chrome em Início e aberto o Chrome. O teste verifica cancelamento, gravação em lote, persistência depois de reabrir, ocultação só na busca vazia e restauração seletiva.
