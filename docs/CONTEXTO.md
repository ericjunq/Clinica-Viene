# ClinicaViene — Contexto do Projeto

> Fonte da verdade do projeto. Deve ser atualizada a cada implementação ou alteração.
> Última atualização: 2026-11-26 — plano da Fase 1: clínica multiprofissional, DEV independente, status ATIVO/INATIVO, política de senha, autenticação (JWT + refresh em cookie), 2FA (TOTP + e-mail), regras de reenvio.

---

## 1. Visão geral e objetivos

Sistema web para uma clínica de saúde de cidade pequena (hoje com **1 consultório** e atendimento odontológico, preparada para N consultórios e **outras áreas da saúde** — psicologia, medicina, nutrição etc. — D-069).

Objetivos, em ordem de prioridade:

1. **Segurança jurídica da clínica** — toda informação clínica e todo aceite/assinatura devem ter prova de autoria, data, origem e integridade.
2. **Conformidade total com a LGPD** (dados de saúde são dados pessoais sensíveis).
3. Organizar recepção: agenda, cadastro, check-in, avisar o profissional.
4. Organizar financeiro: cobrança com taxas, descontos, parcelas, status e divisão profissional/clínica.
5. Prontuário digital com histórico completo e imutável.
6. Preparar integrações futuras: API de pagamentos, WhatsApp/SMS, chatbot para a recepção.

O sistema será construído **em partes** (ver `docs/CHECKLIST.md`), não de uma vez.

---

## 2. Perfis e permissões

| Perfil | Quem é | Pode |
|---|---|---|
| **DEV** | Desenvolvedor (o autor) | Administração técnica; **único que cria MASTER** (inclusive atendendo as solicitações dos MASTER — D-114) e cria usuários ADMIN/PROFISSIONAL; ativar/desativar ADMIN e PROFISSIONAL. **Independente do MASTER** (D-067): criado só pelo inicializador, o MASTER não vê/edita/desativa DEV, e o DEV não desativa MASTER. Configura o financeiro (taxas, repasses, configurações gerais — D-126/D-127), sem ver dados de pacientes. **Não acessa dados de pacientes em produção** (acesso técnico excepcional só com justificativa e auditoria). |
| **MASTER** | Dono(a) da clínica | Tudo, exceto gerenciar DEV: criar usuários (ADMIN, PROFISSIONAL) e **solicitar** novo MASTER ao DEV (D-114), ativar/desativar usuários, configurações, relatórios, financeiro (taxas, repasses, configurações gerais; relatório do período, com planilha; repasses e acertos com os profissionais, com recibo em PDF; estorno de pagamento — D-126, D-130, D-131, D-142), aprovar descontos acima do limite, bloquear horário de profissional direto (com justificativa; ele é notificado — D-113). Pode atuar na recepção. **Não lê conteúdo clínico** (anamnese, prontuário) — D-088. |
| **ADMIN** | Recepção | Cadastro de pacientes, gerar link/QR de cadastro, agenda (marcar/remarcar/cancelar, horários fixos e extras dos profissionais, **pedido** de bloqueio de horário — o profissional aprova —, bloqueio de consultório), check-in e aviso ao profissional, orçamentos (desconto acima do limite espera o MASTER), simulação e registro de pagamentos, recebimento de boleto/carnê, cancelar pagamento sem nada recebido (estornar o já recebido só se o MASTER/DEV ligar a permissão — D-131), transferir vínculo paciente↔profissional. **Lê** taxas e configurações gerais, mas não as altera (D-126). **Não vê conteúdo clínico** (anamnese, procedimentos descritos, documentos clínicos) — só dados cadastrais, agenda e financeiro. |
| **PROFISSIONAL** | Profissional de saúde (dentista, psicólogo, médico…), com área de atuação e registro no conselho | Ver e registrar no prontuário **apenas** de pacientes com vínculo ativo com ele; ver a própria agenda; bloquear os próprios horários (com justificativa) e aprovar/recusar os pedidos de bloqueio da recepção (D-113); receber aviso de chegada (e confirmar com "Ciente" — D-111); ver os próprios repasses e baixar o recibo dos próprios acertos ("Meus repasses" — D-142). |

Regras:

- Usuários internos fazem login com **CPF + senha**, com **2FA** (TOTP ou código por e-mail). O usuário é localizado pelo `cpf_hash` do CPF informado (D-061).
- Somente DEV e MASTER criam usuários ADMIN/PROFISSIONAL. **Só o DEV cria (ou promove a) MASTER**; o MASTER **solicita** um novo MASTER ao DEV (nome, CPF, e-mail, justificativa), que atende — o usuário é criado com esses dados e a senha provisória definida pelo DEV — ou recusa (D-114); ou pede a **promoção de um ADMIN** ativo, que o DEV aprova ou recusa (D-117). **Nenhum endpoint cria DEV** (D-067).
- **Primeiro acesso (D-048)**: o inicializador cria o usuário DEV a partir de variáveis de ambiente, uma única vez, só com o banco sem usuários (auditado); o DEV cria o MASTER pelo sistema. Senha provisória → troca e cadastro de 2FA obrigatórios no primeiro login.
- **Status (D-068)**: apenas `ATIVO` e `INATIVO`; usuário nunca é apagado. MASTER ativa/desativa qualquer usuário exceto DEV; DEV ativa/desativa ADMIN e PROFISSIONAL. Desativar revoga todas as sessões na hora, e o status é checado a cada requisição — inativo não acessa nada. Desativar um MASTER: só manualmente no banco, pelo DEV (fora do sistema, registrar o motivo).
- **Edição e mudança de perfil (D-086)**: edita nome/e-mail/telefone/registro quem pode alterar o status (e o próprio gestor nos próprios dados); **CPF não muda**. Mudar perfil: nunca de/para DEV, nunca o próprio, exige poder criar o perfil novo; derruba as sessões. O perfil usado nas regras vem do banco a cada requisição (não do token).
- **Novo usuário**: quem cria define uma senha provisória e a repassa ao usuário; troca obrigatória (e cadastro de 2FA) no primeiro login. Respostas da API mostram o CPF mascarado (`***.018.159-**`).
- **Senha (D-066)**: mínimo 12 caracteres, com pelo menos 1 letra maiúscula, 1 minúscula e 1 caractere especial. Hash Argon2id (D-074).
- **Bloqueio por tentativas**: não é status; é bloqueio temporário por rate limit (IP e CPF).
- Pacientes **não têm login** no sistema interno; interagem apenas por links seguros de uso único (cadastro, anamnese, assinatura, visualização de documento).
- Autorização na camada de serviço (não só no controller), testada por perfil.

---

## 3. Áreas do sistema e arquitetura em camadas

