# Grupos de favoritos

Abra **Configurações → Grupos de favoritos → Criar grupo**, informe o nome e marque de 2 a 16 apps. Cada grupo aparece depois dos favoritos individuais; toque nele para expandir ou recolher, ou segure para renomear, editar ou excluir. Só um grupo fica expandido por vez.

A ordem e as escolhas dos favoritos individuais não são alteradas. O mesmo app pode aparecer sozinho e no grupo. Cancelar o editor não grava nada. Excluir o grupo não desinstala os apps. Se algum membro não estiver disponível, ele não é exibido, mas sua referência local permanece no grupo por ID.

Os grupos ficam apenas no dispositivo, na preferência `grupos_favoritos_v1`, sem permissões, contas ou rede. Cada grupo suporta nome único com até 40 caracteres, até 12 grupos no total.

Para testar no emulador: rode `python3 testes/previa_android.py` e, sem reinstalar, `python3 testes/grupos_favoritos.py`. Verifica criação, expansão, recolhimento, persistência após reiniciar, exclusão e preservação dos favoritos individuais.
