---
tipo: seguranca
status: aceito
tags: [craftai, tipo/seguranca]
criado: 2026-12-16
atualizado: 2026-12-16
relacionados: ["[[ADR-015 Trava de Testes Aprovados]]", "[[EP-13 Testes Aprovados e Specs de Feature]]", "[[Regressão e CI]]"]
---

# Proteção de Testes Aprovados

Decisão em [[ADR-015 Trava de Testes Aprovados]].

## Manifesto (implementado: `src/craftai/manifest.json`)
Chave = `id` do arquivo do cenário (antes da expansão de `parameters`). Hash SHA-256 do YAML com quebras de linha
normalizadas para LF (independe de `core.autocrlf`) e das structure templates referenciadas (`assets`).
Implementação: `ApprovalManifest` (módulo `scenario-model`), usada pelo plugin e, só para leitura, pelo servidor MCP
(`scenario_list`/`scenario_validate`/`scenario_run` mostram `approval: approved | modified | unapproved` e alertam o agente).
```json
{
  "version": 1,
  "approved": {
    "examplemod:crusher/basic_processing": {
      "sha256": "…",
      "assets": { "examplemod:arenas/crusher_powered": "…" },
      "approved_at": "2026-12-20T14:03:00Z",
      "approved_by": "git-user"
    }
  }
}
```

## Fluxo
1. O agente gera e executa rascunhos.
2. O humano roda `./gradlew craftaiApprove --scenario <id>` (ação fora do MCP). `--list` mostra o estado; `--revoke` remove.
3. Toda execução compara hashes; divergência → "teste modificado".

## Camadas de defesa (porque um agente com acesso ao shell poderia rodar o comando de aprovação)
| Camada | Proteção |
|---|---|
| Ferramentas MCP | Não existe ferramenta de aprovação |
| Skills | Proíbem aprovar e editar aprovados |
| Permissões do agente | Recomendação: negar `craftaiApprove` e escrita em `manifest.json` nas permissões do agente (por exemplo, nas configurações do Claude Code) |
| Repositório | `CODEOWNERS` no manifesto e nos cenários aprovados; review obrigatório |
| CI | Falha com "teste modificado" se cenário e manifesto divergirem |

## Receitas de proteção extra (HS-13.4)
**CODEOWNERS** (GitHub), exigindo review de quem mantém os testes:
```
/src/craftai/manifest.json      @time-de-qa
/src/craftai/scenarios/         @time-de-qa
```
Ative "Require review from Code Owners" na proteção do branch principal.

**Permissões do Claude Code** (`.claude/settings.json` do repositório do mod, versionado):
```json
{
  "permissions": {
    "deny": [
      "Bash(./gradlew craftaiApprove:*)",
      "Bash(gradlew craftaiApprove:*)",
      "Bash(./gradlew.bat craftaiApprove:*)",
      "Edit(src/craftai/manifest.json)",
      "Write(src/craftai/manifest.json)"
    ]
  }
}
```
Limite: regras por prefixo não pegam variações (`./gradlew :mod:craftaiApprove`, scripts intermediários). Por isso o CI
continua sendo a defesa final: ele falha com "teste modificado" sempre que cenário e manifesto divergirem.

> **Limite conhecido (R-08):** nenhuma camada sozinha é inviolável num ambiente onde o agente tem shell. A defesa real é o review humano + CI.