| Módulo | Responsabilidade |
|---|---|
| `identidade` | Usuários, perfis, autenticação JWT + refresh token, 2FA, recuperação de senha |
| `pacientes` | Cadastro, responsável legal, convites de cadastro (link/QR), quiosque |
| `anamnese` | Modelos de ficha versionados, respostas, revisão pelo profissional |
| `prontuario` | Prontuário, vínculos profissional↔paciente, procedimentos, adendos, acesso de emergência |
| `agenda` | Consultórios, disponibilidade, exceções, bloqueios, agendamentos, check-in |
| `financeiro` | Orçamentos, descontos, configuração de taxas e repasses, pagamentos, parcelas, relatórios |
| `documentos` | Geração de PDF, armazenamento (S3 compatível — SeaweedFS em dev/teste, produção a definir), hash, integração com plataforma de assinatura |
| `notificacoes` | Tempo real (WebSocket), e-mail, futuramente SMS/WhatsApp |
| `auditoria` | Log imutável de acessos e alterações |
| `lgpd` | Termos versionados, aceites, consentimentos opcionais, solicitações do titular |

As áreas acima são **assuntos de negócio**, não pacotes. O código é organizado **em camadas** na raiz da aplicação (D-078): `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `enums/`, `exceptions/`, `auth/`, `config/`, `util/`, `validation/`, com nomes `XxxController`, `XxxService`, `XxxRepository`, `XxxRequest`/`XxxResponse`/`XxxDto`, `XxxException`. Dados de saúde só são acessados pelo service do assunto, que audita (convenção; ver D-078).

---

## 4. Pacientes e cadastro

### 4.1 Origem do cadastro (sempre registrada)

| Origem | Como acontece |
|---|---|
| `PACIENTE_LINK` | Paciente preenche no **próprio celular** via link (e-mail/WhatsApp) ou QR code; identidade confirmada por código no e-mail |
| `PACIENTE_QUIOSQUE` | Paciente (ou acompanhante, com registro) preenche e assina **ele mesmo** num **aparelho da clínica** (tablet ou PC da recepção virado para ele), aberto a partir da tela logada da recepção; a recepcionista confere o documento com foto e o sistema registra quem conferiu |

A recepção **não preenche a anamnese** pelo paciente (D-088, D-091): faz só o pré-cadastro com os dados básicos.

### 4.2 Fluxo recomendado (link/QR)

1. Recepção cria **pré-cadastro mínimo**: nome, CPF, telefone e/ou e-mail.
2. Sistema gera `ConviteCadastro` (D-098): token aleatório (≥ 256 bits, guardado como hash, exibido só na criação), **uso único**, vinculado àquele paciente, **um ativo por paciente** (gerar outro cancela o anterior). Modo **LINK**: expira em 72 h, exibe QR code e/ou envia por e-mail (do paciente ou, se menor sem e-mail, do responsável; reenvio pela D-073). Modo **QUIOSQUE**: expira em 2 h, só com a recepcionista confirmando a conferência do documento com foto.
3. Paciente abre o link → confirma identidade (código no e-mail; no quiosque, conferência do documento pela recepção) e recebe uma sessão de preenchimento de 2 h (D-100; link no formato `/cadastro#<token>`) → **confere/corrige** os dados do pré-cadastro e completa o resto → responde anamnese → lê a política de privacidade e marca (ou não) os consentimentos opcionais → **assina uma única vez** o documento completo (desenho ou nome digitado — D-090).
4. Registro selado: PDF gerado, hash SHA-256 guardado, origem `PACIENTE_LINK` ou `PACIENTE_QUIOSQUE`.
5. Entrega (D-094, D-104): o link de download vai ao e-mail; sem e-mail, a recepção gera na ficha do paciente um novo link e mostra o **QR na tela** para o paciente baixar no próprio celular com o CPF. A recepção **não abre o PDF** (tem dado de saúde).

Telas internas (D-104): **Pacientes** (busca, pré-cadastro, ficha com abas Cadastro, Convite, Documentos, Privacidade e Histórico) para ADMIN/MASTER; **Configurações** (termos e fichas de saúde por área, com editor de perguntas) só para o MASTER. Abrir o quiosque "neste aparelho" encerra antes a sessão da recepção.

### 4.3 Regras

- Confirmação por e-mail/SMS **não é obrigatória** para concluir cadastro (pacientes sem celular). É obrigatória apenas quando a origem é `PACIENTE_LINK`.
- Menor de 18 anos: exige `ResponsavelLegal` (nome, CPF, parentesco), e é o responsável quem aceita termos e assina (LGPD art. 14).
- **CPF (D-053)**:
  - Adulto: CPF obrigatório. Exceção (adulto sem CPF) só com aprovação do MASTER, justificativa escrita e registro em auditoria.
  - Menor de 18 anos: CPF do paciente **opcional**; se ausente, o CPF do responsável legal é **obrigatório**.
  - Sem CPF: o sistema alerta possível duplicidade quando nome + data de nascimento + responsável coincidirem com outro cadastro.
  - CPF único por paciente (via `cpf_hash`, índice único parcial); validação de dígitos; normalizado (só dígitos) antes de cifrar e calcular o hash.
- **Alterações (D-092)**: endereço, telefone e e-mail editáveis pela recepção com **versão auditada** (sem nova assinatura); **nome, CPF e data de nascimento** só mudam por nova ficha conferida e assinada pelo paciente; nova anamnese = nova ficha assinada.

---

## 5. Anamnese (ficha de triagem)

- `ModeloAnamnese` versionado (perguntas, tipos, obrigatoriedade). Respostas sempre ligadas à versão do modelo usada.
- Cada `FichaAnamnese` tem: origem (§4.1), data, hash do PDF, assinatura do paciente/responsável. Respostas **cifradas** no banco.
- **Quem preenche**: sempre o paciente (ou acompanhante com ele). **Quem lê**: só os profissionais de saúde com **vínculo ativo** com o paciente — tela "Ficha de saúde", alertas clínicos no topo, PDF assinado (D-118) — **ADMIN, MASTER e DEV nunca leem** (D-088). Toda leitura auditada.
- Modelos **configuráveis** pelo MASTER, versionados por área de atuação, com exemplo completo de ficha odontológica como rascunho (D-089). Rascunho editável → publicado imutável (garantido no banco); tipos de pergunta: Sim/Não, Sim/Não com detalhe, texto curto/longo, escolha única/múltipla, data, número; perguntas de **alerta clínico** (nas de escolha, a primeira opção é a "normal") — D-096. API: `/api/v1/modelos-anamnese`. Perguntas condicionais: "mostrar só se" uma pergunta anterior teve tal resposta (ex.: intensidade da dor só se sente dor) — D-119.
- **Imutável.** Paciente atualiza → nova ficha; as anteriores permanecem.
- **Validade** (D-118): a ficha vale **12 meses a partir da assinatura** (configurável pela clínica); o paciente pode escolher um prazo **menor** (6 ou 3 meses), com ciência na tela e no PDF assinado. Nova ficha exigida quando vence, a cada novo tratamento e antes de `CIRURGIA`/`IMPLANTE`. Vencida, continua guardada (prazo legal do prontuário).
- O profissional registra que **revisou** a ficha com o paciente antes do procedimento (data/hora + usuário; só na ficha mais recente; imutável — D-118).
- Alerta visual de alergias/condições relevantes no topo do prontuário.

