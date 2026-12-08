# ClinicaViene — Integridade: LGPD, leis e normas que o sistema segue

> **Para que serve este documento**: mapear, ponto a ponto, **o que o sistema faz** para cumprir a LGPD e as normas
> da área da saúde, **qual lei ou princípio** justifica cada escolha e **onde a decisão está registrada**
> (`docs/DECISOES.md`, `D-xxx`). Serve para o advogado validar, para a clínica se defender em caso de questionamento e
> para quem mexer no sistema saber por que as coisas são como são.
>
> **Atualização obrigatória**: toda implementação que mude quem acessa dados, como eles são guardados, o que é
> registrado ou o que vai para fora da clínica atualiza este arquivo no mesmo commit.
>
> **Aviso**: as referências legais foram levantadas durante o desenvolvimento e **precisam ser validadas por advogado
> especializado em saúde e LGPD** antes de o sistema entrar em produção. Itens marcados com ⚖️ dependem dessa validação.
>
> Última revisão: 2026-12-08 (D-142).

---

## 1. Leis e normas de referência

| Norma | O que importa para o sistema |
|---|---|
| **LGPD — Lei 13.709/2018** | Bases legais (art. 7º e 11), princípios (art. 6º), crianças e adolescentes (art. 14), conservação após o fim do tratamento (art. 16), direitos do titular (art. 18), registro das operações (art. 37), encarregado/DPO (art. 41), segurança (art. 46), comunicação de incidentes (art. 48). |
| **Lei 13.787/2018** | Prontuário em meio digital: guarda, integridade e prazo mínimo de **20 anos** a partir do último registro. ⚖️ |
| **Lei 14.063/2020** | Níveis de assinatura eletrônica (simples, avançada, qualificada) e seu uso. |
| **MP 2.200-2/2001** | ICP-Brasil; o art. 10, §2º admite outros meios de comprovar autoria e integridade quando aceitos pelas partes. |
| **Código de Ética Odontológica (Resolução CFO-118/2012)** | Sigilo profissional e obrigatoriedade do prontuário, legível, atualizado e bem guardado. ⚖️ |
| **Resolução CFO 91/2009** | Prontuário odontológico eletrônico e certificação (NGS2). ⚖️ |
| **Código de Ética do Psicólogo (Resolução CFP 010/2005) e normas do CFP sobre registro documental** | Sigilo reforçado dos registros psicológicos, restritos a psicólogos. ⚖️ |
| **Código de Defesa do Consumidor (Lei 8.078/1990)** | Informação clara de preço e condições no orçamento. |
| **Lei 13.455/2017** | Permite preço diferente conforme a forma de pagamento (base do acréscimo no cartão). ⚖️ |

---

## 2. Bases legais do tratamento (LGPD art. 7º e 11)

| Tratamento | Base legal | Consequência no sistema | Decisão |
|---|---|---|---|
| Atendimento, ficha de saúde e prontuário | **Tutela da saúde** (art. 11, II, "f") e **cumprimento de obrigação legal** (art. 11, II, "a" — guarda do prontuário) | Não dependem de consentimento: o paciente não "desliga" o prontuário, e o pedido de exclusão é respondido com a guarda obrigatória (art. 16, I). | D-027 |
| Cadastro e financeiro | Execução de contrato e obrigação legal (art. 7º, II e V) | Dados de cadastro, orçamento e pagamento guardados para cumprir o contrato e as obrigações fiscais. | §11 do CONTEXTO |
| Lembretes por WhatsApp/SMS, promoções, fotos de antes/depois, pesquisas | **Consentimento** específico (art. 7º, I, e art. 8º) | Opcionais, **desmarcados por padrão**, revogáveis a qualquer momento; o sistema consulta o consentimento ativo antes de usar. | D-093, D-096 |
| Menores de idade | Art. 14 | Pré-cadastro de menor **exige responsável legal**; quem assina a ficha e os procedimentos é o responsável. | D-024, D-053, D-136 |

---

## 3. Princípios da LGPD (art. 6º) e como o sistema os atende

