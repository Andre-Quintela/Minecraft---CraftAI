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

## Manifesto (proposta)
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
2. O humano roda `./gradlew craftaiApprove --scenario <id>` (ação fora do MCP).
3. Toda execução compara hashes; divergência → "teste modificado".

## Camadas de defesa (porque um agente com acesso ao shell poderia rodar o comando de aprovação)
| Camada | Proteção |
|---|---|
| Ferramentas MCP | Não existe ferramenta de aprovação |
| Skills | Proíbem aprovar e editar aprovados |
| Permissões do agente | Recomendação: negar `craftaiApprove` e escrita em `manifest.json` nas permissões do agente (por exemplo, nas configurações do Claude Code) |
| Repositório | `CODEOWNERS` no manifesto e nos cenários aprovados; review obrigatório |
| CI | Falha com "teste modificado" se cenário e manifesto divergirem |

> **Limite conhecido (R-08):** nenhuma camada sozinha é inviolável num ambiente onde o agente tem shell. A defesa real é o review humano + CI.