---

## 6. Prontuário

- **1 prontuário por paciente** (pertence ao paciente, não ao profissional).
- **Configuração por área** (D-120): o MASTER escolhe os campos pré-definidos do registro de atendimento (queixa, evolução, conduta, procedimentos, dente/região, encaminhamento), o aviso de sigilo reforçado e se o acesso de emergência é permitido. Versões somente inclusão; área não configurada = só evolução, sem emergência. O registro guarda os campos da versão usada.
- Acesso do profissional via `VinculoProfissionalPaciente` (início, fim, criado por, motivo). Um paciente pode ter **vários vínculos ativos** (ex.: ortodontia com A, implante com B). Nasce no **check-in** da consulta (falta/cancelamento não criam); recepção/MASTER criam, encerram e transferem com motivo; encerra sozinho após **18 meses** sem atendimento **se não houver consulta marcada** com aquele profissional (D-118).
- Transferência pela recepção/master = encerrar vínculo + abrir novo, com motivo. Histórico preservado.
- **Registro de atendimento** (D-121): o profissional vinculado registra o atendimento (com ou sem consulta; com consulta, só depois da chegada e um por consulta) com os campos da área e os procedimentos (categoria + descrição + dente/região). **Imutável**, conteúdo cifrado com hash SHA-256 conferido na leitura; correção por **adendo** (só o autor). Antes de cirurgia/implante com ficha de saúde faltando, vencida ou não revisada, exige ciência, que fica gravada. Registros de **outras áreas** aparecem sem conteúdo (só data, área e profissional) — a confirmar (Q-016).
- `Procedimento` com assinatura do paciente (documento por procedimento) fica para a Fase 6; hoje os procedimentos vivem dentro do registro de atendimento.
- Cada procedimento gera documento assinado pelo **profissional e pelo paciente** (§9).
- **Acesso de emergência** (só **profissional** sem vínculo, ex.: colega de férias — nunca MASTER/ADMIN/DEV, D-088; só nas áreas que permitem — D-120): exige um motivo administrativo (por que precisa do acesso, sem o quadro clínico; cifrado), concede acesso temporário (24 h, configurável) que vence sozinho, registra cada uso (o que foi aberto e quando) e avisa na hora o MASTER e o profissional responsável pelo paciente (tela com o motivo; e-mail sem dados do paciente). O MASTER **confere** cada acesso depois ("conferido" ou "questionado" com comentário) — D-122, D-125.
- **Telas** (D-123): o profissional abre o prontuário pelos detalhes da consulta (botão "Prontuário"): alerta da ficha, registrar atendimento pré-preenchido pela consulta, histórico e adendos; sem vínculo, o pedido de acesso de emergência. O MASTER acompanha os acessos de emergência na aba Configurações → Prontuário.
- O profissional vê do cadastro só **nome e idade**: sem CPF, endereço ou contatos, e sem baixar os PDFs assinados (ficha e procedimento), que trazem esses dados — eles ficam com a recepção para entregar ao paciente (D-139). O MASTER não lê conteúdo clínico, nem por emergência (D-088, D-139).
- **Envio à recepção** (D-140): o profissional envia os procedimentos de um registro de atendimento (categoria e descrição, não editáveis) com valor opcional. A recepção é avisada na hora e transforma o pedido em orçamento aberto. As anotações clínicas não vão.
- Toda leitura de prontuário é auditada (quem, quando, o quê).
- Retenção: prontuário **não é apagado** a pedido do titular — guarda obrigatória por lei (Lei 13.787/2018 menciona 20 anos a partir do último registro; validar com advogado).

---

## 7. Agenda

- `Consultorio` (nome, ativo). Hoje 1, sistema suporta N.
- `DisponibilidadeProfissional`: horários **fixos semanais** por profissional **e** consultório (dia da semana, hora início/fim em hora local, vigência).
- `ExcecaoAgenda`: `HORARIO_EXTRA` (brecha fora da rotina, num consultório) ou `AUSENCIA` (folga, férias, feriado). Disponibilidade = fixos + extras − ausências; **fora dela não se marca** (D-106).
- `CategoriaProcedimento` (área, código estável, nome, ativa) configurada pelo MASTER. Grade de 15 min, consulta padrão de 30 min (D-106).
- **Bloqueios (D-113)**: o profissional bloqueia um horário próprio com justificativa (vale na hora); a recepção pede o bloqueio e ele fica pendente até o profissional aprovar; o MASTER bloqueia direto, com justificativa, e o profissional é notificado. Bloqueio de consultório (manutenção) pela recepção/MASTER, com motivo: some da disponibilidade de todos e aparece hachurado na coluna do consultório. Recusado se houver consultas no período, e só vale num horário em que o profissional atenderia (D-115). Marcar e bloquear ao mesmo tempo são serializados por trava no banco (D-115).
- `Agendamento`: paciente, profissional, consultório, início, fim, observação, origem, e **itens** (categoria + descrição, vários por agendamento — D-106). Paciente só com pré-cadastro pode ser agendado (aviso de ficha pendente).
- Status: `AGENDADO → CONFIRMADO → PACIENTE_CHEGOU → EM_ATENDIMENTO → CONCLUIDO`, ou `FALTOU` / `CANCELADO` (com motivo e quem cancelou). Remarcar = cancelar com motivo "remarcado" + novo agendamento ligado ao anterior.
- **Conflitos impedidos no banco**: `EXCLUDE USING gist` com `tstzrange` para (profissional, período) e (consultório, período), ignorando cancelados.
- **Check-in**: recepção marca `PACIENTE_CHEGOU` com **"Avisar {profissional}"** — na tela inicial (todas as consultas de hoje, agrupadas por momento), no lembrete que aparece na hora da consulta ou na lista do dia (D-112) → aviso em tempo real só para o profissional da consulta (STOMP/WebSocket em `/api/v1/ws`, autenticado no CONNECT — D-108), com som, num **painel de avisos** empilhados (um não apaga o outro) até "Ciente" (D-115). O "Ciente" fica registrado (`AvisoChegadaCiente`, somente inclusão, auditado — D-111) e a recepção vê "Ciente às HH:mm" nos detalhes e na lista do dia; agendas abertas se atualizam sozinhas.
- **Calendário (D-085, D-107)**: próprio, no frontend (sem biblioteca de calendário), sempre na hora da clínica (America/Bahia). Visão do dia com uma coluna por consultório ou profissional, semana de um profissional (domingo a sábado, uma coluna por dia — D-109) e lista do dia; indisponibilidade esmaecida, bloqueios hachurados, cor por status; arrastar para remarcar (com confirmação e motivo).