| Princípio | Como o sistema atende |
|---|---|
| **Finalidade e adequação** | Cada dado tem um uso declarado; consentimentos separados por finalidade (D-093). |
| **Necessidade (minimização)** | Cada perfil vê só o que precisa (D-003, D-088). A recepção vê CPF **mascarado**. O PDF do procedimento traz só os procedimentos, sem anotações clínicas (D-136). E-mails não levam dado de saúde (D-026). O serviço de CEP recebe só os 8 dígitos (D-119). O e-mail de acesso de emergência não leva o nome do paciente (D-122). |
| **Livre acesso e transparência** | Política de privacidade versionada e aceita no cadastro, com registro da versão (D-096). O paciente recebe os documentos que assina (D-094). |
| **Qualidade dos dados** | O paciente confere e corrige os próprios dados ao assinar a ficha (D-091). A ficha de saúde tem **validade** (12 meses) e revisão registrada pelo profissional (D-118). |
| **Segurança e prevenção** | Criptografia, 2FA, limites de tentativa, auditoria imutável — ver §7 e §8. |
| **Não discriminação** | Dados de saúde usados só no atendimento; nenhum uso para fins comerciais sem consentimento. |
| **Responsabilização e prestação de contas** | Trilha de auditoria somente inclusão (D-076) e este documento. |

---

## 4. Quem acessa o quê (dados de saúde)

| Perfil | Ficha de saúde e prontuário | Outros dados | Por quê |
|---|---|---|---|
| **PROFISSIONAL** | Só com **vínculo ativo** com o paciente (nasce na chegada à consulta) ou **acesso de emergência** vigente. Vê o conteúdo só dos registros **da própria área**; de outras áreas, só que houve atendimento. Do cadastro, vê só **nome e idade**: sem CPF, endereço ou contatos, e sem baixar os PDFs assinados, que trazem esses dados (D-139). | Própria agenda e horários; os **próprios** repasses (nome do paciente e procedimento, nada clínico) e recibos (D-142). | Sigilo profissional e necessidade: só quem atende lê (D-004, D-088, D-118, D-121, Q-016 → D-124). |
| **ADMIN (recepção)** | **Nunca** lê conteúdo clínico. | Cadastro (CPF mascarado), agenda, orçamento, pagamentos, vínculos (só metadados). Dos procedimentos, só categoria, descrição e valor, para o orçamento (D-140). | Menor privilégio (D-003). |
| **MASTER** | **Nunca** lê conteúdo clínico, **nem por emergência** — a dona não é profissional de saúde (D-088, D-139). | Tudo de gestão; acompanha e confere os acessos de emergência. | Tutela da saúde só por profissionais de saúde (art. 11, II, "f"); necessidade; sigilo. |
| **DEV** | Nunca. | Gestão técnica de usuários; sem acesso a dados de pacientes em produção. | D-003. |

**Garantias técnicas dessa separação**

- A regra fica no **backend**, num único ponto (`AcessoProntuarioService`). Quem não pode recebe 403 antes de qualquer leitura (D-122).
- Testes automáticos confirmam que ADMIN, MASTER e DEV são barrados (ProntuarioIT, FichaSaudeIT, AcessoEmergenciaIT, ProntuarioControllerIT).
- Uma **regra de arquitetura (ArchUnit)** impede que outra parte do código leia os dados de saúde por fora do serviço responsável, que é o que audita (D-105).

**Acesso de emergência ("break-glass")** — D-007, D-122, D-125

- **Quem pode**: só profissional sem vínculo, e só nas áreas que permitem. A psicologia vem com a emergência **desligada** (D-070, Q-015).
- **Regras**: motivo administrativo obrigatório e cifrado; vale **24 h** e vence sozinho.
- **Quem é avisado**: o MASTER e o profissional responsável pelo paciente, **na hora**.
- **Registro**: cada abertura fica registrada, com o que foi aberto e quando.
- **Conferência**: o MASTER confere **depois**, marcando "conferido" ou "questionado".
- **Por que depois**: aprovação prévia foi **recusada** porque travaria o atendimento na urgência (R-016).

---

## 5. Integridade e valor de prova

| Ponto | Como o sistema garante | Decisão |
|---|---|---|
| Prontuário, ficha de saúde, documentos e assinaturas **não podem ser alterados** | Tabelas **somente inclusão**: o banco recusa `UPDATE`/`DELETE` por trigger. Correção só por **adendo** (só o autor) ou nova versão. | D-005, D-102, D-121 |
| Conteúdo íntegro | Cada registro de atendimento e cada adendo tem **hash SHA-256**, conferido a cada leitura. A tela avisa se não conferir. | D-121 |
| PDF íntegro | O SHA-256 do PDF fica no banco e é conferido a cada download. | D-102 |
| Ficha de saúde | O paciente preenche e assina; a versão do modelo de perguntas usada fica ligada à ficha. | D-088, D-096 |
| Configurações que afetam registros | Versões somente inclusão: mudar a configuração **não altera o passado** (cada registro guarda os campos que valiam). | D-120 |
| Financeiro | Pagamento guarda **snapshot** das taxas e percentuais usados — nunca se recalcula o passado. Estorno é lançamento inverso, não apagamento. A planilha exportada e o recibo do acerto não levam nomes de pacientes; a planilha neutraliza fórmulas. | D-013, D-130, D-142 |

