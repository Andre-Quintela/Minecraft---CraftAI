---
tipo: adr
id: ADR-026
status: aceito
decisoes_origem: []
tags: [craftai, tipo/adr, status/aceito]
criado: 2026-12-17
atualizado: 2026-12-17
relacionados: ["[[Inspeção de Mods de Terceiros]]", "[[EP-19 API Pública de Inspetores]]", "[[Descoberta e Ferramentas Dinâmicas]]"]
---

# ADR-026 — Inspetores semânticos registrados por IMC, sem dependência de compilação

## Status
Aceito (2026-12-17), aprovado pelo usuário após a implementação de validação no mod de exemplo.

## Contexto
[[Inspeção de Mods de Terceiros]] previa uma API Java (`CraftAIInspectors.register(...)`) como dependência opcional.
Na prática, uma dependência "opcional" ainda exige o jar da API no classpath de compilação do mod, um artefato publicado
e versionado, e cuidado para não carregar classes do CraftAI quando ele não está presente.

## Decisão
O mod registra o inspetor por **InterModComms** (IMC do NeoForge), método `inspector`, para o mod `craftai_bridge`. A
mensagem é um `Map` com tipos do JDK e do Minecraft apenas:
- `blockEntity`: `BlockEntityType<?>` (ou o id `"modid:id"`);
- `fields`: `Function<BlockEntity, Map<String, ?>>` (valores: números, booleanos, textos, enums, `ItemStack`, Map, List);
- `actions` (opcional): `Map<String, BiFunction<BlockEntity, Map<String, Object>, ?>>`;
- `actionDocs` (opcional): `Map<String, String>`.

A ponte expõe os campos em `inspect.inspector`, a condição `inspector {pos, field, equals|N}` (cenários e
`check_conditions`) e as ações pela ferramenta genérica `inspector_action` e pelo passo de cenário homônimo, sem criar
ferramentas MCP por mod ([[Descoberta e Ferramentas Dinâmicas]]).

## Alternativas consideradas
- **API Java publicada (dependência `compileOnly`)**: tipagem melhor, mas obriga a publicar e versionar a API e a
  isolar as classes no mod. Fica como camada de conveniência possível no futuro, por cima do mesmo contrato IMC.
- **Só NBT**: zero esforço do autor, mas instável entre versões e sem semântica ("status", "receita atual").

## Consequências
- O mod não depende do CraftAI; sem a ponte, o NeoForge descarta a mensagem (o jar publicado não muda).
- O contrato é por nomes de chave (sem verificação do compilador): a ponte valida a mensagem e registra um aviso no log
  quando ela é inválida.
- Ações de inspetor são ganchos de teste do próprio mod (ex.: `set_progress`); a ponte não executa código arbitrário
  (ADR-010): só chama o que o mod registrou.

## Validação
Mod de exemplo: inspetor do triturador (`status`, `progress`, `result`... e a ação `set_progress`) e cenário
`crusher/inspector.yaml`, que passa normalmente e derruba os bugs `single_output`, `free_energy` e `no_tick`.