---

## 8. Financeiro

### 8.1 Entidades

- `TabelaPreco` (opcional): preço sugerido por categoria/procedimento.
- `Orcamento` (aberto → fechado/cancelado) → `ItemOrcamento` (categoria da área do profissional, descrição, profissional, **valorProcedimento**, desconto e situação da aprovação) — D-128.
- `Desconto` por item: tipo `PERCENTUAL` ou `VALOR`, motivo obrigatório, usuário. Definido pela recepção (ADMIN/MASTER). Acima de um limite configurável (só MASTER/DEV alteram; inicial 10% — D-126) — ou se a parte da clínica ficaria negativa — → exige aprovação do MASTER (o desconto dado pelo MASTER já nasce aprovado — D-128).
- `Pagamento` (N por orçamento fechado — pagamento misto, ex. parte PIX + parte cartão; cada um cobre uma parte do total e guarda o snapshot da taxa, do modo de cálculo e dos juros — D-130).
- `Parcela` (boleto à vista e carnê: valor, vencimento mensal, valor pago) e `LancamentoPagamento` (recebimentos e estornos, somente inclusão) — D-130.
- `ConfiguracaoTaxa` (forma, nº parcelas, % e valor fixo, provedor, **vigência**; bandeira ainda não — D-127). Somente inclusão; vigência nunca retroativa; só MASTER/DEV alteram (D-126).
- `ConfiguracaoRepasse` (categoria, % profissional, **vigência**). % clínica = 100 − % profissional. Configurável por categoria de cada área e alterável depois por nova vigência (D-126).
- `ConfiguracaoFinanceira` (limite de desconto sem aprovação, modo de cálculo, momento do repasse no carnê, juros do carnê) — vale a última gravada (D-127).
- `Repasse` (por pagamento e item: valor cheio × % vigente × fração do orçamento que o pagamento cobre; liberado na hora, conforme o paciente paga ou na contratação; cancelado com o pagamento) e `AcertoRepasse` (pagamento ao profissional de tudo o que está liberado; somente inclusão) — D-131.

### 8.2 Formas de pagamento

`PIX`, `DEBITO`, `CREDITO` (1x a 12x), `BOLETO` (à vista ou carnê parcelado), `DINHEIRO`.
Preparado para `GATEWAY` (API de pagamentos) no futuro, com taxa do gateway como componente separado.

### 8.3 Fórmulas (decisão D-010: modo "garantir o líquido")

```
valorProcedimento   = valor do item
desconto            = PERCENTUAL: valorProcedimento × % | VALOR: valor fixo
base                = valorProcedimento − desconto                  (o que a clínica quer receber líquido)
taxa                = taxa da forma/parcelas vigente (ConfiguracaoTaxa)
valorCobrado        = arredonda( (base + taxaFixa) / (1 − taxa%) )  (o que o paciente paga)
valorTaxa           = valorCobrado − base                           (fica com a operadora)
valorParcela        = valorCobrado / nParcelas  (centavos restantes distribuídos nas primeiras parcelas)

valorProfissional   = valorProcedimento × %profissional            (D-012/D-126: base = valor CHEIO do procedimento)
valorClinica        = base − valorProfissional
```

- Modo de cálculo configurável: `GARANTIR_LIQUIDO` (padrão) ou `ACRESCIMO_SIMPLES` (`valorCobrado = base × (1 + taxa%)`), guardado no snapshot.
- Arredondamento: `HALF_EVEN`, 2 casas. A soma das parcelas é **exatamente** igual ao `valorCobrado`.
- Se `valorClinica` ficar negativo ou abaixo de um limite configurável (desconto alto) → alerta e exige aprovação do MASTER.
- O valor total, a taxa, o valor por parcela e a quantidade de parcelas **são exibidos ao paciente antes** de confirmar: botão **"Simular pagamento"** no orçamento, com cada forma que tem taxa vigente hoje (D-129).
- **Carnê próprio** (boleto mensal, 2 a 12 parcelas): taxa do boleto à vista em cada boleto (o % sobre o total; o valor fixo uma vez por boleto). Juros do carnê 0% → divisão simples; acima de 0% → tabela Price (parcelas iguais), juros mostrados à parte (D-129).

**Exemplos (taxas de referência da §8.5):**

| Caso | Base | Cobrado | Parcelas | Taxa operadora | Clínica recebe | Profissional (60%) | Clínica fica |
|---|---|---|---|---|---|---|---|
| Implante R$ 1.000, crédito 3x (6,12%) | 1.000,00 | 1.065,19 | 355,07 + 2×355,06 | 65,19 | 1.000,00 | 600,00 | 400,00 |
| Mesmo, com 10% de desconto | 900,00 | 958,67 | 2×319,56 + 319,55 | 58,67 | 900,00 | 600,00 | 300,00 |
| Implante R$ 1.000, crédito 12x (12,40%) | 1.000,00 | 1.141,55 | 11×95,13 + 95,12 | 141,55 | 1.000,00 | 600,00 | 400,00 |

(Comparação: no modo antigo "somar por cima", 3x daria R$ 1.061,20 cobrados e a operadora levaria R$ 64,95 → clínica receberia R$ 996,25, não R$ 1.000.)

> No exemplo com desconto o profissional recebe sobre o valor cheio (R$ 1.000), ou seja, **a clínica arca com o desconto**. Isso segue a D-012, decidida na D-126.

### 8.4 Status e acompanhamento

`StatusPagamento`: `PENDENTE`, `PARCIAL`, `QUITADO`, `CANCELADO`, `ESTORNADO`.
`StatusParcela`: `PENDENTE`, `PAGA`, `ATRASADA`, `CANCELADA`.

- **Cartão parcelado**: a operadora assume o parcelamento → para a clínica o pagamento fica `QUITADO` na aprovação; parcelas exibidas apenas como informação (quantidade e valor). Recebíveis da operadora podem ser controlados à parte.
- **Boleto/carnê parcelado** (parcelamento próprio): cada parcela tem vencimento e status; o pagamento é `PARCIAL` enquanto houver parcela em aberto.
- Sempre exibir: total, pago, em aberto, parcelas pagas / restantes (ex.: "3 de 10 pagas — 7 restantes"), valor por parcela, próximo vencimento, atrasos.
- Histórico de mudanças de status (quem, quando): lançamentos (recebimento/estorno) + auditoria.
- Cancelamento e estorno com motivo; estorno não apaga, gera lançamento inverso. Cancelar (nada recebido): recepção ou MASTER; estornar (já recebido): o MASTER, e a recepção só com a permissão ligada pelo MASTER/DEV (D-130, D-131).
- **Recebimento no carnê** (D-035, D-130): paga primeiro a parcela em aberto mais antiga; o excedente abate as **últimas** parcelas. `ATRASADA` é calculada na consulta (pendente com vencimento passado).