---

## 6. Assinatura eletrônica (Lei 14.063/2020)

- **Paciente** — assinatura desenhada na tela ou nome digitado, com declaração obrigatória e **trilha de evidências**: como a identidade foi confirmada, data e hora, IP, aparelho, ids e hash. Objetivo: assinatura **avançada**, com o provedor interno ou a ZapSign. ⚖️ D-090, D-102.
- **Identidade, conforme o caminho**:
  - **Ficha pelo link**: código enviado ao e-mail do paciente (D-100).
  - **Ficha no quiosque**: a recepção confere o documento com foto e registra quem conferiu (D-091).
  - **Procedimento na hora**: assinatura presencial, na sessão autenticada do profissional (D-136).
  - **Procedimento pelo link**: link de uso único, enviado ao e-mail ou mostrado em QR, mais o CPF de quem assina; 5 CPFs errados bloqueiam o link (D-137).
- **Profissional** — o registro do atendimento é feito na sessão autenticada dele (login com 2FA) e guarda o hash. Certificado ICP-Brasil está previsto (Fase 6D; preferência da Resolução CFO 91/2009). ⚖️
- **O que entra no PDF do procedimento**: só os procedimentos — paciente, profissional, data e o que foi feito. As anotações clínicas ficam no prontuário (D-136).

---

## 7. Segurança técnica (LGPD art. 46)

| Medida | Detalhe | Decisão |
|---|---|---|
| Criptografia de campos | **AES-256-GCM** com chave versionada (rotação possível) em CPF, respostas da ficha de saúde, alertas, conteúdo do prontuário, adendos, evidências de assinatura, motivo do acesso de emergência. | D-052, D-102, D-121, D-122 |
| CPF buscável sem ficar exposto | `cpf_hash` com **HMAC-SHA256** e chave separada (nunca SHA puro). | D-052 |
| Documentos | PDFs cifrados **antes** de sair do servidor para o storage; acesso só por chave interna, nunca URL pública. | D-102 |
| Senhas | Argon2id; política de senha. | D-066, D-074 |
| Login | 2 passos com **2FA obrigatório** para a equipe; sessão curta (15 min) com renovação em cookie protegido; usuário desativado perde o acesso na hora. | D-071, D-072, D-068 |
| Tentativas | Limites e esperas em login, códigos, links públicos e reenvios; respostas genéricas que não revelam se CPF/e-mail existe. | D-073, D-079 |
| Links enviados ao paciente | Só o **hash** do token no banco; prazo; uso limitado; CPF exigido. Link enviado por engano pode ser **cancelado** pela recepção/MASTER, com motivo auditado; depois responde como inválido. | D-094, D-137, D-141 |
| Chaves e segredos | Só em variáveis de ambiente, nunca no repositório. | CLAUDE.md |
| Ambientes de teste | Só dados fictícios. | CLAUDE.md |
| Logs | Sem dados pessoais ou sensíveis. | §11 do CONTEXTO |
| Fontes do sistema | Hospedadas no próprio sistema (sem Google Fonts): o navegador não envia o IP do usuário a terceiros. | D-082 |

---

## 8. Auditoria (responsabilização — LGPD art. 6º, X, e art. 37)

- Tabela `audit_log` **somente inclusão** (trigger no banco): quem, o quê, quando, IP e justificativa quando houver (D-076).
- **Toda leitura** de ficha de saúde e prontuário é registrada, inclusive a abertura da lista e o download de PDF (D-006, D-118, D-121).
- Também ficam registrados: criação e encerramento de vínculo, acessos de emergência e cada uso, consentimentos, links gerados, downloads, CPF errado em links, mudanças de perfil e configurações financeiras.

---

## 9. Comunicações com o paciente

- E-mails **não levam dado de saúde nem PDF anexado**: só o link; a página pede o CPF (D-026, D-094).
- O link de documento vale **7 dias**, até **5 downloads**, e **5 CPFs errados** o bloqueiam (D-102).
- Lembretes e promoções só com o consentimento correspondente ativo (D-093).

---

## 10. Direitos do titular (LGPD art. 18)

