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

**Q-017 — Quem lê a justificativa do acesso de emergência?** · 2026-12-01
A justificativa fica cifrada e não aparece para o MASTER (pode conter dado clínico — D-088, D-122); o MASTER vê quem abriu, de qual paciente e quando. Numa apuração, quem lê? Sugestão: exportação controlada (DEV + MASTER juntos, com registro), definida junto do fluxo de pedidos LGPD e validada com o advogado.

**Q-016 — Profissional de uma área lê registros de outra?** · 2026-12-01
O prontuário é um só por paciente. Hoje (D-121, conservador) o profissional vinculado lê o **conteúdo** só dos registros da própria área; dos outros vê apenas que houve atendimento (data, área, profissional). Opções: (a) manter assim; (b) todos os vinculados leem tudo, exceto áreas com sigilo reforçado (ex.: psicologia); (c) todos leem tudo. Sugestão: (b) quando a clínica tiver mais de uma área atendendo, validado com o advogado — e a ficha de saúde (alergias, medicações) continua visível a todos os vinculados.

**Q-015 — Sigilo reforçado e emergência na psicologia (para o advogado)** · 2026-12-01
Na configuração do prontuário (D-120) ficaram provisórios: (1) o texto do aviso de sigilo reforçado ("registre apenas o necessário ao acompanhamento do paciente. Evite detalhes íntimos, falas literais e informações sobre terceiros…"); (2) se o acesso de emergência pode ser ligado na psicologia (Resolução CFP 01/2009 e Código de Ética) — hoje o exemplo vem desligado e a tela alerta se o MASTER ligar, sem bloquear. Sugestão: levar os dois ao advogado junto da política de privacidade; se ele recomendar, passamos a **bloquear** emergência na psicologia.

**Q-014 — resolvida em 2026-11-30**: só o DEV cria ou promove a MASTER; o MASTER solicita ao DEV por uma seção em Usuários (D-114). Ativar/desativar MASTER segue como estava (D-067).