### 8.5 Tabela de taxas de referência (seed inicial)

> **Valores de referência apenas para desenvolver e testar as fórmulas.** Fonte: tabela pública da InfinitePay (faixa até R$ 20 mil/mês, Visa/Mastercard, com antecipação inclusa), consultada em 26/11/2026. Devem ser substituídos pela tabela real do provedor contratado (A CONFIRMAR — D-015). Tudo configurável pela tela de configurações, com vigência.

| Forma | Taxa |
|---|---|
| PIX | 0,00% |
| DÉBITO | 1,37% |
| CRÉDITO 1x | 3,15% |
| CRÉDITO 2x | 5,39% |
| CRÉDITO 3x | 6,12% |
| CRÉDITO 4x | 6,85% |
| CRÉDITO 5x | 7,57% |
| CRÉDITO 6x | 8,28% |
| CRÉDITO 7x | 8,99% |
| CRÉDITO 8x | 9,69% |
| CRÉDITO 9x | 10,38% |
| CRÉDITO 10x | 11,06% |
| CRÉDITO 11x | 11,74% |
| CRÉDITO 12x | 12,40% |
| BOLETO | 5,00% (valor legado — A CONFIRMAR; boletos costumam ter tarifa fixa por boleto, o modelo suporta % e valor fixo) |
| DINHEIRO | 0,00% |

Bandeiras Elo/Amex/Hipercard costumam ter taxas maiores; o modelo aceita taxa por bandeira (opcional).
Carnê/boleto parcelado próprio: juros ao mês configurável (padrão 0% — A CONFIRMAR).

### 8.6 Divisão profissional/clínica (seed inicial, configurável com vigência)

| Categoria | Profissional | Clínica |
|---|---|---|
| HARMONIZACAO_FACIAL | 70% | 30% |
| FACETA | 60% | 40% |
| IMPLANTE | 60% | 40% |
| ORTODONTIA | 50% | 50% |
| ENDODONTIA | 50% | 50% |
| PROTESE | 40% | 60% |
| CIRURGIA | 40% | 60% |
| CLINICA | 30% | 70% |

### 8.7 Snapshot

Cada `Pagamento` guarda: a taxa usada (id, % e valor fixo, provedor), modo de cálculo, juros do carnê, valores calculados (cobrado, taxa, juros), usuário e data (D-130). Cada `Repasse` guarda o % do profissional vigente no registro e o valor do procedimento (D-131). Mudar configurações **nunca** altera pagamentos nem repasses já registrados.

---

## 9. Documentos e assinaturas

- Documentos gerados em PDF (HTML Thymeleaf → openhtmltopdf), guardados em storage privado S3 compatível (criptografado; AWS SDK S3 com endpoint configurável — SeaweedFS em dev/teste, produção A CONFIRMAR — D-056/D-060), referenciados por **chave**, nunca URL pública. Hash SHA-256 guardado no banco.
- Tipos: ficha de cadastro + anamnese, termo de consentimento do procedimento, registro de procedimento, termos LGPD aceitos.
- **Registro de procedimento** (D-136): todo registro de atendimento com procedimentos é assinado pelo paciente (ou responsável, se menor) **na hora**, no aparelho do profissional, logo após o registro; o link para assinar depois é só alternativa (D-135): uso único, por e-mail ou QR code, a página pede o CPF de quem assina e mostra só os procedimentos (D-137). O PDF traz paciente, profissional, data, procedimentos, a assinatura do profissional (o registro com hash) e a do paciente, com trilha de evidências — sem as anotações clínicas.
- **Paciente**: assinatura eletrônica avançada (Lei 14.063/2020) — OTP por e-mail/SMS ou presencial no tablet, desenho da assinatura, IP, dispositivo, data/hora, hash, trilha de evidências.
- **Profissional**: preferencialmente certificado digital ICP-Brasil (Resolução CFO 91/2009 – NGS2).
- **Plataforma de assinatura: ZapSign** (D-090), via interface `ProvedorAssinatura`, com assinatura embutida no sistema (desenhada ou digitada). Até haver conta/sandbox, e nos testes, provedor interno atrás da mesma interface. Cliente da API da ZapSign pronto e desligado (`clinicaviene.zapsign.habilitado=false`, PDF até 10 MB — D-103).
- **Tablet na recepção** (se conseguido): assinatura presencial do próprio documento.
- **Envio**: e-mail **não leva o PDF com dado de saúde em anexo aberto**. Envia link de uso limitado; a página pede o **CPF completo** do paciente (ou do responsável) antes de liberar o download (D-094). A aba **Documentos** mostra o histórico dos links de cada documento (situação, downloads, CPFs errados) e a recepção/MASTER pode **cancelar** um link ainda válido, com motivo — ele passa a responder como inválido (D-141). Destinatários: procedimento → profissional, clínica, paciente; ficha de cadastro → clínica, paciente.

---

## 10. Notificações

- Tempo real (WebSocket/STOMP): chegada do paciente, mudanças de agenda.
- E-mail (Spring Mail): convites, confirmações, documentos (via link).
- Canais plugáveis (`CanalNotificacao`): SMS e WhatsApp Business no futuro.
- Mensagens nunca contêm dado clínico no corpo.

---

## 11. LGPD e segurança jurídica

**Bases legais**
- Atendimento e prontuário: tutela da saúde e cumprimento de obrigação legal (LGPD art. 11, II "a" e "f") — **não dependem de consentimento**.
- Financeiro: execução de contrato e obrigação legal.
- Consentimento específico, opcional e revogável apenas para usos extras (ex.: lembretes por WhatsApp, marketing).

**Termos**
- `TermoVersao` (tipo, versão, título, texto, rascunho/publicado; vigente = publicada mais recente). `AceiteTermo` (somente inclusão) registra cada decisão — `ACEITO`, `RECUSADO` (oferecido desmarcado) ou `REVOGADO` — com versão, data/hora, IP, dispositivo, origem e se foi o responsável legal (D-096). API: `/api/v1/termos` (MASTER) e `/api/v1/pacientes/{id}/consentimentos` (recepção).
- Aceite da política de privacidade/termos de uso obrigatório para concluir cadastro; consentimentos opcionais em separado e desmarcados por padrão (D-093): lembretes por WhatsApp/SMS, promoções e novidades, fotos de antes/depois em divulgação, pesquisas de satisfação — cada um revogável, e o sistema impede o uso sem consentimento ativo.

**Direitos do titular**
- Fluxo para pedidos (acesso, correção, portabilidade, informação). Pedido de exclusão responde com a retenção obrigatória do prontuário (art. 16, I).