- **Acesso e cópia**: o paciente recebe os documentos assinados. O fluxo formal de pedidos (acesso, correção, portabilidade) está previsto (§11 do CONTEXTO). ⚖️
- **Correção**: contato e endereço pela recepção, com versão auditada. Nome, CPF e nascimento só por nova ficha conferida e assinada (D-092).
- **Revogação de consentimento**: a qualquer momento, pela aba Privacidade; a recepção nunca marca consentimento pelo paciente (D-104).
- **Exclusão**: o prontuário não é apagado — guarda obrigatória (art. 16, I; Lei 13.787/2018). ⚖️

---

## 11. Pendências que dependem do advogado ou da clínica

- [ ] Validar este documento inteiro com advogado de saúde/LGPD.
- [ ] Revisão dos textos: política de privacidade, termos e ficha de saúde (D-089). Incluir os operadores: hospedagem, e-mail, storage, assinatura e consulta de CEP (D-119).
- [ ] Dados da clínica nos termos: razão social, CNPJ, endereço, **encarregado (DPO)** (art. 41) (D-040).
- [ ] Prazos de retenção do prontuário e dos demais dados (D-040).
- [ ] **RIPD** (relatório de impacto), **registro das operações de tratamento** (art. 37) e **plano de resposta a incidentes** (art. 48).
- [ ] Contratos com operadores: hospedagem, e-mail, storage, assinatura, gateway (D-041, D-060).
- [ ] Texto do aviso de sigilo reforçado e regras da psicologia (Q-015).
- [ ] Quem lê a justificativa do acesso de emergência numa apuração formal (resolvido em parte pela D-125).
- [ ] Certificado ICP-Brasil do profissional e certificação do prontuário eletrônico (Resolução CFO 91/2009).

---

## 12. Em discussão (ainda não implementado)

### 12.1 MASTER (dona da clínica) com acesso ao prontuário — **decidido em 2026-12-05: não** (D-139)

A dona não é dentista. Seguindo o mais legalmente correto, o MASTER continua sem acesso ao conteúdo clínico, nem por
emergência. Defesa jurídica da clínica: caso a caso, com o advogado. Comunicação a autoridades (ex.: psicologia): dever
do próprio profissional, que já tem acesso. A análise que levou à decisão:

Hoje o MASTER **não** lê conteúdo clínico (D-088). Análise para a decisão:

- A clínica (pessoa jurídica) é a **controladora** dos dados e guarda os prontuários. Mas, dentro dela, o acesso ao
  **conteúdo** precisa seguir a **necessidade** (LGPD art. 6º, III) e o **sigilo profissional** (Código de Ética
  Odontológica).
- Se a dona é **cirurgiã-dentista com CRO ativo**, e sobretudo se for a **responsável técnica** da clínica, o acesso
  aos prontuários **odontológicos** para supervisão técnica, continuidade do tratamento e qualidade é defensável: ela
  também está obrigada ao sigilo. ⚖️
- Se **não** é profissional de saúde, ler conteúdo clínico não tem base clara. A exceção é a **defesa da clínica em
  processo** (exercício regular de direitos, art. 7º, VI, e art. 11, II, "d"), caso a caso, com justificativa e
  registro.
- **Psicologia**: os registros psicológicos têm sigilo próprio do CFP e ficam restritos a psicólogos. Mesmo uma
  dentista não deve lê-los, e a emergência na psicologia só faria sentido entre psicólogos. ⚖️
- **Proposta para maior segurança jurídica**:
  - acesso do MASTER **só se houver CRO cadastrado** no usuário dela;
  - **só leitura**;
  - **só odontologia**;
  - a cada abertura, um **motivo escolhido numa lista** (supervisão técnica, pedido do paciente, auditoria interna,
    defesa jurídica);
  - tudo registrado na auditoria;
  - **psicologia excluída**.

### 12.2 Profissional envia procedimento e valor à recepção — **implementado em 2026-12-05** (D-140)

A recepção recebe só **categoria e descrição** do procedimento (sem dente/região) e o valor sugerido. Não recebe as
anotações clínicas (necessidade, art. 6º, III). É o mesmo dado que já vai para o orçamento, que precisa dele para a
cobrança.

### 12.3 Ficha de saúde vista pelo profissional sem os contatos

**Implementado em 2026-12-05** (D-139). O profissional vê:
- o nome;
- a data de nascimento ou idade, que importa clinicamente;
- as respostas da ficha.

Sem CPF, endereço, telefone e e-mail, e o botão do PDF completo sai da tela dele (o PDF assinado traz o cadastro todo
e não pode ser alterado). Fundamento: necessidade (art. 6º, III).
