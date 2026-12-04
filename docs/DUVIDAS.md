# ClinicaViene — Dúvidas abertas

> Dúvidas que surgiram durante o trabalho, para discutir com o autor.
> Depois de respondida, a dúvida vira decisão em `DECISOES.md` (aceita/recusada/a confirmar) e sai daqui.
> Formato: `Q-xxx — título` · data · contexto · opções · sugestão.

---



Respondidas em 2026-11-26: Q-001 → D-056/D-060 · Q-002 → D-061 · Q-003 → D-062 · Q-004 → D-063 · Q-005 → D-064 · Q-006 → D-059 · Q-007 → D-065 · Q-008 (push) e Q-009 (branches) resolvidas · Q-010 → D-058.

**Q-011 — resolvida em 2026-11-26**: trocado para Angular Material (D-084).

**Q-012 — Arquivo oficial do logo** · 2026-11-26
O monograma "V" do sistema é um desenho em SVG que reproduz o logo das imagens. Se houver o arquivo original (de preferência SVG, ou PNG com fundo transparente), ele substitui o desenho.

**Q-013 — resolvida em 2026-11-27**: área escolhida no convite, com a coluna incluída direto no `CREATE TABLE` da V14 (D-101).

**Q-017 — resolvida em 2026-12-01** → D-125 (motivo administrativo, lido pelo MASTER e pelo responsável; conferência posterior).

**Q-015 e Q-016 — resolvidas em 2026-12-01** → D-124.

**Q-014 — resolvida em 2026-11-30**: só o DEV cria ou promove a MASTER; o MASTER solicita ao DEV por uma seção em Usuários (D-114). Ativar/desativar MASTER segue como estava (D-067).

**Q-018 — resolvida em parte em 2026-12-04** (D-126): excedente abate as últimas parcelas (anotado para rever com a clínica); sem desconto no adiantamento. **Em aberto:** quando o profissional recebe o repasse no carnê próprio (conforme o paciente paga, ou tudo na contratação) — o autor vai ver como a clínica faz hoje; até lá fica configurável, com padrão "conforme o paciente paga" (implementado na D-131).

**Q-019 — Assinatura do procedimento: juntos, na hora?** · 2026-12-04 · Fase 6 (CONTEXTO §9)
Pergunta do autor: "na prática eles vão assinar juntos na mesma hora ali, né?". Opções: (a) **juntos, no mesmo aparelho**, logo após o registro (o profissional assina e passa o tablet/celular ao paciente) — mais simples e é o comum no consultório; (b) **o paciente pode assinar depois**, por link seguro com código (para quando não deu tempo ou o paciente saiu); (c) as duas — padrão na hora, com o link como alternativa. Sugestão: **(c)**, com o procedimento marcado "aguardando assinatura do paciente" enquanto o link não for usado.

**Q-020 — Regras financeiras para confirmar com a clínica** · 2026-12-04 · Fase 5 (D-015, D-035, D-036, D-126, D-131)
Tudo já funciona com valores configuráveis; falta saber da clínica: (1) a **tabela real de taxas** da maquininha/provedor; (2) a **tarifa do boleto** e se o carnê terá **juros**; (3) quando o profissional recebe o repasse no **carnê** (conforme o paciente paga ou tudo na contratação — Q-018); (4) se o **adiantamento** do carnê abate as últimas parcelas (como está) ou as próximas; (5) se a recepção deve poder **estornar** (hoje só com a permissão ligada pelo MASTER — D-131).


**Q-021 — Permissão de estorno: tabela própria ou coluna com `ALTER`?** · 2026-12-04 · D-131, D-047
A permissão "recepção também pode estornar" foi gravada numa tabela nova (`configuracao_permissao_financeira`, somente inclusão, V32) para a migration ter só `CREATE`. Alternativa: uma coluna `admin_pode_estornar` na `configuracao_financeira`, que exige `ALTER TABLE` — só com aprovação do autor. Funciona igual nas duas; a tabela também guarda o histórico de quem ligou/desligou. Sugestão: **manter a tabela**.