**Segurança técnica**
- TLS em tudo; senhas com Argon2id (D-074); 2FA para internos (D-072); rate limit em login e links.
- **Autenticação (D-071)**:
  - Login em 2 passos: CPF + senha → **desafio** (token interno de uso único, 5 min, máx. 5 códigos errados) → código 2FA → sessão.
  - **Token de acesso**: JWT assinado (RSA, chave do ambiente), 15 min, só na memória do frontend, enviado no header `Authorization`.
  - **Token de renovação**: valor aleatório opaco (hash no banco), 12 h, cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`, rotação a cada uso; reuso de token já trocado revoga toda a cadeia (sessão).
  - Status do usuário checado a cada requisição (inativo perde acesso na hora).
- **Endpoints** (`/api/v1/auth`): `POST /login` → `{desafio, etapa}`; `POST /2fa/cadastro` → QR code; `POST /2fa/confirmar` → sessão + códigos de recuperação; `POST /2fa/email` → envia código por e-mail; `POST /2fa/verificar` (`TOTP`, `RECUPERACAO` ou `EMAIL`) → sessão; `POST /senha/recuperar` → código por e-mail (resposta sempre igual); `POST /senha/redefinir`; `POST /renovar`; `POST /logout`; `GET /eu`. Troca da própria senha: `POST /api/v1/usuarios/eu/senha`. Limites e detalhes: D-079.
- **2FA (D-072)**: TOTP (app autenticador, RFC 6238) + 10 códigos de recuperação de uso único (guardados como hash); alternativa: código de 6 dígitos por e-mail. Segredo TOTP guardado cifrado.
- **Reenvio de e-mails e códigos (D-073)**: vale para código 2FA por e-mail, recuperação de senha, convites de cadastro e códigos de assinatura. Espera crescente entre envios (1, 2, 5, 10 min); máximo **5 envios** por destinatário e finalidade, depois só após **1 hora**; código/link errado 5 vezes é invalidado. Tudo configurável e auditado; respostas sempre genéricas (não revelam se CPF/e-mail existe).
- Criptografia de campos sensíveis (anamnese, CPF) e de backups; documentos em storage privado.
- **CPF (D-052)**: cifrado com **AES-256-GCM** via `AttributeConverter` (IV aleatório por valor; o texto cifrado carrega o id da versão da chave). Coluna `cpf_hash` = **HMAC-SHA256** do CPF normalizado com chave secreta separada, para unicidade (índice único parcial `WHERE cpf_hash IS NOT NULL`) e busca. Nunca SHA puro (quebrável por força bruta). Vale para paciente, responsável legal e usuário interno (D-061), com o mesmo converter.
- **Gestão de chaves**:
  - Chaves vêm do ambiente (`CRIPTO_CHAVES` — mapa versão→chave, `CRIPTO_CHAVE_ATIVA`, `CPF_HMAC_CHAVE`), nunca do repositório.
  - **Chave de criptografia perdida = dado irrecuperável.** Backup das chaves em local separado do backup do banco (ex.: cofre de senhas + cópia offline), com acesso restrito ao MASTER/responsável técnico.
  - **Rotação**: adicionar nova versão de chave, torná-la ativa (novos valores usam a nova), re-cifrar os antigos em job controlado; a versão antiga só sai depois que nenhum dado a usa.
  - A chave do HMAC não é rotacionável sem recalcular todos os `cpf_hash` (exige job dedicado e aprovação).
  - Procedimento detalhado: documento operacional a escrever antes de produção (CHECKLIST).
- Princípio do menor privilégio (§2); DEV sem acesso a dados de pacientes em produção.
- `AuditLog` append-only: usuário, ação, entidade, id, data, IP, justificativa (quando houver). Garantido no banco por trigger que rejeita `UPDATE`/`DELETE` (D-076).
- Ambientes de dev/teste apenas com dados fictícios.
- Logs sem dados pessoais/sensíveis.

**Governança (documentos fora do código, mas rastreados no checklist)**
- Encarregado (DPO) nomeado; RIPD; registro das operações de tratamento; política de retenção; plano de resposta a incidentes (comunicação à ANPD e aos titulares no prazo regulamentar); contratos com operadores (hospedagem, e-mail, assinatura, gateway).
- Validar tudo com advogado especializado em saúde/LGPD.

---

## 12. Modelo de dados (resumo)

```
Usuario(id, nomeCompleto, cpf (cifrado), cpfHash UK, email UK, telefone, perfil, status ATIVO|INATIVO,
        areaAtuacao?, conselho?, numeroRegistro?, ufRegistro?   (obrigatórios para PROFISSIONAL — D-069),
        senhaHash, trocarSenha, totpSegredo (cifrado)?, totpAtivo, createdAt, updatedAt)
RefreshToken(id, tokenHash UK, usuario_id, cadeia_id, substituidoPor?, revogadoEm?, createdAt, expiresAt)
DesafioLogin(id, tokenHash UK, usuario_id, tentativas, usadoEm?, expiraEm)
CodigoRecuperacao2fa(id, usuario_id, codigoHash, usadoEm?)
EnvioCodigo(id, destinatarioHash, finalidade, codigoHash, tentativas, enviadoEm, expiraEm, usadoEm?)   (reenvio/cooldown — D-073)
Paciente(id, nomeCompleto, cpf? (cifrado), cpfHash? UK parcial, dataNascimento, telefone, email, endereco, origemCadastro,
         semCpfJustificativa?, semCpfAprovadoPor?, semCpfAprovadoEm?, createdAt, updatedAt)
ResponsavelLegal(id, paciente_id, nome, cpf (cifrado, obrigatório), cpfHash, parentesco, telefone, email)
PacienteVersao(id, paciente_id, dados (cifrados), alteradoPor, origem, createdAt)   (histórico — D-092)
ConviteCadastro(id, paciente_id, tokenHash, modo LINK|QUIOSQUE, areaAtuacao, criadoPor, criadoEm, expiraEm, enviadoPorEmailEm?, documentoConferidoPor?, usadoEm?, canceladoEm?)
SessaoCadastro(id, convite_id, codigoHash?, codigoExpiraEm?, tentativasCodigo, codigoEnviadoEm?, tokenHash?, criadaEm, confirmadaEm?, expiraEm?, ip, dispositivo)
ModeloAnamnese(id, areaAtuacao, versao, perguntas jsonb, status RASCUNHO|PUBLICADO, publicadoEm)
FichaAnamnese(id, paciente_id, modelo_id, convite_id UK, documento_id UK, origem, peloResponsavel, respostas, alertas, acompanhante? (cifrados), criadaEm, validadeMeses, validaAte)   (somente inclusão — D-102, D-118)
RevisaoAnamnese(id, ficha_id, profissional_id, agendamento_id?, revisadaEm)   (somente inclusão — D-118)
Prontuario(id, paciente_id UK, createdAt)
PedidoOrcamento(id, paciente_id, profissional_id, registro_id UK, enviadoEm, situacao PENDENTE|ATENDIDO, orcamento_id?, atendidoPor?, atendidoEm?) + ItemPedidoOrcamento(id, pedido_id, ordem, categoria_id, categoriaNome, descricao, valorSugerido?)   (D-140)
PedidoAssinaturaRegistro(id, registro_id, tokenHash UK, criadoPor, criadoEm, expiraEm, enviadoPara?, tentativasCpf, usadoEm?, canceladoEm?)   (link para assinar depois — D-137)
AssinaturaRegistroAtendimento(id, registro_id UK, documento_id UK, criadoEm)   (somente inclusão — D-136; o documento é do tipo REGISTRO_PROCEDIMENTO)
ConfiguracaoProntuario(id, areaAtuacao, campoQueixa, campoEvolucao, campoConduta, campoProcedimentos, campoDenteRegiao, campoEncaminhamento, sigiloReforcado, emergenciaPermitida, criadoPor, criadoEm)   (somente inclusão; vale a mais recente da área — D-120)
VinculoProfissionalPaciente(id, paciente_id, profissional_id, origem CHECKIN|MANUAL|TRANSFERENCIA, inicio, criadoPor, motivo, vinculoAnterior_id?, fim?, encerradoPor?, motivoEncerramento?)   (D-118)
RegistroAtendimento(id, prontuario_id, paciente_id, profissional_id, areaAtuacao, agendamento_id? UK, configuracao_id?, conteudo (cifrado: campos + textos + procedimentos), hashConteudo, alertaFicha?, atendidoEm, assinadoEm, ip, dispositivo)   (somente inclusão — D-121)
AdendoRegistro(id, registro_id, profissional_id, texto (cifrado), hashConteudo, criadoEm, ip, dispositivo)   (somente inclusão — D-121)
AcessoEmergencia(id, profissional_id, paciente_id, justificativa (cifrada), inicio, fim, ip, dispositivo)   (somente inclusão — D-122)
ConferenciaAcessoEmergencia(id, acesso_id UK, situacao CONFERIDO|QUESTIONADO, comentario?, conferidoPor, conferidoEm)   (somente inclusão — D-125)
Procedimento(id, prontuario_id, profissional_id, itemOrcamento_id?, categoria, descricao, denteRegiao, realizadoEm, documento_id, statusAssinatura)
AdendoProcedimento(id, procedimento_id, autor_id, texto, documento_id, createdAt)
Consultorio(id, nome, ativo)
DisponibilidadeProfissional(id, profissional_id, consultorio_id, diaSemana, horaInicio, horaFim, vigenciaInicio, vigenciaFim)
ExcecaoAgenda(id, profissional_id, consultorio_id?, inicio, fim, tipo, motivo)
SolicitacaoMaster(id, tipo NOVO|PROMOCAO, usuarioAlvo_id? (promoção), nomeCompleto, cpf (cifrado), cpf_hash, email, telefone?, justificativa, situacao PENDENTE|ATENDIDA|RECUSADA|CANCELADA, solicitadoPor, solicitadoEm, respondidoPor?, respondidoEm?, respostaMotivo?, usuarioCriado_id? (novo atendido))   (D-114, D-117)
PedidoBloqueio(id, profissional_id, consultorio_id?, inicio, fim, motivo, situacao PENDENTE|APROVADO|RECUSADO|CANCELADO, pedidoPor, pedidoEm, respondidoPor?, respondidoEm?, excecao_id?)   (D-113)
BloqueioConsultorio(id, consultorio_id, inicio, fim, motivo, criadoPor, criadoEm, canceladoPor?, canceladoEm?)   (D-113)
Agendamento(id, paciente_id, profissional_id, consultorio_id, periodo tstzrange, categoriaPrevista, status, motivoCancelamento, agendamentoOrigem_id?, createdAt)
AvisoChegadaCiente(id, agendamento_id UK, profissional_id, cienteEm)   (somente inclusão — D-111)
ConfiguracaoTaxa(id, forma, parcelas, percentual, valorFixo, provedor?, vigenciaInicio, criadoPor, criadoEm)   (somente inclusão — D-127)
ConfiguracaoRepasse(id, categoria_id, percentualProfissional, vigenciaInicio, criadoPor, criadoEm)   (somente inclusão — D-127)
ConfiguracaoFinanceira(id, limiteDescontoPercentual, modoCalculo, momentoRepasseCarne, jurosCarneMensal, criadoPor, criadoEm)   (somente inclusão; vale a última — D-127)
ConfiguracaoPermissaoFinanceira(id, adminPodeEstornar, criadoPor, criadoEm)   (somente inclusão; vale a última — D-131)
Orcamento(id, paciente_id, situacao ABERTO|FECHADO|CANCELADO, observacao?, criadoPor, criadoEm, fechadoPor?, fechadoEm?, canceladoPor?, canceladoEm?, motivoCancelamento?)   (D-128)
ItemOrcamento(id, orcamento_id, ordem, categoria_id, descricao?, profissional_id, valorProcedimento, descontoTipo?, descontoPercentual?, descontoInformado?, valorDesconto, valorFinal, descontoMotivo?, descontoSituacao, descontoPedidoPor?, descontoDecididoPor?, descontoDecididoEm?, descontoResposta?)   (D-128)
Pagamento(id, orcamento_id, forma, numeroParcelas, carne, base, valorCobrado, valorTaxa, valorJuros, valorRecebido, taxa_id, taxaPercentual, taxaValorFixo, taxaProvedor?, modoCalculo, jurosCarneMensal, situacao PENDENTE|PARCIAL|QUITADO|CANCELADO|ESTORNADO, registradoPor, registradoEm, canceladoPor?, canceladoEm?, motivoCancelamento?)   (D-130)
Parcela(id, pagamento_id, numero, valor, valorPago, vencimento, situacao PENDENTE|PAGA|CANCELADA, quitadaEm?)   (boleto/carnê; ATRASADA só na consulta — D-130)
LancamentoPagamento(id, pagamento_id, parcela_id?, tipo RECEBIMENTO|ESTORNO, valor, observacao?, registradoPor, registradoEm)   (somente inclusão — D-130)
Repasse(id, pagamento_id, itemOrcamento_id, profissional_id, valorProcedimento, percentualProfissional?, valor, momento IMEDIATO|CONFORME_PAGAMENTO|NA_CONTRATACAO, valorLiberado, valorPago, situacao ATIVO|CANCELADO)   (D-131)
AcertoRepasse(id, profissional_id, valor, observacao?, registradoPor, registradoEm)   (somente inclusão — D-131)
Documento(id, tipo, paciente_id, chaveArmazenamento, sha256, tamanhoBytes, criadoEm)   (somente inclusão)
Assinatura(id, documento_id, provedor, identificadorProvedor?, tipoSignatario, nomeSignatario, metodo DESENHO|NOME_DIGITADO, evidencias (cifradas), assinadoEm)   (somente inclusão)
EntregaDocumento(id, documento_id, tokenHash, criadaEm, expiraEm, downloads, tentativasCpf, ultimoDownloadEm?)   (D-094)
TermoVersao(id, tipo, versao, texto, vigenciaInicio)
AceiteTermo(id, termo_id, paciente_id, aceitoEm, ip, dispositivo, origem)
AuditLog(id, usuario_id, acao, entidade, entidadeId, ip, justificativa, ocorridoEm)
```

Todos os enums persistidos como STRING.

---

## 13. Arquitetura e stack

**Backend**: Java 25, Spring Boot 4.2.x, Maven, Spring Modulith (só registro de eventos — D-078), Spring Web MVC, Spring Security + OAuth2 Resource Server (JWT), Spring Data JPA, PostgreSQL, Flyway, Validation, WebSocket, Mail, Thymeleaf, Actuator, springdoc-openapi, MapStruct, openhtmltopdf, ZXing, SDK S3, Bucket4j.

Versões: Spring Boot **4.2.0**, Spring Modulith **2.2.0** (GA, via `spring-modulith-bom`), Lombok (gerenciado pelo Boot) + MapStruct.
Pacote base e `groupId`: **`br.com.clinicaviene`** (D-062), com as camadas como subpacotes (D-078).

**Eventos do Modulith (D-059)**: `completion-mode=archive` (concluídos vão para `event_publication_archive`), `republish-outstanding-events-on-restart=true`, tabelas criadas pelo Flyway (inicialização automática desligada). Eventos carregam só ids, nunca dados pessoais.

**Frontend** (estrutura e sessão: D-081): Angular **22.3** (standalone components, zoneless — sem zone.js, SCSS, sem SSR — D-057), **Angular Material** (componentes, MIT — D-084) + **calendário da agenda próprio** (D-085); identidade visual Viene (D-082); `signature_pad`, Vitest, Playwright.

**Infra**: Docker (imagens multi-stage, processos sem root), `compose.yaml` na raiz (Postgres `18.7-alpine`, Mailpit, SeaweedFS `4.55` como S3 de dev — D-056; backend e frontend no profile `app` — frontend em nginx com `/api/` encaminhado ao backend no mesmo domínio). Storage de produção: A CONFIRMAR após análise de custos (D-060), credenciais no `.env` (fora do Git) a partir de `.env.example`, GitHub Actions.

**Estrutura do repositório (D-044, D-064)**: `backend/` (Maven + `Dockerfile`), `frontend/` (Angular + `Dockerfile` + `nginx.conf`), `docs/`, `.github/workflows/`, `compose.yaml` e `.env.example` na raiz. Não há pasta `docker/` (criar só se surgir configuração de infraestrutura que não pertença a um dos projetos).

**Lombok (D-051)**: permitido `@Getter`, `@Setter` (só onde necessário), `@NoArgsConstructor(access = PROTECTED)` em entidades, `@RequiredArgsConstructor` em services, `@Slf4j`, `@Builder` pontual. Proibido `@Data`, `@EqualsAndHashCode`, `@ToString`, `@AllArgsConstructor` em entidades JPA e `@Value` em geral (usar `record`). `equals`/`hashCode` de entidade à mão, só pelo id. DTOs sempre `record`. `lombok.config` com `config.stopBubbling = true` e `lombok.addLombokGeneratedAnnotation = true`. Verificado por teste ArchUnit.

**Banco e migrations (D-047)**: Flyway com SQL puro em `backend/src/main/resources/db/migration/`; `ddl-auto=validate`. Extensões (`btree_gist`) e as tabelas `event_publication`/`event_publication_archive` do Modulith também vêm de migrations (D-049/D-050/D-059). Em dev, migrations só com `CREATE`. `INSERT` de dados fictícios apenas para testes, em `backend/src/test/resources/db/testdata/` (carregado só no perfil de teste). `ALTER`/`UPDATE`/`DELETE`/`DROP` somente com aprovação do autor. Seeds de configuração real (taxas, repasses, termos, primeiro MASTER): forma A CONFIRMAR (D-048).

**Padrões**: DTOs com records; controllers finos; regras no domínio/serviço; erros com Problem Details (RFC 9457); API versionada `/api/v1`; OpenAPI documentado.

**Pontos de extensão futuros**
- `GatewayPagamento` (adaptadores por provedor; webhooks idempotentes; taxa do gateway separada).
- `ProvedorAssinatura`.
- `CanalNotificacao` (e-mail, SMS, WhatsApp).
- **Chatbot da recepção**: chama os mesmos casos de uso com as mesmas permissões do usuário logado; confirmação explícita antes de qualquer ação que altere dados; nunca envia dado clínico ao provedor de LLM sem contrato e base legal (transferência internacional). Ações permitidas a definir.

---

## 14. Testes e CI/CD

- **Backend unitário**: JUnit 5 + Mockito + AssertJ. Foco total nas fórmulas financeiras (tabela de casos, arredondamento, soma das parcelas).
- **Backend integração**: `@SpringBootTest` + Testcontainers (PostgreSQL; SeaweedFS via `GenericContainer` para storage) + REST Assured + GreenMail. Testes de autorização por perfil.
- **Arquitetura**: ArchUnit (regras do Lombok; regras de acesso a dados de saúde a avaliar — D-078).
- **Frontend unitário**: Vitest.
- **E2E navegador**: Playwright contra o ambiente docker-compose.
- **Cobertura**: JaCoCo (meta inicial 80% em `financeiro`, `prontuario`, `identidade`).
- **CI (GitHub Actions)** — `.github/workflows/ci.yml`, roda em **todo push** (desenvolvimento direto na `main` — D-058). Hoje: job `backend` (build + testes unitários e de integração com `./mvnw verify` + relatórios de teste e JaCoCo como artefatos), job `frontend` (npm ci, lint com angular-eslint, Prettier, Vitest, build de produção) e job `docker` (valida `compose.yaml` e constrói as imagens do backend e do frontend, sem publicar). Meta: testes front, E2E, cobertura, Spotless/lint, scan de dependências (Dependabot/Trivy), build da imagem Docker, adicionados conforme existirem. CI vermelho na `main` é corrigido antes de qualquer outra implementação. Formatação do backend (Spotless/palantir) com check desligado até a primeira formatação (D-063).
- **CD**: **adiado** (D-046) — sem deploy por enquanto. Quando houver hospedagem: publicação da imagem no GHCR em merge na `main` + deploy.

---

## 15. Glossário

- **Base**: valor que a clínica deve receber líquido (procedimento − desconto).
- **Valor cobrado**: o que o paciente paga (base + taxa da forma de pagamento).
- **Repasse**: parte do profissional.
- **Snapshot**: cópia das configurações usadas num pagamento.
- **Vínculo**: permissão de um profissional para atuar no prontuário de um paciente.
