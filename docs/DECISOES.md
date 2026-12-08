# ClinicaViene — Registro de Decisões

> Todas as ideias discutidas: aceitas, recusadas e a confirmar, com o motivo.
> Atualizar a cada implementação/discussão. Nunca apagar uma decisão: se mudar, marcar como **SUBSTITUÍDA por D-xxx**.
> Princípios permanentes: **LGPD à risca** e **máxima integridade e segurança jurídica para a clínica**.

Formato: `D-xxx — Título` · Status · Data · Decisão · Motivo.

---

## ✅ Aceitas

**D-001 — Stack Java 25 + Spring Boot 4.2.x + Angular + PostgreSQL** · 2026-11-26
Motivo: preferência do autor; Java 25 é LTS e compatível com Boot 4.2. Se a 4.2.0 final não estiver disponível no Initializr, usar a 4.1.x mais recente e subir depois.
Atualização 2026-11-26: mantido Spring Boot **4.2.0** (GA). Não voltar para 4.1 por causa de dependências (ver D-049).

**D-002 — Monólito modular com Spring Modulith** · 2026-11-26 · **SUBSTITUÍDA por D-078** (arquitetura em camadas; o Spring Modulith segue só para o registro de eventos — D-059)
Motivo: um time pequeno não precisa de microsserviços; módulos com limites verificados em teste facilitam crescer e integrar chatbot/gateway depois.

**D-003 — Perfis DEV, MASTER, ADMIN, PROFISSIONAL com menor privilégio** · 2026-11-26
ADMIN não vê conteúdo clínico; DEV não acessa dados de pacientes em produção. Motivo: minimização (LGPD art. 6º, III) e redução de risco de vazamento.

**D-004 — Prontuário pertence ao paciente; acesso por vínculo profissional↔paciente** · 2026-11-26
Substitui a ideia original de prontuário vinculado a um único profissional. Motivo: paciente pode ser atendido por mais de um profissional (especialidades diferentes); transferência vira encerrar/abrir vínculo, preservando histórico.

**D-005 — Prontuário, anamnese e documentos assinados são imutáveis (correção por adendo)** · 2026-11-26
Motivo: valor probatório; prontuário é documento legal.

**D-006 — Auditoria de leitura e alteração de dados de saúde** · 2026-11-26
Motivo: responsabilização e prova em caso de incidente ou disputa judicial.

**D-007 — Acesso de emergência ("break-glass") com justificativa, prazo e aviso ao MASTER** · 2026-11-26 · **Ajustada pela D-088**: só profissionais de saúde usam o acesso de emergência (MASTER/ADMIN/DEV nunca leem conteúdo clínico)
Motivo: atender paciente na ausência do profissional vinculado sem abrir mão do controle.

**D-008 — Cadastro com origem registrada: PACIENTE_LINK, PACIENTE_QUIOSQUE, RECEPCAO** · 2026-11-26
Motivo: provar quem forneceu as informações (risco de "eu disse que tinha alergia, mas marcaram que não").

**D-009 — Link de cadastro completo (dados + anamnese + termos + assinatura) vinculado a um pré-cadastro** · 2026-11-26
Recepção cria pré-cadastro mínimo → token de uso único, expira em 72h. Motivo: liga a identidade ao link, evita link genérico preenchido por terceiros e elimina erros de digitação da recepção.

**D-010 — Taxa calculada no modo "garantir o líquido" (gross-up)** · 2026-11-26
`valorCobrado = base / (1 − taxa)`. Motivo: a operadora cobra a taxa sobre o valor cobrado; somar a taxa por cima faz a clínica receber menos que o pretendido (ex.: R$ 1.000 em 3x → recebe R$ 996,25). Modo `ACRESCIMO_SIMPLES` mantido como opção configurável.

**D-011 — Desconto definido pela recepção (ADMIN/MASTER), por percentual ou valor, por item** · 2026-11-26
Motivo obrigatório; acima de limite configurável exige aprovação do MASTER. Desconto entra no cálculo (a observação antiga "desconto não entra em nenhum cálculo" era um bug).

**D-013 — Taxas e repasses configuráveis com vigência + snapshot no pagamento** · 2026-11-26
Motivo: mudar configuração não pode alterar pagamentos passados.

**D-014 — Taxa por forma de pagamento E por número de parcelas (1x–12x), com bandeira opcional e componente fixo** · 2026-11-26
Substitui a taxa única "crédito 2x ou mais = 5,99%". Motivo: operadoras cobram taxa diferente por quantidade de parcelas; boletos costumam ter tarifa fixa.

**D-017 — Orçamento com itens; N pagamentos por orçamento** · 2026-11-26
Substitui "1 pagamento por procedimento". Motivo: pacote de procedimentos pago junto e pagamento misto (PIX + cartão).

**D-018 — Status de pagamento PENDENTE/PARCIAL/QUITADO/CANCELADO/ESTORNADO, com parcelas pagas/restantes, valor por parcela e próximo vencimento sempre visíveis** · 2026-11-26
Cartão parcelado = QUITADO na aprovação (operadora assume); boleto/carnê = acompanhamento parcela a parcela.

**D-019 — Enums persistidos como STRING** · 2026-11-26
Substitui o uso de `ORDINAL` em `StatusPagamento`/`StatusSessao`. Motivo: reordenar enum corromperia dados silenciosamente.

**D-020 — `Sessao` renomeada para `Agendamento`, com consultório, início/fim e status completo** · 2026-11-26
Bloqueios de horário viram `BloqueioAgenda` (em vez de agendamento com paciente nulo).

**D-021 — Conflitos de agenda impedidos no banco (`EXCLUDE USING gist` + `tstzrange`)** · 2026-11-26
Motivo: garante que duas recepcionistas não marquem o mesmo horário simultaneamente.

**D-022 — Agenda com consultórios (N), disponibilidade recorrente e exceções** · 2026-11-26

**D-023 — Notificação de chegada em tempo real via WebSocket** · 2026-11-26

**D-024 — Menores de idade exigem responsável legal** · 2026-11-26 · Motivo: LGPD art. 14; ortodontia atende muitos menores.

**D-025 — Anamnese versionada com validade e revisão registrada pelo profissional** · 2026-11-26
Motivo: ficha antiga protege pouco; registrar a revisão mostra diligência do profissional.

**D-026 — E-mail não leva PDF com dado de saúde em anexo aberto (link autenticado ou PDF com senha)** · 2026-11-26
Motivo: dado sensível (LGPD art. 11 e 46); e-mail pode ir ao destinatário errado.

**D-027 — Base legal de saúde/obrigação legal para o atendimento; consentimento só para usos opcionais** · 2026-11-26
Motivo: se tudo dependesse de consentimento, a revogação inviabilizaria guardar o prontuário.

**D-028 — Confirmação por e-mail/SMS não é obrigatória para todos** · 2026-11-26
Obrigatória só para cadastro via link. Motivo: pacientes da zona rural sem celular.

**D-029 — Assinatura: interface `ProvedorAssinatura`; preferência por plataforma existente; tablet na recepção se possível** · 2026-11-26
Profissional preferencialmente com ICP-Brasil (Resolução CFO 91/2009 – NGS2).

**D-030 — Pontos de extensão: `GatewayPagamento`, `CanalNotificacao`, chatbot via casos de uso com mesmas permissões** · 2026-11-26

**D-031 — Testes reais: unitário, integração (Testcontainers), E2E (Playwright), CI no GitHub Actions** · 2026-11-26

**D-032 — Git: branch por implementação (`backend-…`, `frontend-…`, `docker-…`, `ci-…`, `docs-…`), commits `tipo: descrição`, SEM coautoria de IA** · 2026-11-26 · Parte das branches **SUBSTITUÍDA por D-058** (commits e sem coautoria continuam valendo)
Reforçado por `.claude/settings.json` (`attribution` vazio) e `CLAUDE.md`.

**D-033 — Contexto entre máquinas via `CLAUDE.md` + `docs/CONTEXTO.md` + `docs/DECISOES.md` + `docs/CHECKLIST.md` versionados no repositório** · 2026-11-26
Motivo: chats não são compartilhados entre máquinas; o repositório é.

**D-034 — Construção em fases (não tudo de uma vez)** · 2026-11-26

**D-044 — Monorepo: raiz `Clinica-Viene/`, backend em `backend/`** · 2026-11-26
Projeto Maven (`pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/`, `src/`) movido para `backend/`; raiz fica com `CLAUDE.md`, `docs/`, `.claude/`, `compose.yaml`, `.env.example`, `.github/` e `.gitignore` geral (segredos, dumps, IDE). Caminhos de build ajustados no compose e no CI. Motivo: separar backend, frontend, docker e CI no mesmo repositório.

**D-045 — Sessões declaram o ambiente (completo ou só construção de código)** · 2026-11-26
No início de cada sessão o Claude pergunta se a máquina tem JDK 25/Docker/Node. Sem ambiente, não executa build/testes e marca itens como "testes pendentes de execução". Motivo: o autor trabalha em máquinas sem Java; evita tentativas de execução e garante honestidade sobre testes.

**D-046 — Começar só com CI (testes a cada push); CD adiado** · 2026-11-26
Workflow `.github/workflows/ci.yml` roda `./mvnw verify` (unitários + integração com Testcontainers) em todo push, de qualquer branch, e em PRs para a `main`. O CI entra na Fase 0 e é o **lugar oficial dos testes**: só se considera teste aprovado com CI verde. Após cada push, o Claude acompanha a execução (`gh run watch`, `gh run view --log-failed`, ou a API pública do GitHub quando não houver `gh`), corrige falhas e reenvia. Frontend, E2E, lint, cobertura, scan e build de imagem entram no CI conforme forem criados. **CD (publicar imagem no GHCR / deploy) fica para quando o projeto estiver avançado** e a hospedagem estiver definida (D-041). Motivo: ainda não há deploy, então CD agora não teria função; e, sem JDK em algumas máquinas do autor, o CI é onde os testes efetivamente rodam.

**D-047 — Política de migrations Flyway** · 2026-11-26
- Migrations em SQL puro (`backend/src/main/resources/db/migration/`).
- Em ambiente de dev: **apenas `CREATE`** (tabelas, índices, constraints, extensões).
- `INSERT` de **dados fictícios** permitido **só para testes**, em `backend/src/test/resources/db/testdata/`, incluído na `spring.flyway.locations` apenas no perfil de teste. Nunca em `src/main`.
- `ALTER`, `UPDATE`, `DELETE`, `DROP` e qualquer outra alteração: **só com aprovação explícita do autor**.
Motivo: controle total do autor sobre o schema; dados fictícios nunca chegam a produção (CLAUDE.md: nenhum dado real fora de produção, nenhum dado de teste dentro dela); evita alterações silenciosas de estrutura ou de dados.

---

**D-043 — UI: PrimeNG + FullCalendar** · 2026-11-26 · (saiu de A CONFIRMAR) · **Parte do PrimeNG SUBSTITUÍDA por D-084** (Angular Material); **parte do FullCalendar SUBSTITUÍDA por D-085** (calendário próprio)
PrimeNG (versão compatível com o Angular instalado) como biblioteca de componentes e FullCalendar (`@fullcalendar/angular`) para a agenda. Não bloqueia o `ng new`; as bibliotecas entram quando começarem as telas. Motivo: PrimeNG tem tabelas, formulários e componentes de calendário prontos para sistema administrativo; FullCalendar resolve visões de agenda por dia/semana/recurso (consultório/profissional).

**D-049 — Spring Modulith 2.2.0 (GA) via `spring-modulith-bom`** · 2026-11-26
O projeto foi gerado com `2.2.0-M1`; a 2.2.0 GA existe no Maven Central e foi adotada. Tabela `event_publication` (registro de eventos do Modulith, schema v2 para PostgreSQL) criada por migration Flyway, porque `ddl-auto=validate`. Motivo: não usar versão milestone; schema sempre via Flyway.

**D-050 — Docker Compose de dev: imagens fixadas, credenciais no `.env`, extensões via Flyway** · 2026-11-26
- `compose.yaml` na raiz. Postgres fixado em `postgres:18.7-alpine` (nada de `latest`); o mesmo vale para os testes (Testcontainers).
- Credenciais via variáveis do `.env` (no `.gitignore`); `.env.example` versionado com valores fictícios.
- Extensão `btree_gist` criada por migration Flyway (`CREATE EXTENSION IF NOT EXISTS btree_gist;`), não por script de init do Docker, para valer em todos os ambientes (dev, teste, produção).
- O serviço `backend` fica no profile `app` do compose: `docker compose up` sobe só a infraestrutura (usada pelo `spring-boot-docker-compose` ao rodar pela IDE); `docker compose --profile app up` sobe tudo.
Motivo: builds reprodutíveis, nenhum segredo no Git, e a extensão necessária para a exclusão de conflitos de agenda (D-021) existir em qualquer banco.

**D-051 — Dependências e regras do Lombok** · 2026-11-26
- Removido `thymeleaf-extras-springsecurity6` (Thymeleaf só para PDF/e-mail). Mantido `spring-boot-devtools`.
- Lombok mantido (versão gerenciada pelo Boot 4.2.0: 1.18.48, compatível com Java 25), com regras:
  - Permitido: `@Getter`, `@Setter` (só onde necessário), `@NoArgsConstructor(access = PROTECTED)` em entidades, `@RequiredArgsConstructor` em services, `@Slf4j`, `@Builder` pontual.
  - Proibido: `@Data`, `@EqualsAndHashCode`, `@ToString` e `@AllArgsConstructor` em entidades JPA; `@Value` (usar `record`).
  - `equals`/`hashCode` das entidades escritos à mão, baseados apenas no id. DTOs sempre `record`.
  - `annotationProcessorPaths` na ordem: `lombok`, `lombok-mapstruct-binding`, `mapstruct-processor`.
  - `lombok.config` com `config.stopBubbling = true` e `lombok.addLombokGeneratedAnnotation = true` (JaCoCo ignora código gerado).
  - Teste ArchUnit falha se `@Data`, `@EqualsAndHashCode`, `@ToString` ou `@AllArgsConstructor` forem usados em `@Entity`, ou `@Value` em qualquer classe.
Motivo: `@Data`/`@EqualsAndHashCode`/`@ToString` em entidades causam bugs clássicos de JPA (lazy loading disparado, recursão infinita, hashCode instável em coleções) e podem vazar dado pessoal em log via `toString`.

**D-052 — CPF criptografado (AES-GCM) + `cpf_hash` (HMAC-SHA256) para unicidade e busca** · 2026-11-26
- CPF guardado criptografado com AES-256-GCM via `AttributeConverter` (IV aleatório por valor), com **chave versionada** vinda do ambiente (o valor cifrado carrega o id da versão da chave → permite rotação).
- Coluna `cpf_hash` = HMAC-SHA256 do CPF normalizado (só dígitos) com chave secreta própria (diferente da de criptografia). **Não usar SHA puro**: CPF tem ~1 bilhão de combinações e seria revertido por força bruta.
- Índice único parcial em `cpf_hash` (`WHERE cpf_hash IS NOT NULL`). Busca por CPF = calcular o HMAC e buscar pelo hash.
- Mesmo tratamento para o CPF do responsável legal (e, por coerência, do `Usuario` — ver DUVIDAS).
- **Chave perdida = dado irrecuperável**: backup das chaves separado do backup do banco, procedimento de rotação documentado (CONTEXTO §11).
Motivo: CPF é identificador forte; criptografia em repouso limita o dano de vazamento do banco (LGPD art. 46), e o HMAC mantém unicidade e busca sem expor o valor.

**D-053 — Paciente sem CPF** · 2026-11-26
- CPF **opcional para menores de 18 anos**; nesse caso o CPF do responsável legal é obrigatório.
- Adulto continua com CPF obrigatório; exceção só aprovada pelo MASTER, com justificativa e registro em auditoria.
- Sem CPF: alerta de possível duplicidade quando nome + data de nascimento + responsável coincidirem.
Motivo: bebês e crianças frequentemente não têm CPF; o alerta reduz cadastros duplicados sem bloquear o atendimento.

**D-054 — Branches da Fase 0 empilhadas, na ordem definida pelo autor** · 2026-11-26 · **SUBSTITUÍDA por D-058** (as 7 branches foram integradas na `main` por fast-forward, com CI verde)
Ordem: 1) `docs-fundacao-projeto` → 2) `backend-estrutura-monorepo` → 3) `docker-compose-base` → 4) `ci-pipeline-inicial`. Cada uma criada a partir da anterior (a `main` ainda não tem nada disso); PRs devem ser mergeados nessa ordem. Substitui as branches locais provisórias `backend-estrutura-pasta-backend`, `ci-testes-backend` e `docs-politica-migrations` (nunca publicadas).
Motivo: o autor não está presente para mergear entre uma e outra; empilhar mantém uma branch por implementação sem bloquear o trabalho.

**D-057 — Frontend: Angular 22.3, zoneless, sem SSR, servido por nginx com `/api/` no mesmo domínio** · 2026-11-26
- Gerado com `ng new` (Angular CLI 22.3.0): standalone, **zoneless** (padrão atual do Angular, detecção de mudanças por signals), SCSS, Vitest, roteamento, **sem SSR** (sistema interno autenticado; SEO irrelevante e SSR traria um servidor Node a mais para proteger).
- Produção/compose: imagem `nginxinc/nginx-unprivileged` (sem root); o nginx encaminha `/api/` para o backend → mesmo domínio, sem CORS, cookies/tokens mais simples de proteger. Em dev, `ng serve` usa `proxy.conf.json` com o mesmo efeito.
- Branch `frontend-projeto-angular`, empilhada sobre `ci-pipeline-inicial` (D-054).
Motivo: stack atual e enxuta; menos superfície de ataque.

**D-058 — Desenvolvimento direto na `main`, sem branches e sem PRs** · 2026-11-26
Substitui a parte de branches da D-032 e a D-054. Commits continuam no formato `tipo: descrição`, um por implementação/alteração, sem coautoria; push direto na `main`. O CI roda a cada push e continua sendo o lugar oficial dos testes; CI vermelho na `main` é corrigido antes de qualquer outra implementação. A proteção da `main` (Q-007) deixa de exigir PR.
Motivo: decisão do autor — projeto de uma pessoa só; branches empilhadas e PRs davam trabalho sem revisor para justificá-los.

**D-056 — SeaweedFS como storage S3 de desenvolvimento e teste** · 2026-11-26 · (saiu de A CONFIRMAR)
- Substitui o MinIO previsto no planejamento. Motivo da troca: as imagens oficiais do MinIO foram removidas do Docker Hub e do Quay em 2026 (verificado em 26/11/2026: `minio/minio` inexistente nos dois registros).
- SeaweedFS (Apache-2.0), imagem com versão fixada (`chrislusf/seaweedfs:4.55`), modo S3 (`server -s3`), **apenas em dev e testes**.
- O código usa **apenas o AWS SDK S3 com endpoint configurável**, para o storage ser intercambiável (dev, teste e produção podem ser diferentes).
- Testes de integração do storage com `GenericContainer` do Testcontainers (não há módulo Testcontainers dedicado ao SeaweedFS).
- Em dev, S3 sem autenticação (porta só em `127.0.0.1`); credenciais entram com o módulo `documentos` (Fase 2).
Motivo: alternativa livre, leve e ativa; o endpoint configurável evita prender o projeto a um fornecedor.

**D-059 — Eventos do Spring Modulith arquivados, reprocessados ao reiniciar, schema só via Flyway** · 2026-11-26
- `spring.modulith.events.completion-mode=archive`: eventos concluídos vão para `event_publication_archive` (nada é apagado).
- `spring.modulith.events.republish-outstanding-events-on-restart=true`: eventos pendentes são reprocessados ao reiniciar.
- Tabelas `event_publication` (V2) e `event_publication_archive` (V3) criadas pelo Flyway; inicialização automática de schema do Modulith desligada (`spring.modulith.events.jdbc.schema-initialization.enabled=false`).
- Eventos carregam **apenas ids**, nunca dados pessoais (o evento fica serializado no banco).
- Limpeza periódica do arquivo de eventos: pendente (CHECKLIST).
Motivo: rastreabilidade (combina com a auditoria) sem perder eventos em queda da aplicação.

**D-061 — CPF do usuário interno com o mesmo tratamento do paciente** · 2026-11-26
CPF do `Usuario` cifrado com AES-GCM + `cpf_hash` (HMAC-SHA256), reaproveitando o mesmo `AttributeConverter` e o mesmo cálculo de hash da D-052. O login busca o usuário pelo `cpf_hash` do CPF informado (normalizado).
Motivo: padrão único de proteção do CPF em todo o sistema.

**D-062 — Pacote Java e groupId `br.com.clinicaviene`** · 2026-11-26
Pacote renomeado de `com.github.ericjunq.Clinica_Viene` para `br.com.clinicaviene` (minúsculas, sem underscore); `groupId` `br.com.clinicaviene`, `artifactId` `clinica-viene`. Classe principal continua `ClinicaVieneApplication`. Fixtures do teste ArchUnit ficam em `fixtures.lombok` (fora do pacote da aplicação, para o Hibernate e o Modulith não as enxergarem).
Motivo: convenção Java; os módulos do Modulith são subpacotes, então renomear cedo é mais barato.

**D-063 — Spotless com palantir-java-format, `spotless:check` desligado por enquanto** · 2026-11-26
Formatador palantir-java-format. O `spotless:check` só será ligado no CI depois de rodar `./mvnw spotless:apply` numa máquina com Java e commitar `style: aplica formatação palantir` (no mesmo commit/push em que o check é ligado).
Motivo: ligar o check antes de formatar quebraria o CI; nesta máquina não há Java.

**D-064 — Sem pasta `docker/`: Dockerfiles em `backend/` e `frontend/`, compose na raiz** · 2026-11-26
A pasta `docker/` prevista no planejamento não foi criada (não há arquivos de configuração que precisem dela; o `nginx.conf` fica junto do frontend). Criar só se surgir configuração específica de infraestrutura.

**D-065 — Ruleset da `main` configurado pelo autor** · 2026-11-26
Tarefa manual do autor no GitHub: ruleset na `main` bloqueando **force push** e **exclusão**. Como o desenvolvimento é direto na `main` (D-058, confirmada pelo autor em 2026-11-26), o ruleset **não** exige PR nem checks antes do push (isso bloquearia o próprio push); o CI roda após cada push e falhas são corrigidas antes de seguir.

**D-048 — Primeiro acesso: inicializador cria o DEV; DEV cria o MASTER** · 2026-11-26 · (saiu de A CONFIRMAR)
Um inicializador na aplicação, ativo só com o banco **sem nenhum usuário**, cria o usuário DEV a partir de variáveis de ambiente (CPF, nome, e-mail, senha provisória) e registra em auditoria; com o banco populado, não faz nada. O DEV cria o MASTER pelo sistema. Senha provisória obriga troca de senha e cadastro de 2FA no primeiro login. Seeds de configuração (taxas, repasses, termos, anamnese) continuam A CONFIRMAR (ver D-048 em A confirmar). Recusada a migration de `INSERT` para usuários (poria dado real no repositório).

**D-066 — Política de senha** · 2026-11-26
Mínimo 12 caracteres, com pelo menos 1 letra maiúscula, 1 minúscula e 1 caractere especial. Validada no backend (e repetida no frontend só por usabilidade).

**D-067 — DEV independente do MASTER** · 2026-11-26 · *Criação de MASTER ajustada pela D-114: só o DEV cria*
O DEV é o autor do sistema. Criado apenas pelo inicializador (nenhum endpoint cria DEV). O MASTER não vê, não edita e não desativa DEV; o DEV não desativa MASTER (se necessário, o DEV faz manualmente no banco, registrando o motivo fora do sistema). DEV continua sem acesso a dados de pacientes (D-003).
Motivo: o desenvolvedor precisa de acesso técnico que não dependa da clínica, e a clínica de controle que não dependa do desenvolvedor.

**D-068 — Status do usuário: só ATIVO e INATIVO, com efeito imediato** · 2026-11-26
Sem status `BLOQUEADO` (bloqueio por tentativas é temporário, via rate limit). MASTER ativa/desativa qualquer usuário exceto DEV; DEV ativa/desativa ADMIN e PROFISSIONAL. Desativar revoga todas as sessões; o status é checado a cada requisição.
Motivo: simplicidade; inativo não pode acessar nem pelos 15 min restantes do JWT.

**D-069 — Clínica multiprofissional: área de atuação e registro profissional** · 2026-11-26
A dona planeja atender outras áreas (psicologia, medicina etc.). O `Usuario` PROFISSIONAL tem **área de atuação** (`ODONTOLOGIA`, `PSICOLOGIA`, `MEDICINA`, `NUTRICAO`, `FISIOTERAPIA`, `FONOAUDIOLOGIA`, `ENFERMAGEM`, `OUTRA`) e **registro profissional** (conselho — CRO, CRP, CRM, CRN, CREFITO, CRFa, COREN, OUTRO —, número e UF). Substitui o campo `cro`. Impactos nas fases seguintes em D-070.

**D-071 — Autenticação: JWT de acesso + token de renovação em cookie HttpOnly** · 2026-11-26
Login em 2 passos (senha → desafio de 5 min/5 tentativas → 2FA). JWT de acesso 15 min, só em memória no frontend, header `Authorization`; assinado com RSA (chave do ambiente, validado pelo OAuth2 Resource Server). Token de renovação opaco de 12 h em cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`, guardado como hash, rotacionado a cada uso; reuso revoga a cadeia.
Motivo: XSS não consegue roubar o token de longa duração; sem estado de sessão no servidor; CSRF neutralizado por `SameSite=Strict`, path restrito e resposta no corpo. Alternativa considerada: sessão no servidor com cookie (mais simples, revogação imediata) — não adotada para manter o desenho já documentado; a revogação imediata é obtida checando o status a cada requisição.

**D-072 — 2FA: TOTP + códigos de recuperação, com alternativa por e-mail** · 2026-11-26
TOTP (RFC 6238, implementado com `javax.crypto`) obrigatório no primeiro acesso, com 10 códigos de recuperação de uso único. O usuário também pode pedir um código de 6 dígitos por e-mail na tela do 2FA (sujeito à D-073). Observação registrada: e-mail é um segundo fator mais fraco que o app (quem invade o e-mail recebe o código); aceito pelo autor por praticidade.

**D-073 — Reenvio de e-mails e códigos com espera e limite** · 2026-11-26
Para todo envio de código/link (2FA por e-mail, recuperação de senha, convite de cadastro, códigos de assinatura): espera crescente entre envios (1, 2, 5, 10 min); máximo **5 envios** por destinatário e finalidade, depois só após **1 hora**; 5 tentativas erradas invalidam o código. Configurável no `application.yaml`, auditado, respostas genéricas.
Motivo: evitar abuso (spam, custo de envio, força bruta) sem travar o usuário legítimo.

**D-074 — Hash de senha com Argon2id** · 2026-11-26 · Adiciona a dependência BouncyCastle (`bcprov`), exigida pelo `Argon2PasswordEncoder` do Spring Security.

**D-075 — Termos LGPD (`TermoVersao`/`AceiteTermo`) movidos para a Fase 2** · 2026-11-26 · O aceite pertence ao paciente, que só existe na Fase 2.

**D-076 — `audit_log` append-only garantido por trigger no banco** · 2026-11-26
Função + trigger (`CREATE FUNCTION`/`CREATE TRIGGER`, compatível com a D-047) que rejeitam `UPDATE` e `DELETE`. Motivo: a garantia não depende só do código da aplicação.

**D-077 — Camadas dentro de cada módulo e nomes com sufixo do papel** · 2026-11-26 · **SUBSTITUÍDA por D-078** no mesmo dia (a parte dos nomes continua valendo)
Pedido do autor: organizar em `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `enums/`, `exceptions/`, `auth/` etc., com nomes claros (`UsuarioService`, `LoginService`, `UsuarioController`, `ProntuarioRepository`). Discutidas duas opções:
- (A) camadas no topo do projeto (um `service/` para tudo) — **recusada** (R-015);
- (B) camadas **dentro de cada módulo** do Spring Modulith — **aceita**.
Motivo: B mantém a D-002 e a verificação automática de limites entre módulos (`ModulosTest`); com A, qualquer service poderia ler, por exemplo, o repositório da anamnese sem passar pela auditoria — a regra "toda leitura de dado de saúde é auditada" passaria a depender só de disciplina. B também mantém cada assunto junto e as pastas pequenas. Módulos se comunicam por chamada de método no mesmo processo (não é microsserviço; sem HTTP entre módulos).
O que um módulo expõe aos outros fica marcado com `@NamedInterface` no `package-info.java` do subpacote. Classes da Fase 0/1 renomeadas (ex.: `ServicoUsuarios` → `UsuarioService`, `RepositorioUsuarios` → `UsuarioRepository`, `ControladorUsuarios` → `UsuarioController`, `EntradaAuditoria` → `AuditLog`, `TratadorDeErros` → `GlobalExceptionHandler`, `Cifrador` → `CifradorAesGcm`, `HashCpf` → `CpfHasher`).

**D-078 — Arquitetura em camadas na raiz da aplicação** · 2026-11-26 · Substitui D-002 e D-077
Decisão do autor, depois de discutir as opções (ver D-077/R-015): pastas `controller/`, `service/`, `repository/`, `entity/`, `dto/`, `enums/` (não `enum`: palavra reservada do Java), `exceptions/`, `auth/`, `config/`, `util/`, `validation/` diretamente em `br.com.clinicaviene`, com cada arquivo na pasta da sua camada e nomes com o papel no sufixo (`UsuarioService`, `UsuarioController`, `UsuarioRepository`…).
Consequências registradas:
- O teste `ModulosTest` (verificação de limites entre módulos do Spring Modulith) foi removido; o Spring Modulith continua no projeto apenas para o registro de eventos (D-059).
- A regra "dado de saúde só é acessado pelo service que audita" passa a ser convenção (CLAUDE.md), não verificação automática. Pode ser reforçada depois com regras ArchUnit específicas (ex.: só `ProntuarioService` usa `ProntuarioRepository`) — a avaliar quando surgir o primeiro dado de saúde (Fase 2).
Motivo: preferência do autor por uma estrutura mais conhecida e direta de navegar, também como material de estudo.

**D-079 — Detalhes do login em 2 passos** · 2026-11-26
- **Rate limit** (Bucket4j, em memória): 20 tentativas de login por IP e 5 senhas erradas por CPF a cada 15 min (configurável). Bloqueio → HTTP 429 com `Retry-After` e auditoria `LOGIN_BLOQUEADO_TENTATIVAS`. O limite por CPF conta só falhas e vale de qualquer IP.
- **Resposta genérica** para CPF inexistente, senha errada ou usuário inativo ("CPF ou senha inválidos."), com o hash Argon2 verificado mesmo sem usuário (mesmo tempo de resposta).
- **Desafio**: token opaco de uso único, 5 min, 5 códigos errados (configurável).
- **TOTP**: janela de ±1 passo (30 s) para tolerar relógio do celular; **anti-replay** — cada código vale uma vez (último passo aceito guardado em `totp_uso`).
- **Códigos de recuperação**: 10, formato `XXXX-XXXX-XXXX-XXXX` sem caracteres ambíguos (~79 bits), guardados como SHA-256, uso único; mostrados uma única vez, ao confirmar o cadastro do 2FA. Digitação tolerante (hífen, espaço, minúsculas).
- **QR code** gerado no backend (ZXing) e devolvido como `data:image/png;base64` — o segredo não passa por serviço externo de QR.
- Cookie de renovação: `cv_renovacao`.
Motivo: segurança contra força bruta e enumeração de CPFs sem travar o usuário legítimo.

**D-080 — Códigos por e-mail (2FA e recuperação de senha)** · 2026-11-26
- Um serviço único (`EnvioCodigoService`) aplica a D-073 a toda finalidade (`DOIS_FATORES_EMAIL`, `RECUPERACAO_SENHA`), com limites independentes por finalidade. Código de 6 dígitos, hash SHA-256 no banco, 10 min de validade, uso único; envio novo invalida o anterior.
- 2FA por e-mail só depois do app cadastrado (primeiro acesso exige o app — D-072).
- Recuperação de senha por **código** (não link): o usuário informa CPF, recebe o código no e-mail cadastrado e define a senha nova. A solicitação responde sempre igual (não revela se o CPF existe); em espera de reenvio, ignora em silêncio em vez de responder 429. Redefinir derruba todas as sessões; o 2FA continua exigido no próximo login (a recuperação de senha não contorna o segundo fator).
- E-mails sem dado clínico nem pessoal além do necessário (sem CPF/nome); falha de envio vai para o log sem destinatário nem conteúdo.
- Testes com servidor SMTP de teste (GreenMail).

**D-081 — Frontend da Fase 1 (telas de acesso e usuários)** · 2026-11-26
- Estrutura: `core/` (`models`, `services`, `interceptors`, `guards`, `validators`), `layout/` (`ShellComponent`), `pages/` (uma pasta por tela: `login`, `dois-fatores`, `trocar-senha`, `recuperar-senha`, `inicio`, `usuarios`). Nomes claros (`AuthService`, `UsuarioService`, `LoginPage`…), em linha com a D-078.
- Token de acesso **só em memória** no `AuthService` (nunca `localStorage`); ao abrir/recarregar a página, a sessão é restaurada chamando `/auth/renovar` (cookie HttpOnly). O `authInterceptor` põe o token nas chamadas e, com 401, renova uma vez e repete; renovações simultâneas são compartilhadas e o 409 (outra aba renovou) é tentado de novo.
- Guards só escondem telas (a regra de verdade está no backend): sessão, troca de senha pendente → `/trocar-senha`, perfil (`Usuários` só para DEV/MASTER).
- Componentes: inicialmente PrimeNG, trocado por Angular Material (D-084); telas carregadas sob demanda (lazy loading); orçamento padrão do Angular (500 kB / 1 MB).
- Regra de senha repetida no frontend só por usabilidade.
- **E2E (Playwright) no CI**: job `e2e` sobe o ambiente completo (`docker compose --profile app`) com `.env` descartável (chaves geradas na hora, DEV inicial fictício) e percorre o primeiro acesso no navegador, calculando o código TOTP no teste.

**D-082 — Identidade visual Viene no frontend** · 2026-11-26 · *Monograma e nome da marca ajustados pela D-134 (logo oficial)*
Seguindo as peças enviadas pelo autor (Viene Odontologia & Saúde): fundo creme (`#F6E9E0`) com formas pêssego e linhas brancas finas; caramelo do monograma (`#C69A72`); marrom nos textos (`#6B4A2E`); ação (botões) em caramelo escuro `#8C6240` (contraste AA com texto branco); títulos em serifa clássica (**Cormorant Garamond**) e texto em **Montserrat** — ambas OFL, **hospedadas no próprio sistema** (pacotes `@fontsource`), sem Google Fonts (o navegador não envia o IP do usuário a terceiros — LGPD). Divisor com ✦ e marca "VIENE / ODONTOLOGIA & SAÚDE". O monograma é um SVG que reproduz o logo; substituir pelo arquivo oficial quando houver (ver DUVIDAS).

**D-084 — Angular Material no lugar do PrimeNG** · 2026-11-26 · Substitui a parte de PrimeNG da D-043
Ao renderizar as telas apareceu o aviso "Invalid PrimeUI License": o PrimeNG compatível com Angular 22 (e desde a v18) está sob a **PrimeUI License**, comercial — a licença Community gratuita exige chave, renovação anual e limites (menos de US$ 1 mi/ano, menos de 10 funcionários, menos de 5 devs). Decisão do autor: trocar para **Angular Material 22** (MIT, Google), sem chave nem renovação e sem risco de mudar de faixa se a clínica crescer. Ícones: `material-symbols` (Apache-2.0), hospedado localmente. A identidade visual da D-082 foi mantida (tema M3 com os tons da Viene). Efeito colateral: pacote inicial caiu de ~660 kB para ~327 kB.
Agenda: ver D-085 (calendário próprio no lugar do FullCalendar).

**D-085 — Agenda com calendário próprio (sem FullCalendar)** · 2026-11-27 · Substitui a parte de FullCalendar da D-043
O FullCalendar tem núcleo gratuito (MIT), mas as visões por recurso — agenda do dia com uma coluna por consultório ou por profissional, e a linha do tempo — são da versão Premium (licença comercial por desenvolvedor). Decisão do autor: construir o calendário da agenda no próprio frontend.
- Grade de horários com posicionamento por CSS (início → distância do topo, duração → altura); colunas configuráveis (dias, consultórios ou profissionais); sobreposições dividem a largura; arrastar para remarcar com o Angular CDK Drag & Drop (MIT, já no projeto).
- Regras da clínica desenhadas no próprio calendário: horários fora da disponibilidade esmaecidos, exceções (folgas/feriados), bloqueios hachurados, cor por status do agendamento, check-in direto no bloco.
- Ordem de construção (Fase 3): (1) visão do dia por consultório/profissional; (2) semana de um profissional; (3) lista do dia para o check-in; (4) arrastar para remarcar (com confirmação e motivo); (5) mês só se fizer falta.
Motivo: nenhuma licença (nem se a clínica crescer), encaixe exato nas regras de agenda e no visual da Viene, pacote mais leve. Custo: mais trabalho de construção e testes (posições, sobreposição, E2E de agendamento), e a manutenção é nossa.

**D-086 — Edição de usuário e mudança de perfil** · 2026-11-27
- **Editar dados** (`PUT /api/v1/usuarios/{id}`): nome, e-mail, telefone e registro profissional. Pode quem pode alterar o status do usuário (MASTER: todos menos DEV; DEV: ADMIN e PROFISSIONAL) e o próprio gestor nos próprios dados. E-mail e registro continuam únicos. Auditoria `USUARIO_ALTERADO`.
- **CPF não se edita**: identifica a pessoa e é a base do login (`cpf_hash`). CPF errado → inativar e cadastrar de novo.
- **Mudar perfil** (`PATCH /api/v1/usuarios/{id}/perfil`): nunca para DEV nem de DEV; ninguém muda o próprio perfil; o ator precisa poder gerenciar o usuário **e** poder criar o perfil novo; para PROFISSIONAL o registro é obrigatório, saindo de PROFISSIONAL o registro é apagado. As sessões do usuário caem (ele entra de novo). Auditoria `USUARIO_PERFIL_ALTERADO`.
- **Correção de segurança encontrada no caminho**: o perfil usado nas regras vinha do claim do JWT (válido por até 15 min) — um MASTER rebaixado continuaria agindo como MASTER até o token expirar. Agora o perfil vem do banco a cada requisição (autoridade `ROLE_<perfil>` montada pelo `UsuarioJwtConverter`); o claim do token é só informativo.
Regras propostas pelo Claude com base nas já existentes; o autor pode ajustar.

**D-087 — Itens finais da Fase 1 (infra)** · 2026-11-27
- Cobertura mínima verificada no build (JaCoCo, unitários + integração): **85% das linhas no total** e **80% em `service` e `auth`** (meta da Fase 1). Cobertura medida antes de ligar: 90,9% no total, 95,5% em `service`, 93,1% em `auth`.
- Rate limit: baldes ociosos (já recarregados) removidos a cada 15 min (`@Scheduled`); o Bucket4j usa o `Clock` da aplicação (testável).
- Imagem do backend: estágio de build com a imagem oficial `maven:3.10.2-eclipse-temurin-25-alpine` (antes o `mvnw` baixava o Maven a cada build e falhou uma vez com 429 do repositório central).

**D-088 — Anamnese: preenchida só pelo paciente e lida só pelos profissionais do atendimento** · 2026-11-27 · *Reconfirmada pela D-139 (MASTER sem acesso, nem por emergência)*
- O paciente preenche a anamnese **diretamente no sistema** (no próprio celular ou num aparelho da clínica — D-091), cifrada no banco (D-052/§11), com controle de acesso por função.
- **Leitura exclusiva dos profissionais de saúde envolvidos no atendimento** (vínculo profissional↔paciente — Fase 4). **ADMIN, MASTER e DEV nunca leem** o conteúdo da anamnese — nem por acesso de emergência, que fica restrito a profissionais (ajusta a D-007). A dona da clínica não atende como profissional (confirmado pelo autor).
- **A recepção nunca preenche a anamnese** pelo paciente. Se o paciente precisar de ajuda (não lê, sem celular), um acompanhante preenche com ele, no aparelho dele ou da clínica, e isso é registrado.
- Toda leitura e gravação registrada no `audit_log` (imutável). Até a Fase 4 (vínculo), ninguém dentro da clínica lê a anamnese pelo sistema; o paciente recebe o PDF assinado.

**D-089 — Modelos de anamnese e termos configuráveis, com exemplo completo** · 2026-11-27 · Resolve a parte "anamnese e termos" da D-048
O MASTER cria e publica versões dos modelos de anamnese (por área de atuação) e dos termos pela tela de configuração; versão publicada não muda. O sistema traz um **exemplo completo** de ficha odontológica e de termos, marcado como rascunho para revisão da dentista e do advogado antes de publicar. Nenhum conteúdo real é carregado por migration.

**D-090 — Plataforma de assinatura: ZapSign** · 2026-11-27 · Resolve a D-016
Escolhida pelo custo (o autor conhece a D4Sign; ZapSign é equivalente e mais barata). Requisito do autor: assinatura **no próprio documento**, desenhada (tablet, celular, mouse) ou **digitada**, dentro do sistema. Implementação: interface `ProvedorAssinatura` com o adaptador **ZapSign** (assinatura embutida no sistema) quando houver conta/sandbox; até lá, e nos testes, um **provedor interno** (desenho com `signature_pad` ou nome digitado + código de confirmação + trilha de evidências: IP, aparelho, data/hora, hash do PDF). Na Fase 2 o paciente assina a **ficha** (cadastro + anamnese + termos); assinatura de procedimento (paciente + profissional) é da Fase 6.

**D-091 — Fluxo de cadastro: pré-cadastro na recepção + paciente completa e assina uma vez** · 2026-11-27
- A recepção faz o **pré-cadastro** (nome, CPF, nascimento, e-mail, telefone) e gera o convite.
- O paciente abre o convite com esses dados já preenchidos, **confere/corrige**, completa o resto (endereço, responsável se menor), responde a anamnese, aceita os termos e faz **uma única assinatura** do documento completo — atestando inclusive os dados digitados pela recepção.
- **Onde preencheu** muda a prova de identidade e fica registrado: no **próprio celular** (link/QR) → código no e-mail do paciente, origem `PACIENTE_LINK`; num **aparelho da clínica** (tablet ou PC da recepção virado para o paciente), aberto só a partir da tela logada da recepção ("abrir para o paciente neste aparelho") → a recepcionista confere o documento com foto e registra quem conferiu, origem `PACIENTE_QUIOSQUE`. Substitui o preenchimento pela recepção (origem `RECEPCAO` deixa de existir para a anamnese).

**D-092 — Alterações cadastrais** · 2026-11-27 · *Validade da ficha ajustada pela D-118: 12 meses a partir da assinatura, prazo menor à escolha do paciente*
- **Nova anamnese** → sempre nova ficha assinada (as anteriores permanecem).
- **Endereço, telefone e e-mail** podem ser alterados pela recepção, sem nova assinatura, gerando **versão auditada** (quem, quando, o que mudou); a próxima ficha assinada já sai com os dados novos.
- **Nome, CPF e data de nascimento** não são editáveis: correção só por nova ficha conferida e assinada pelo paciente.
- Validade da anamnese: 12 meses, configurável (resolve a D-039).

**D-093 — Consentimentos opcionais** · 2026-11-27
Separados da ciência da política de privacidade (obrigatória, base legal de saúde/obrigação legal — o paciente não "desliga" o prontuário). Opcionais, **desmarcados por padrão** e revogáveis a qualquer momento: lembretes de consulta por WhatsApp/SMS; promoções e novidades (campanhas só para quem marcou); uso de fotos de antes/depois em divulgação; pesquisas de satisfação. Cada marcação/revogação registrada (versão do texto, data/hora, IP, aparelho); o sistema impede usar o dado para um fim sem consentimento ativo. Não consentir não impede o atendimento.

**D-094 — Entrega do PDF ao paciente: link + CPF** · 2026-11-27
E-mail só com o link (uso limitado, expira em alguns dias); a página pede o **CPF completo** do paciente (para menor sem CPF, o do responsável) antes de liberar o download. O "segredo" não vai no mesmo e-mail que o link. PDF nunca anexado (D-026).

**D-095 — Ids UUID v7** · 2026-11-27
Ids continuam UUID (não enumeráveis em URLs, gerados no construtor, sem colisão entre sistemas), agora na versão **7** (ordenados pelo tempo: inserção eficiente no índice, como uma sequence). Gerador único `IdUtils.novoId()`. Tabelas existentes não mudam (a coluna continua `UUID`). Exceção mantida: `audit_log` com identity (interno, só inclusão).

**D-096 — Termos, consentimentos e modelos de anamnese: como funcionam** · 2026-11-27
- **Rascunho → publicado**: termos e modelos de anamnese nascem como rascunho editável; publicados ficam imutáveis (o banco rejeita `UPDATE`/`DELETE` de linha publicada). Para mudar, cria-se nova versão (no modelo, "duplicar"). A vigente é a publicada mais recente de cada tipo/área.
- **Decisões do paciente** (`aceite_termo`, somente inclusão): ao concluir o cadastro, cada termo vigente recebe `ACEITO` (marcado) ou `RECUSADO` (oferecido desmarcado — prova de que não houve consentimento). Revogação = novo registro `REVOGADO`. O estado atual é a decisão mais recente. A **política de privacidade não se revoga** (é ciência; atendimento e prontuário seguem base legal de saúde/obrigação legal).
- Antes de qualquer uso opcional (lembretes, promoções, imagem, pesquisa), o sistema consulta `temConsentimentoAtivo`.
- **Alerta clínico**: Sim nas perguntas Sim/Não; nas de escolha, **a primeira opção é a resposta "normal"** e as demais acionam o alerta; nas demais, qualquer resposta.
- **Exemplos** (D-089) ficam em `backend/src/main/resources/exemplos/` e viram rascunhos por ação do MASTER (`POST /api/v1/termos/exemplos`, `POST /api/v1/modelos-anamnese/exemplos/odontologia`) — sem migration de `INSERT`. Ficha odontológica de exemplo: 46 perguntas, 19 de alerta clínico (alergias, anticoagulantes, bisfosfonatos, cardiopatias, coagulação, gravidez etc.). Termos de exemplo com campos `[ENTRE COLCHETES]` e aviso de revisão jurídica.
- Só o MASTER configura termos e modelos; ele cuida das perguntas, mas nunca vê respostas (D-088).

**D-097 — Cache de dependências na montagem das imagens (CI)** · 2026-11-27
O job Docker falhou de forma intermitente com **429 (Too Many Requests)** do Maven Central: cada execução montava a imagem do backend do zero e baixava todas as dependências. Correção: o Dockerfile do backend baixa as dependências numa **camada própria** (`mvn dependency:go-offline`, refeita só quando o `pom.xml` muda) e os jobs `docker` e `e2e` montam as imagens com `docker/build-push-action` e **cache do GitHub Actions** (`type=gha`); o E2E reaproveita as imagens (`docker compose up --no-build`, imagens `clinica-viene-backend:local`/`clinica-viene-frontend:local`). Complementa a D-087 (imagem oficial do Maven).

**D-098 — Convite de cadastro: regras** · 2026-11-27 · Detalha a D-091
- Dois modos: **LINK** (celular do paciente; vale **72 h**; mostrado como link/QR e, se pedido, enviado por e-mail) e **QUIOSQUE** (aparelho da clínica; vale **2 h**; só é criado com a recepcionista confirmando que conferiu o documento com foto — fica gravado quem conferiu; nunca vai por e-mail).
- **Um convite ativo por paciente**: gerar outro cancela o anterior. A recepção também pode cancelar.
- O token (≥ 256 bits) aparece **só na resposta da criação** (link + QR code); no banco fica o hash SHA-256. Link inválido, expirado, cancelado ou usado dá sempre a mesma resposta.
- E-mail vai para o e-mail do paciente ou, se ele não tiver (menor), para o do responsável; não leva dado de saúde; a resposta mostra o e-mail mascarado. Reenvios seguem a D-073 por paciente (espera 1/2/5/10 min, 5 envios, depois 1 h); gerar só o QR, sem e-mail, não tem espera.
- Só ADMIN e MASTER geram, listam e cancelam convites; tudo auditado (`CONVITE_CRIADO`, `CONVITE_ENVIADO_EMAIL`, `CONVITE_CANCELADO`). Validades e endereço público (`APP_URL_PUBLICA`) configuráveis.

**D-099 — README profissional mantido junto com o código** · 2026-11-27
`README.md` na raiz no padrão de projetos profissionais (badges, sumário, sobre, funcionalidades com situação, tecnologias, arquitetura, pré-requisitos, clonar, `.env` com geração das chaves, rodar em containers ou em modo dev, primeiro acesso, portas, testes, estrutura, segurança/LGPD, documentação, contribuição, roadmap, licença). O `frontend/README.md` gerado pelo Angular CLI foi trocado por um específico. O README é atualizado a cada implementação que mude como rodar/testar, variáveis, portas ou a situação dos módulos (regra no `CLAUDE.md`). Licença declarada como **proprietária, todos os direitos reservados** (o repositório não concede licença de uso).

**D-100 — Fluxo público do cadastro: identidade, sessão de preenchimento e revisão** · 2026-11-27 · Detalha a D-091
- **Identidade**: no modo LINK o paciente só entra com o **código de 6 dígitos** enviado ao e-mail do convite (do paciente ou, se menor sem e-mail, do responsável) — 10 min, 5 tentativas, esperas da D-073. Por isso **convite LINK exige e-mail cadastrado**; sem e-mail, só quiosque. No QUIOSQUE a sessão abre direto (o documento foi conferido ao gerar o convite).
- **Sessão de preenchimento** (`sessao_cadastro`): token próprio, válido por **2 h** (configurável), ligado ao convite; perde a validade se o convite for usado ou cancelado. Só hashes do código e do token no banco.
- **Tokens fora das URLs**: na API, convite no cabeçalho `X-Convite-Cadastro` e sessão em `X-Sessao-Cadastro`; o link para o paciente é **`/cadastro#<token>`** — o que vem depois do `#` não é enviado ao servidor (não aparece em log do Nginx nem em `Referer`), e a tela apaga o token da barra de endereço ao abrir. Rotas públicas com limite por IP, separado do login.
- **Frontend**: tela `/cadastro` (pública) com confirmação do código ou botão "Começar" (quiosque) e passo a passo: seus dados → ficha de saúde → privacidade (consentimentos opcionais desmarcados) → conferir. Tokens e respostas só em memória (o aparelho pode ser o quiosque da clínica); recarregar a página exige abrir o link de novo. O interceptor não manda o token da equipe nas rotas `/api/v1/publico/`.
- **Formulário**: pré-cadastro para conferir, modelo de anamnese vigente da área do convite (D-101) e termos vigentes. Leitura auditada sem usuário ("pelo próprio paciente").
- **Revisão**: confere a ficha inteira — dados (endereço completo exigido; CPF válido e não usado por outro paciente; adulto sem CPF só se já aprovado pelo MASTER; menor com responsável), respostas contra o modelo vigente e **uma decisão para cada termo vigente** com a política aceita. Se a clínica publicar nova versão durante o preenchimento, pede para recarregar.
- **Nada da ficha é gravado antes da assinatura** (2F): as respostas da anamnese só chegam ao banco junto com a ficha assinada e cifrada — menos dado de saúde guardado sem necessidade.
- Acompanhante (quem ajudou a preencher) é campo opcional da ficha (D-088).

**D-101 — Área da ficha de saúde no convite; coluna incluída no CREATE da V14** · 2026-11-27 · Resolve a Q-013
- A recepção escolhe a **área** (odontologia, psicologia…) ao gerar o convite; o paciente responde o modelo de anamnese vigente **daquela área**. Sem escolha, vale a área padrão (`clinicaviene.convite.area-padrao`, ODONTOLOGIA). Área sem modelo publicado: o paciente vê o aviso para falar com a recepção.
- **Aprovado pelo autor**: como nenhum banco tem dado real (só testes; o CI cria banco novo a cada execução), a coluna `area_atuacao` entrou **editando o `CREATE TABLE` da V14**, em vez de um `ALTER`. Efeito colateral: banco local que já rodou a V14 acusa checksum diferente no Flyway — recriar com `docker compose down -v`. A aprovação vale para este caso; a regra geral da D-047 continua (mudanças de schema só com aprovação).

**D-102 — Assinatura da ficha, PDF, storage e entrega** · 2026-11-27 · Detalha D-088, D-090, D-094
- **Provedor interno** atrás de `ProvedorAssinatura`: assinatura **desenhada** (PNG conferido: formato, tamanho, não pode estar em branco) ou **nome digitado** (tem de ser o nome completo de quem assina, sem diferença de acento/maiúsculas). Quem assina: o paciente, ou o responsável legal se menor. Obrigatória a declaração "as informações são verdadeiras". A confirmação de identidade é a do início da sessão (código no e-mail ou documento conferido no quiosque — D-100); não se pede um segundo código para assinar.
- **Ao assinar**, numa única transação: confere a ficha de novo, grava os dados conferidos (inclusive correção de nome/CPF/nascimento — D-092) com versão de origem `PACIENTE_LINK`/`PACIENTE_QUIOSQUE`, registra as decisões sobre os termos, gera o PDF, guarda e grava `Documento` + `Assinatura` + `FichaAnamnese` e encerra o convite.
- **PDF** (Thymeleaf → openhtmltopdf): dados, responsável, ficha de saúde, termos com o texto da versão aceita, declaração, assinatura e **trilha de evidências** (como a identidade foi confirmada, data/hora, IP, aparelho, id do documento, hash SHA-256 do conteúdo assinado). O **SHA-256 do PDF** fica no banco e é conferido a cada download.
- **Storage**: S3 compatível com endpoint configurável; o PDF sai do servidor **já cifrado** (AES-256-GCM, mesma chave versionada dos campos) — o provedor de storage nunca vê o conteúdo. SeaweedFS em dev e em contêiner nos testes; bucket criado sob demanda só em dev/teste.
- **Imutável no banco**: `documento`, `assinatura` e `ficha_anamnese` com trigger que rejeita UPDATE/DELETE. Respostas, alertas, acompanhante e evidências cifrados.
- **Entrega (D-094)**: e-mail com link `/documento#<token>` para o paciente (ou o responsável, quando ele assinou), sem dado de saúde; vale **7 dias**, até **5 downloads**, **5 CPFs errados** bloqueiam o link. A página pede o CPF do paciente (ou do responsável, se o paciente não tiver CPF). Sem e-mail (quiosque), a recepção entrega o PDF depois (2G).
- **Frontend**: depois de "Conferir ficha", a tela de assinatura oferece **Desenhar** (quadro próprio em canvas — dedo, caneta ou mouse; sem biblioteca externa) ou **Digitar o nome**, com a declaração obrigatória; ao concluir, a tela esquece tokens e respostas e, no quiosque, pede para devolver o aparelho. Página pública `/documento#<token>` pede o CPF e baixa o PDF.

**D-103 — Adaptador ZapSign: estrutura pronta, envio desligado** · 2026-11-27 · Detalha a D-090
- O autor criou conta na ZapSign, mas o plano gratuito tem **3 documentos/mês**: o teste com documento real fica para quando o projeto estiver avançado. Por ora, só a estrutura, **sem nenhum envio**.
- `ZapSignClient` (`criarDocumento` com o PDF em base64 e `detalharDocumento`) + `ZapSignProperties` (`clinicaviene.zapsign.*`, variáveis `ZAPSIGN_*`). Com `habilitado=false` (padrão) toda chamada é recusada **antes** de sair da aplicação; os testes usam um servidor HTTP local que imita a API.
- Conferido na documentação da ZapSign: **1 PDF de até 10 MB** por documento (o cliente recusa acima disso antes de enviar), PDF em base64 sem o prefixo `data:`, autenticação `Bearer`. Signatário com `auth_mode=assinaturaTela`, nome travado (`lock_name`) e **sem e-mail/WhatsApp automático** da ZapSign — o sistema mostra o `sign_url`. `original_file`/`signed_file` são links temporários (60 min): o PDF assinado será baixado e guardado no storage próprio, nunca o link.
- Existe **sandbox** (`https://sandbox.api.zapsign.com.br/api/v1`, conta própria em sandbox.app.zapsign.com.br) sem validade jurídica e que não consome a cota — é o padrão da `url-api`. Produção (`api.zapsign.com.br`) exige plano com API.
- Ainda **não está ligado ao fluxo da ficha** (que segue com o provedor interno): ligar exige definir o momento do envio, a tela embutida do `sign_url` e o webhook de documento assinado — fica para quando houver o teste real.

**D-104 — Telas internas da Fase 2 (2G)** · 2026-11-27 · Detalha D-088, D-091, D-094, D-098
- **Pacientes** (ADMIN e MASTER): busca por nome, CPF ou nascimento; pré-cadastro (menor exige responsável; adulto sem CPF só o MASTER, com justificativa; alerta de duplicidade pede confirmação); ficha com abas **Cadastro** (edição só de contato/endereço — D-092), **Convite**, **Documentos**, **Privacidade** (revogar consentimento a pedido do paciente; a recepção nunca marca consentimento por ele) e **Histórico**.
- **Convite**: escolha da área da ficha (D-101); **link** (só com e-mail cadastrado, opção de enviar por e-mail) ou **quiosque** (exige marcar "Conferi o documento com foto"). O QR e o link aparecem só na criação. "Abrir neste aparelho" **encerra a sessão da recepção** antes de abrir o cadastro, para o paciente não ficar com acesso às telas internas.
- **Entrega do PDF sem e-mail** (pendência da D-102): a recepção **não abre o PDF** (tem dado de saúde — D-088). Ela gera um **novo link de download** e mostra o **QR na tela** para o paciente ler no próprio celular (ou envia ao e-mail, se houver). Mesmas regras da D-094 (7 dias, 5 downloads, CPF). Endpoints: `GET /api/v1/pacientes/{id}/documentos` (só metadados) e `POST …/documentos/{documentoId}/entregas`; auditoria `DOCUMENTO_LINK_GERADO`.
- **Configurações** (só MASTER): termos por tipo (carregar exemplos, editar rascunho em Markdown, publicar com confirmação, nova versão a partir da vigente) e **fichas de saúde** por área com **editor de perguntas** (seção, texto, tipo, opções, obrigatória, alerta, "qual?" obrigatório, ajuda; subir/descer/remover). Código da pergunta gerado do texto (sem acento, único); "nova versão" duplica um modelo publicado.
- **E2E**: projetos do Playwright `primeiro-acesso` (DEV cria também uma MASTER fictícia) → `fluxos` (MASTER publica política e ficha, pré-cadastra, abre o quiosque; o paciente assina num navegador separado; a recepção gera o QR e o paciente baixa o PDF com o CPF). Sem nova tentativa automática no projeto `fluxos` (a senha provisória já terá sido trocada).

**D-105 — Regras de camadas verificadas por ArchUnit** · 2026-11-27 · Detalha a D-078
Teste `CamadasArchTest` (roda no CI e falha o build se a regra for quebrada): (1) só o `FichaAnamneseService` depende do `FichaAnamneseRepository` — dado de saúde passa sempre pelo service que confere a permissão e grava a auditoria (D-088); (2) classes de `controller` não dependem de `repository` (controller só converte e delega). Fixtures em `src/test/java/fixtures/arquitetura` provam que as regras pegam as violações. Cada novo repository de dado de saúde (prontuário, procedimentos — Fase 4) ganha a regra equivalente; a orientação está no `CLAUDE.md`.

**D-106 — Agenda: horários dos profissionais, grade e itens do agendamento** · 2026-11-27 · Detalha D-022 · *Ausências ajustadas pela D-113: a recepção não cadastra mais ausência direto — faz pedido de bloqueio, que o profissional aprova*
- **Grade de 15 min** (horários começam de 15 em 15 min) e **consulta padrão de 30 min**, que a recepção ajusta em cada agendamento — configuráveis (`clinicaviene.agenda.*`). Horários fixos e extras precisam respeitar a grade.
- **Horários do profissional**, cadastrados pela recepção (ADMIN) ou pelo MASTER com o que o profissional passar:
  - **Fixos semanais** por consultório (ex.: toda segunda 10h–15h), em hora local da clínica, com vigência. Encerrar = definir o último dia (o histórico fica); um horário que ainda nem começou a valer é removido.
  - **Horários extras**: as brechas fora da rotina (ex.: quinta 8h–11h), sempre num consultório.
  - **Ausências**: folga, férias, feriado — num consultório ou em todos.
  - Disponibilidade = fixos + extras − ausências. Um profissional não pode ter dois horários fixos sobrepostos no mesmo dia da semana (nem em salas diferentes), nem dois extras sobrepostos.
- **Fora da disponibilidade não se marca consulta** (decisão do autor): para encaixar, cadastra-se antes um horário extra.
- **Itens do agendamento**: um agendamento pode ter **vários itens**, cada um com **categoria + descrição própria** (ex.: "Ortodontia — manutenção" + "Clínica geral — limpeza"); cada item vira um procedimento separado no prontuário e no financeiro. **Categorias por área**, com **código estável** (o financeiro liga preço e repasse ao código) e nome editável; o MASTER configura, com exemplo de odontologia (as categorias da §8.6) carregado por ação, sem migration de `INSERT`.
- **Paciente só com pré-cadastro pode ser agendado**, com aviso de "ficha pendente" na agenda e no check-in.
- Permissões: consultórios e categorias — MASTER; horários e agendamentos — ADMIN e MASTER; o profissional vê a própria agenda e os próprios horários; DEV não acessa a agenda.
- **Situação do agendamento**: `AGENDADO → CONFIRMADO → PACIENTE_CHEGOU → EM_ATENDIMENTO → CONCLUIDO` (check-in direto de AGENDADO também vale), ou `FALTOU` / `CANCELADO` (com motivo). Início e fim do atendimento: o próprio profissional ou a recepção. **Remarcar** = cancelar com "Remarcado: motivo" + novo agendamento ligado ao anterior, com os mesmos itens (pode trocar profissional/consultório/duração). Itens e observação podem mudar enquanto a consulta estiver agendada/confirmada.
- **Conflitos**: conferidos no service (mensagem clara: profissional ou consultório) e garantidos no banco por `EXCLUDE USING gist` (D-021) — duas recepcionistas no mesmo horário: só uma grava (teste de concorrência). Não se marca no passado.
- **Mudança de horários com consultas marcadas**: encerrar horário fixo, cadastrar ausência ou cancelar horário extra é recusado se alguma consulta futura em aberto ficaria fora dos horários — a recepção remarca ou cancela antes.
- Consultar a agenda é registrado na auditoria (`AGENDA_CONSULTADA`), assim como criar, alterar, mudar situação, cancelar e remarcar.

**D-107 — Telas da agenda** · 2026-11-27 · Detalha D-085, D-106
- **Agenda do dia** (`/agenda`, ADMIN, MASTER e PROFISSIONAL): colunas por **consultório** ou por **profissional** (o profissional vê só a própria coluna); áreas fora dos horários de atendimento esmaecidas (hachura); consultas posicionadas pela hora, cor por situação, ícone de **ficha pendente**; cancelados ocultos (opção para mostrar); sobreposições dividem a largura.
- **Marcar**: clique num horário livre (encaixado na grade de 15 min) abre o diálogo com paciente (busca), profissional (já escolhido se só um atende ali), consultório, dia, hora, duração e **vários procedimentos** (categoria da área do profissional + descrição). Clique fora dos horários avisa para cadastrar um horário extra.
- **Detalhes da consulta**: ações conforme situação e perfil — confirmar, paciente chegou (check-in), faltou, iniciar/concluir atendimento (recepção ou o próprio profissional), cancelar com motivo, remarcar (dia, hora, duração, motivo); ficha pendente leva ao paciente.
- **Horários dos profissionais** (`/agenda/horarios`, ADMIN e MASTER) e **Configurações → Consultórios / Categorias de procedimento** (MASTER).
- **Hora da clínica**: o calendário mostra sempre America/Bahia, qualquer que seja o fuso do computador. A Bahia não tem horário de verão desde 2012, então o frontend usa UTC−3 fixo (se isso mudar, ajustar `calendario.ts`).
- Ainda faltam (próximas etapas): aviso em tempo real ao profissional (WebSocket), semana de um profissional, lista do dia para o check-in e arrastar para remarcar.

**D-108 — Avisos em tempo real (STOMP sobre WebSocket) e lista do dia** · 2026-11-27 · Detalha D-023
- **STOMP sobre WebSocket** no próprio Spring (broker simples em memória), endpoint `/api/v1/ws` — mesmo caminho da API, para o nginx encaminhar (com `Upgrade`). Cliente no frontend: `@stomp/stompjs` (Apache-2.0), reconecta sozinho e usa o token atual a cada reconexão.
- **Autenticação no CONNECT** do STOMP com o mesmo token de acesso e as mesmas regras da API (usuário ativo, sessão completa). Só se assina `/user/queue/avisos` (os próprios avisos) e, quem usa a agenda (ADMIN, MASTER, PROFISSIONAL), `/topic/agenda`. O cliente não envia mensagens.
- **Aviso de chegada**: no check-in, só o profissional da consulta recebe "Paciente chegou: nome — consultório (horário)", com som e destaque até clicar em "Ciente". Sem dado clínico.
- **Agenda alterada**: qualquer mudança publica só a **data** do dia afetado; as telas abertas nesse dia recarregam.
- Avisos saem **depois do commit** (nada é avisado se a gravação falhar). Os eventos do Spring Modulith ficam guardados/arquivados (D-059), por isso levam **só ids e datas** — o nome do paciente é lido na hora de enviar.
- Quem não está conectado não recebe o aviso (a agenda mostra a situação ao abrir). Limitação conhecida: a conexão aberta não é derrubada na hora se o usuário for desativado (o token só é conferido ao conectar/reconectar) — aceito por enquanto: o canal só leva avisos de agenda.
- **Lista do dia** na agenda: consultas em ordem de horário com check-in em um clique ("Chegou"); o profissional vê a própria lista.
- Pendente: registrar no sistema a confirmação de leitura do aviso.

**D-109 — Semana de um profissional na agenda** · 2026-11-27 · Detalha D-085, D-107
- Nova visão **Semana** na tela da agenda: **um profissional**, **7 colunas (domingo a sábado)**, mesma grade, cores, horários esmaecidos e marcação por clique da visão do dia. A semana é a que contém o dia escolhido; as setas andam de semana em semana e o dia de hoje fica destacado.
- A recepção e o MASTER escolhem o profissional (padrão: o primeiro da lista); o profissional vê só a própria semana.
- Carrega a semana em duas chamadas, que o backend já aceitava (até 62 dias): `GET /agendamentos?de&ate&profissionalId` e `GET /profissionais/{id}/disponibilidade?de&ate`. Cada consulta vai para a coluna do seu dia na hora da clínica. Sem mudança no backend.
- Semana começando no **domingo** (domingo a sábado) — decisão do autor em 2026-11-29 (a primeira versão, proposta pelo Claude, começava na segunda).

**D-110 — Arrastar para remarcar** · 2026-11-27 · Detalha D-085, D-106
- Na agenda (dia por consultório, dia por profissional e semana), a recepção e o MASTER **arrastam** uma consulta **agendada ou confirmada** para outro horário e/ou outra coluna (Angular CDK Drag & Drop, sem `cdkDropList`: o destino é a coluna sob o ponteiro). O início encaixa no horário da grade (15 min) mais próximo; a duração se mantém. O profissional não arrasta (não remarca — D-106).
- Soltar **não muda nada**: o bloco volta ao lugar e abre a confirmação "De → Para" com **motivo obrigatório**; só ao confirmar chama `POST /agendamentos/{id}/remarcar` (cancela com "Remarcado: motivo" + nova consulta ligada, mesmos itens). Desistir não deixa rastro.
- **Destino por coluna**: por consultório → troca o consultório, mantém o profissional; por profissional → troca o profissional (consultório: o atual, se ele atende ali no novo horário, senão aquele em que atende nesse horário); semana → troca o dia. O pedido só manda profissional/consultório quando mudam (o endpoint já aceitava os dois).
- Soltar fora dos horários de atendimento avisa (como o clique para marcar) sem abrir a confirmação; conflitos, horário no passado e categoria de outra área são recusados pelo backend e a mensagem aparece no diálogo, que deixa tentar de novo.
- Remarcar pelos detalhes da consulta (dia, hora, duração) continua existindo — é o caminho por teclado.

**D-111 — Confirmação de leitura do aviso de chegada** · 2026-11-27 · Detalha D-108
- Clicar em **"Ciente"** no aviso de chegada chama `POST /api/v1/agendamentos/{id}/aviso-chegada/ciente`. Só o **profissional da consulta** confirma (recepção, MASTER e outros profissionais: 403); antes do check-in: 422.
- Registro em tabela própria `aviso_chegada_ciente` (V19, só `CREATE`), **somente inclusão** (trigger `rejeita_alteracao`) e **um por consulta**: repetir o clique não cria outro registro nem muda a hora. Auditoria `AVISO_CHEGADA_CIENTE`. Tabela separada em vez de coluna no `agendamento` para não precisar de `ALTER` (D-047) e para o registro não poder ser alterado depois.
- A resposta da consulta ganha `avisoCienteEm`. A recepção vê **"Ciente às HH:mm"** (ou "Ainda não confirmado") nos detalhes e um ícone na lista do dia; o backend publica "agenda alterada" ao registrar, então a tela aberta da recepção se atualiza sozinha.
- Se a confirmação falhar (sem conexão), o aviso já fechou na tela do profissional — fica só sem o registro. Fechar o aviso de outro jeito (recarregar a página) também não registra.

**D-112 — Consultas de hoje na tela inicial e lembrete da recepção** · 2026-11-29 · Detalha D-108 · *Lembretes no painel de avisos, todos juntos — D-115*
- Pedido do autor: quando o paciente chega, a recepção avisa o profissional que o espera; as consultas do horário ficam à vista na tela inicial, ou aparece um lembrete na hora, com o botão "Avisar {profissional}".
- **Tela inicial (ADMIN e MASTER)**: **todas as consultas de hoje**, agrupadas pelo momento — **Agora** (paciente chegou/em atendimento, ou consulta em aberto que começa em até 15 min e não acabou), **Próximas 2 horas**, **Mais tarde hoje** e **Já passaram** (concluídas, faltas e as que terminaram sem chegada). Canceladas ficam de fora. Cada consulta em aberto tem **"Avisar {profissional}"** = check-in (`PACIENTE_CHEGOU`), que manda o aviso em tempo real ao profissional (D-108). Mostra ficha pendente e o "ciente" do profissional (D-111). Atualiza com as mudanças da agenda e a cada 30 s.
- **Lembrete**: com o sistema aberto (qualquer tela), quando começa o horário de uma consulta ainda agendada/confirmada, a recepção vê "09:00 — Paciente com Dra. X (Consultório 1). O paciente já chegou?" com **"Avisar {profissional}"**. Um lembrete por consulta, um de cada vez (os demais esperam), some em 2 min (a consulta continua no painel). Calculado no navegador a partir da lista do dia — sem tarefa agendada no backend.
- Na **lista do dia** da agenda o botão "Chegou" passou a se chamar **"Avisar {profissional}"** (mesma ação).
- Auditoria: cada carga da lista do dia continua registrada (`AGENDA_CONSULTADA`) e o check-in (`AGENDAMENTO_STATUS_ALTERADO`); o painel só recarrega quando a agenda muda ou o dia vira, para não encher o `audit_log`.

**D-113 — Bloqueio de horário: do profissional (com aprovação quando é a recepção) e do consultório** · 2026-11-29 · *Ajustes de concorrência e de disponibilidade na D-115* · Substitui a ideia de `BloqueioAgenda` única (CONTEXTO §7) e ajusta a D-106
- Ideia do autor: não existe "bloqueio" fora da disponibilidade — fora dos horários do profissional já não se marca (D-106). Bloqueio é o profissional deixar de atender num horário **em que ele atenderia**, **com justificativa**.
- **O próprio profissional** bloqueia um horário dele (justificativa obrigatória): vale na hora (é uma ausência criada por ele).
- **Recepção (ADMIN)**: faz um **pedido de bloqueio** com justificativa, que fica **pendente até o profissional aprovar ou recusar**; o profissional é avisado em tempo real e vê os pedidos pendentes. Enquanto pendente, o horário segue disponível. **Toda ausência pedida pela recepção passa a seguir esse fluxo** (ajusta a D-106, em que a recepção cadastrava ausências direto); horário extra continua direto (só amplia a disponibilidade).
- **MASTER**: bloqueia **direto**, com justificativa obrigatória, e o profissional **é notificado** de que o horário dele foi bloqueado.
- **Consultas já marcadas** no período: o bloqueio é recusado e as consultas listadas (como as ausências hoje); a conferência se repete na aprovação do pedido.
- **Bloqueio de consultório** (ex.: manutenção): recepção e MASTER, com motivo, sem aprovação; ninguém marca naquele consultório no período (sai da disponibilidade); recusado se houver consultas; hachurado no calendário.
- Tudo auditado (criar, pedir, aprovar, recusar, cancelar). Tabelas novas só com `CREATE` (D-047): `pedido_bloqueio` (V20) e `bloqueio_consultorio` (V21).
- **Implementação (2026-11-29)**: bloqueio = `POST /profissionais/{id}/excecoes` com tipo `AUSENCIA` e justificativa — o profissional (no próprio) e o MASTER direto; a recepção recebe 422 e usa `POST /profissionais/{id}/pedidos-bloqueio`; o profissional responde em `POST /pedidos-bloqueio/{id}/aprovar|recusar` e quem pediu cancela em `…/cancelar`. Aprovado vira ausência criada **pelo profissional**. O profissional **só desfaz os bloqueios que ele mesmo fez** (os do MASTER, não); quando outra pessoa bloqueia ou desfaz, ele é avisado. Avisos em tempo real (`/user/queue/avisos`, texto pronto, sem dado clínico): `HORARIO_BLOQUEADO`, `BLOQUEIO_DESFEITO`, `PEDIDO_BLOQUEIO` (para o profissional), `PEDIDO_BLOQUEIO_RESPONDIDO` (para quem pediu), `PEDIDO_BLOQUEIO_CANCELADO`. A mensagem de recusa lista os horários das consultas que atrapalham. Auditoria: `EXCECAO_AGENDA_CRIADA/CANCELADA`, `PEDIDO_BLOQUEIO_CRIADO/APROVADO/RECUSADO/CANCELADO` e a consulta da lista de pedidos (`PEDIDOS_BLOQUEIO_CONSULTADOS`).
- **Bloqueio de consultório (2026-11-29)**: `GET/POST /api/v1/bloqueios-consultorio` e `POST …/{id}/cancelar` (recepção/MASTER; quem usa a agenda vê). O período sai da disponibilidade **de todos os profissionais naquele consultório** (descontado no cálculo, como a ausência). Recusado se houver consulta em aberto no consultório no período (a mensagem diz os horários) e se o período já passou. Desfazer = cancelado (o registro fica). Auditoria `BLOQUEIO_CONSULTORIO_CRIADO/CANCELADO`; as agendas abertas nos dias afetados (até 31) se atualizam. Na agenda: botão **"Bloquear consultório"**, faixa hachurada avermelhada na coluna do consultório com o motivo; clicar mostra o motivo e (recepção/MASTER) permite desfazer. Profissionais não são avisados individualmente (o horário simplesmente some da agenda deles) — pode ser incluído se o autor quiser.
- **Telas**: "Horários dos profissionais" (recepção/MASTER) e **"Meus horários"** (profissional, a mesma tela, só com bloqueios próprios e os pedidos para aprovar/recusar); link no topo da agenda.

**D-114 — Só o DEV cria MASTER; o MASTER solicita** · 2026-11-30 · Resolve a Q-014; ajusta a D-067
- Decisão do autor: **só o DEV cria um MASTER** e só ele **promove** alguém a MASTER (`PATCH /usuarios/{id}/perfil`). O MASTER continua criando ADMIN e PROFISSIONAL. Ativar/desativar MASTER segue a D-067 (o MASTER faz; o DEV não desativa MASTER).
- **Solicitação de novo MASTER**: na tela de Usuários, o MASTER envia nome, CPF, e-mail, telefone (opcional) e **justificativa** (`POST /api/v1/solicitacoes-master`). Fica **pendente** até o DEV responder; o MASTER acompanha os próprios pedidos e pode cancelar enquanto pendente.
- **O DEV atende** informando só a **senha provisória** (`POST …/{id}/atender`): o usuário MASTER é criado com os dados da solicitação, pelas mesmas regras do cadastro de usuário (CPF único, política de senha, troca e 2FA no primeiro acesso), na mesma transação que marca a solicitação como atendida. Ou **recusa**, com motivo opcional.
- Avisos em tempo real: pedido novo/cancelado → todos os DEV ativos ("Ver" leva a Usuários); atendido/recusado → o MASTER que pediu.
- Tabela `solicitacao_master` (V22, só `CREATE`): CPF **cifrado** + hash (D-052); no máximo um pedido pendente por CPF; não aceita CPF de usuário existente. Nunca apagada; auditoria `SOLICITACAO_MASTER_CRIADA/ATENDIDA/RECUSADA/CANCELADA`.

**D-115 — Ajustes nos bloqueios e nos avisos (revisão pós-Fase 3)** · 2026-11-30 · Ajusta D-108, D-112, D-113
- **Gravações simultâneas na agenda**: marcar consulta, bloquear horário do profissional (ausência/aprovação de pedido), encerrar horário fixo, cancelar horário extra e bloquear consultório **travam a linha** do profissional e/ou do consultório (`SELECT … FOR UPDATE`) até o fim da transação, sempre na ordem profissional → consultório. Assim um bloqueio e uma consulta no mesmo instante não passam os dois pela conferência. Os conflitos entre consultas continuam garantidos pelo `EXCLUDE` do banco (D-021).
- **Bloqueio só onde o profissional atende** (D-113): pedido de bloqueio e ausência precisam tocar a disponibilidade dele (no consultório, se informado); fora dos horários (ou já bloqueado) → 422 "não há o que bloquear". Períodos de mais de um ano não são conferidos.
- **Painel de avisos** no lugar do snackbar para avisos em tempo real e lembretes: os avisos ficam **empilhados** no canto da tela, um não apaga o outro. O de chegada só sai pelo "Ciente" (antes, um aviso de horários podia derrubá-lo sem registrar o ciente); lembretes da recepção aparecem **todos** os que começaram (antes, um por vez), cada um num cartão, e somem sozinhos quando a chegada é registrada por outro caminho ou em 2 min; avisos de horários/solicitações somem em 15 s. Mensagens comuns das telas ("Consulta marcada.") continuam no snackbar e não apagam mais os avisos.
- Folha de estilo da lista do dia separada da do calendário (`agenda-lista.scss`) para ficar no limite de tamanho do build.
- Mantido: o E2E repete a busca de pacientes se a tela recém-aberta perder o texto digitado — é uma corrida do teste automatizado (digita no mesmo instante em que a tela monta), não algo que um usuário enfrente.

**D-116 — Plano da Fase 4 (prontuário)** · 2026-11-30 · Detalha D-007, D-025, D-070, D-088
- **Vínculo profissional↔paciente** (é o que dá acesso à ficha de saúde e ao prontuário — D-088): criado **sozinho no check-in da primeira consulta** do paciente com aquele profissional; recepção/MASTER também criam, encerram e transferem, sempre com motivo. Marcar consulta não dá acesso (só a chegada do paciente).
- **Prontuário configurável por área** (ideia do autor): o MASTER liga, por área de atuação, campos **pré-definidos** do registro de atendimento — queixa/motivo, resumo/evolução da sessão, conduta/plano, procedimentos (categoria + descrição), dente/região (dentro do procedimento), encaminhamento — e duas regras: **aviso de sigilo reforçado** (texto "registre apenas o necessário ao acompanhamento…", a validar com o advogado) e **acesso de emergência permitido**. Exemplos prontos: odontologia (queixa, evolução, conduta, procedimentos com dente/região, emergência permitida) e psicologia (evolução, encaminhamento, sigilo reforçado, sem procedimentos, emergência **desligada** até o advogado validar as regras do CFP — D-070). Cada registro guarda os campos que valiam na hora (mudar a configuração não altera o passado).
- **Registro do atendimento** pré-preenchido pela consulta (itens → procedimentos), também possível sem consulta; **imutável**, conteúdo **cifrado**, assinado pelo profissional (provedor interno — hash + trilha de evidências); correção só por **adendo**. A assinatura do **paciente** em cada procedimento entra na Fase 6 (documentos/ZapSign): no fim, os dois assinam.
- **Acesso de emergência** (D-007): só profissional sem vínculo, justificativa obrigatória, 24 h (configurável), aviso ao MASTER sem conteúdo clínico, auditado; só nas áreas com emergência permitida.
- Toda leitura e gravação auditada; ADMIN, MASTER e DEV nunca leem conteúdo clínico (D-088); regra ArchUnit para cada repository novo de dado de saúde (D-105).
- Ordem: 4A vínculo + leitura/revisão da ficha de saúde · 4B configuração por área · 4C registro de atendimento + adendo · 4D acesso de emergência · 4E telas do profissional, bloqueios e E2E.

**D-117 — Promover ADMIN a MASTER, com autorização do DEV; ajustes da solicitação** · 2026-11-30 · Detalha a D-114
- Pedido do autor: além de pedir um MASTER novo, o MASTER pode pedir ao DEV a **promoção de um ADMIN** a MASTER (`POST /api/v1/solicitacoes-master/promocao`: usuário + justificativa). Só **ADMIN ativo** (PROFISSIONAL ficaria sem registro e agenda — outra conversa, se um dia precisar). Nome, CPF (cifrado) e e-mail são copiados do ADMIN no momento do pedido.
- O DEV **aprova** (sem senha: o perfil muda pela mesma regra da mudança de perfil — sessões dele caem, auditoria `USUARIO_PERFIL_ALTERADO`, D-086) ou recusa. Se o ADMIN foi desativado ou mudou de perfil enquanto o pedido esperava, a aprovação é recusada.
- **Um pedido pendente por pessoa**, de qualquer tipo (o índice por CPF vale para os dois).
- **Schema**: aprovado pelo autor editar o `CREATE TABLE` da V22 (colunas `tipo` e `usuario_alvo_id`) em vez de um `ALTER` — só há dados fictícios. Banco local que já rodou a V22 acusa checksum diferente no Flyway: recriar com `docker compose down -v` (mesma exceção da D-101; a regra geral da D-047 continua).
- **Ajustes da revisão da D-114**: (1) e-mail de usuário existente é recusado já no pedido (antes só ao atender); (2) duas solicitações simultâneas para a mesma pessoa: a segunda, barrada pelo índice único, vira **409** com mensagem clara (`ConflitoException`, genérica para conflitos de gravação) em vez de erro genérico; (3) senha provisória só é exigida no pedido de MASTER novo.

**D-118 — 4A: vínculo profissional↔paciente, validade e revisão da ficha de saúde** · 2026-11-30 · Detalha D-004, D-025, D-092, D-116
- **Vínculo** (tabela `vinculo_profissional_paciente`, V23, só `CREATE`): dá ao profissional acesso à ficha de saúde e ao prontuário. Nasce **no check-in** (chegada registrada) da consulta, se ainda não houver vínculo ativo do par — falta e cancelamento não criam; marcar não dá acesso. Recepção e MASTER **criam, encerram e transferem**, sempre com motivo (`GET/POST /api/v1/pacientes/{id}/vinculos`, `POST /api/v1/vinculos/{id}/encerrar|transferir`); transferência encerra o vínculo ("Transferido: motivo") e abre outro ligado a ele. Um ativo por par (índice único parcial). Nunca apagado.
- **Fim automático** (decisão do autor): tarefa diária (3h, hora da clínica) encerra o vínculo quando o último atendimento (ou o início do vínculo, se mais recente) passou de **18 meses** (configurável, `clinicaviene.prontuario.inatividade-vinculo`) **e não há consulta agendada/confirmada** com aquele profissional — se houver consulta marcada, mesmo para daqui a meses, o vínculo fica. Registro explícito ("Encerrado automaticamente…"), auditado sem usuário.
- **Quem vê**: recepção/MASTER veem todos os vínculos do paciente (só metadados: quem, desde quando, por quê); o profissional, só os dele; DEV não. A consulta da lista é auditada (`VINCULOS_CONSULTADOS`) — saber quem atende o paciente (ex.: psicologia) já é informação sensível. Auditoria também de `VINCULO_CRIADO/ENCERRADO/TRANSFERIDO`.
- **Tela**: aba **"Vínculos"** na ficha do paciente (recepção/MASTER), carregada só ao abrir.
- **Validade da ficha de saúde** (decisão do autor): vale **12 meses a partir da assinatura** (proposta inicial de 18 meses; em 2026-12-01 o autor fixou **12 meses** até a validação com advogado e dentista — mais conservador: orientações da odontologia costumam pedir atualização ao menos anual, e a LGPD pede dados atualizados, art. 6º, V; nenhuma lei fixa o prazo), prazo configurável pela clínica; o paciente pode escolher um prazo **menor**, nunca maior; ciência no momento de assinar (texto na tela e no PDF). Vencida, continua guardada (prazo legal do prontuário) — só pede uma nova. Coluna `valida_ate` incluída editando o `CREATE TABLE` da V16 (aprovado pelo autor; só dados fictícios — recriar bancos locais). As opções vêm no formulário público (`validade`: padrão, opções e texto de ciência); a assinatura aceita `validadeMeses` (vazio = padrão; maior que o padrão → 422). A validade entra no hash do conteúdo assinado e numa seção "Validade desta ficha" do PDF. `valida_ate` = data da clínica da assinatura + meses.
- **Revisão** (D-025): abrir a ficha já fica registrado (leitura auditada); "**Revisei a ficha de saúde com o paciente**" é uma ação explícita, imutável e auditada (não um termo assinado). Antes de cirurgia/implante: alerta forte se a ficha estiver vencida ou não revisada (não bloqueia — entra no registro de atendimento, 4C).
- **Leitura pelo profissional (implementada em 2026-12-01)**: `GET /api/v1/pacientes/{id}/fichas-saude` (lista, sem respostas: validade, vencida, nº de alertas, última revisão, qual é a mais recente), `GET /api/v1/fichas-saude/{id}` (respostas decifradas com as perguntas da versão do modelo usada, **alertas clínicos à parte** para o topo, acompanhante, revisões), `GET …/pdf` (PDF assinado, conferido pelo hash, `no-store`) e `POST …/revisoes`. Só **PROFISSIONAL com vínculo ativo**; ADMIN, MASTER e DEV → 403 (D-088). Auditoria `FICHAS_SAUDE_LISTADAS`, `ANAMNESE_LIDA`, `ANAMNESE_PDF_BAIXADO`, `ANAMNESE_REVISADA`. A revisão (tabela `revisao_anamnese`, V24, só `CREATE`, somente inclusão) vale só para a **ficha mais recente** e pode ficar ligada à consulta. Tudo no `FichaAnamneseService`; regra ArchUnit nova: só ele usa o `RevisaoAnamneseRepository` (D-105).
- **Tela "Ficha de saúde"** (`/pacientes/{id}/ficha-saude`, só PROFISSIONAL), aberta pelos detalhes da consulta: alertas em destaque no topo, validade (vencida em vermelho), "Revisei a ficha de saúde com o paciente" (com confirmação), PDF, respostas por seção e fichas anteriores (histórico).

**D-119 — Melhorias do cadastro público pedidas pelo autor** · 2026-12-01 · Detalha D-100
- Lista do autor (arquivo local `Melhorias.txt`): (1) preencher rua, bairro, cidade e UF pelo CEP; (2) pergunta que só aparece conforme outra resposta (ex.: "intensidade da dor" só se "está sentindo dor agora?" = Sim); (3) "Conferir ficha" bloqueado até tudo obrigatório estar preenchido, inclusive a política de privacidade.
- **(3) feito**: o botão fica desabilitado enquanto houver pendência, e a lista do que falta aparece logo abaixo (dados incompletos, nº de perguntas obrigatórias sem resposta, política não marcada). Se a clínica **não publicou** a política de privacidade, o paciente vê que não dá para concluir e que deve avisar a recepção (antes chegava ao fim e recebia erro). Regra numa função pura (`pendenciasDaFicha`) com teste; o backend confere tudo de novo.
- **(2) feito — pergunta condicional**: cada pergunta do modelo pode ter `mostrarSe` (`codigo` de uma pergunta **anterior** de Sim/Não ou de escolha + a resposta que a faz aparecer — "SIM"/"NAO" ou o texto da opção; em escolha múltipla, se a opção foi marcada). Escondida, a pergunta **não é obrigatória** e o backend **recusa** resposta para ela; quem depende de pergunta escondida também fica escondido. O modelo é validado (aponta para pergunta anterior, resposta possível). No formulário a pergunta aparece/some na hora, e as escondidas não contam como pendência nem são enviadas; na leitura do profissional e no PDF, perguntas que não se aplicaram não aparecem. Editor do MASTER: "Mostrar só se (opcional)" + "…for respondida". Exemplo odontológico: "intensidade da dor" (agora obrigatória) só se "está sentindo dor agora?" = Sim. Modelos já publicados não mudam (são imutáveis): para usar no banco atual, carregar o exemplo de novo ou criar nova versão e publicar.
- **(1) feito — endereço pelo CEP**: quando o CEP fica com 8 números, a tela preenche rua, bairro, cidade e UF **só nos campos vazios** (nunca apaga o que a pessoa digitou), no cadastro público do paciente e na edição de contato pela recepção. A consulta é feita **pelo backend** no **ViaCEP** (serviço público gratuito; URL configurável): o serviço externo recebe **só os 8 dígitos**, nunca o IP nem outro dado do paciente; nada é guardado nem vai para log. `GET /api/v1/publico/cep/{cep}` (com o limite por IP das rotas públicas) e `GET /api/v1/cep/{cep}` (logado); 200 com o endereço ou 204 quando não acha/serviço fora/desligado — a tela segue sem erro. Liga/desliga em `CEP_HABILITADO` (padrão ligado; desligado nos testes, que nunca saem para a internet). CEPs genéricos de cidade (ex.: 45000-000) não têm rua no ViaCEP e voltam vazios. **LGPD**: CEP sozinho não identifica a pessoa; ainda assim, mencionar o serviço de consulta de CEP entre os operadores na revisão da política de privacidade pelo advogado.

**D-120 — 4B: configuração do prontuário por área** · 2026-12-01 · Detalha D-116
- **O quê**: o MASTER escolhe, por área de atuação, os campos **pré-definidos** do registro de atendimento — queixa/motivo, resumo/evolução, conduta/plano, procedimentos (categoria + descrição), dente/região (só junto com procedimentos) e encaminhamento — e duas regras: **aviso de sigilo reforçado** e **acesso de emergência permitido**. Aba **"Prontuário"** em Configurações.
- **Versões, somente inclusão** (tabela `configuracao_prontuario`, V25, só `CREATE`, trigger que recusa UPDATE/DELETE): cada "Salvar" cria uma nova linha e vale a mais recente da área; salvar igual à vigente não cria outra. Fica o histórico de quem mudou o quê e quando, e o registro de atendimento (4C) vai apontar para a versão usada e guardar os campos dela.
- **Área não configurada**: vale um padrão restrito — só resumo/evolução, sem sigilo reforçado e **sem acesso de emergência**. A tela avisa.
- **Regras** (tela e backend): pelo menos um campo de texto ligado; dente/região exige procedimentos (desligar procedimentos desliga dente/região).
- **Exemplos prontos** (botão "Usar o exemplo de…", o MASTER confere e salva — nada é gravado sozinho): odontologia (queixa, evolução, conduta, procedimentos com dente/região, emergência permitida) e psicologia (evolução, encaminhamento, sigilo reforçado, sem procedimentos, emergência desligada). Ligar emergência na psicologia é permitido, mas a tela mostra um alerta (regras do CFP a validar com o advogado — D-070, Q-015).
- **Texto do sigilo reforçado** (provisório, a validar com o advogado — Q-015): "Sigilo reforçado: registre apenas o necessário ao acompanhamento do paciente. Evite detalhes íntimos, falas literais e informações sobre terceiros que não sejam indispensáveis ao cuidado."
- **Quem vê**: só o MASTER lista e altera (`GET/PUT /api/v1/configuracoes-prontuario[/{area}]`, `GET …/exemplos`); o PROFISSIONAL lê só a da própria área (vai precisar para registrar); ADMIN e DEV, 403. Não tem dado de saúde. Auditoria `CONFIGURACAO_PRONTUARIO_ALTERADA` (id da versão).

**D-121 — 4C: registro de atendimento e adendo** · 2026-12-01 · Detalha D-025, D-088, D-116, D-118, D-120
- **Tabelas** (V26, só `CREATE`, todas somente inclusão por trigger): `prontuario` (um por paciente, nasce no primeiro registro), `registro_atendimento` e `adendo_registro`.
- **Registro**: só o **PROFISSIONAL com vínculo ativo** registra e lê (ADMIN, MASTER e DEV → 403, D-088). Aceita só os campos ligados na configuração da área do profissional (D-120) — campo desligado preenchido → 422; precisa ter algo escrito. Procedimento: categoria **da área** + descrição (+ dente/região se ligado); a categoria é copiada (código e nome) para o registro não mudar se ela for renomeada.
- **Conteúdo cifrado** (AES-GCM, JSON com os campos da área que valiam na hora + o texto) e **hash SHA-256** (id, paciente, profissional, data do atendimento e conteúdo), conferido a cada leitura (`integro`). Guarda também a versão da configuração usada, IP e navegador. "Assinado" = gravado pelo profissional autenticado (provedor interno: hash + trilha de evidências, D-116); a assinatura do paciente por procedimento fica para a Fase 6.
- **Com consulta** (opcional): só a do próprio profissional com o paciente e **depois da chegada** (chegou, em atendimento ou concluída); um registro por consulta (índice único — segunda tentativa → 409 "use um adendo"). A data do atendimento vem do início do atendimento, ou da chegada, ou do horário marcado. Sem consulta: agora.
- **Cirurgia/implante** (categorias de código `CIRURGIA` ou `IMPLANTE`): se a ficha de saúde **falta, venceu ou a mais recente não foi revisada**, o registro só passa com a confirmação "estou ciente" (`cienteAlertaFicha`), e o alerta fica gravado no registro (`alerta_ficha`). Não bloqueia o atendimento (D-118). A leitura do prontuário traz o alerta atual para a tela avisar antes.
- **Adendo**: correção/complemento; **só o autor** do registro, ainda vinculado; texto cifrado com hash; o registro original nunca muda.
- **Outras áreas** (decisão conservadora, a confirmar — Q-016): o profissional vê o **conteúdo** só dos registros da **própria área**; de outras áreas vê apenas que houve atendimento (data, área, profissional), sem texto nem adendos. Ex.: o dentista não lê a sessão de psicologia.
- **Auditoria**: `PRONTUARIO_LIDO` (toda leitura), `REGISTRO_ATENDIMENTO_CRIADO`, `ADENDO_REGISTRO_CRIADO`. Regra ArchUnit: só o `ProntuarioService` usa os três repositories (D-105).
- **API**: `GET /api/v1/pacientes/{id}/prontuario`, `POST …/prontuario/registros`, `POST /api/v1/registros-atendimento/{id}/adendos`. Telas na 4E.

**D-122 — 4D: acesso de emergência ao prontuário** · 2026-12-01 · Detalha D-007, D-088, D-116, D-120 · *Ajustada pela D-125: motivo administrativo visível ao MASTER e ao responsável, aviso ao responsável, usos e conferência*
- **Quem**: só **PROFISSIONAL sem vínculo** com o paciente (ex.: colega cobrindo férias), e só se a **área dele permite** emergência na configuração do prontuário (D-120 — odontologia no exemplo sim; psicologia não; área não configurada não). ADMIN, MASTER e DEV nunca (D-088). Quem já tem vínculo recebe 422 ("não é necessário").
- **Como**: justificativa obrigatória (20 a 2000 caracteres), guardada **cifrada**; vale **24 h** (`clinicaviene.prontuario.duracao-emergencia`, variável `PRONTUARIO_DURACAO_EMERGENCIA`, padrão `PT24H`) e **vence sozinha**; pedir de novo durante a vigência devolve o mesmo acesso (não prorroga). Tabela `acesso_emergencia` (V27, só `CREATE`, somente inclusão), com IP e navegador.
- **O que libera**: o mesmo que o vínculo — ler a ficha de saúde e o prontuário e registrar atendimento (o adendo continua só do autor). Um único ponto decide o acesso clínico (`AcessoProntuarioService.exigirAcessoClinico`: vínculo **ou** emergência vigente), usado pela ficha de saúde e pelo prontuário.
- **Auditoria**: `ACESSO_EMERGENCIA_ABERTO` (id do acesso) e, a **cada uso**, `ACESSO_EMERGENCIA_USADO` (paciente), além das ações normais (`PRONTUARIO_LIDO`, `ANAMNESE_LIDA`…).
- **Aviso ao MASTER** (depois do commit): aviso em tempo real a todos os MASTER ativos (quem abriu, de qual paciente, até quando) e **e-mail sem dados do paciente** (só quem abriu e até quando — o e-mail sai da clínica; minimização, LGPD art. 6º, III). Nunca a justificativa nem conteúdo clínico.
- **Acompanhamento**: `GET /api/v1/acessos-emergencia` (só MASTER, últimos 90 dias, até 100, **sem a justificativa** — pode ter dado clínico; ela fica para auditoria/perícia), auditado `ACESSOS_EMERGENCIA_CONSULTADOS`. Para a tela do profissional: `GET /api/v1/pacientes/{id}/acesso-clinico` (tem vínculo? emergência vigente até quando? a área permite?) e `POST …/acesso-emergencia`.
- Quem lê a justificativa numa apuração (advogado/perícia, por exportação controlada) fica para quando houver o fluxo de pedidos LGPD — anotado em Q-017.

**D-123 — 4E: telas do prontuário** · 2026-12-01 · Detalha D-116, D-120, D-121, D-122
- **Tela "Prontuário"** (`/pacientes/{id}/prontuario`, só PROFISSIONAL), aberta pelo botão **"Prontuário"** nos detalhes da consulta (ao lado de "Ficha de saúde"): alerta da ficha de saúde no topo (sem ficha, vencida ou não revisada) com link para a ficha; aviso de sigilo reforçado quando a área tem; formulário só com os campos ligados na área; **procedimentos pré-preenchidos com os itens da consulta** (categoria + descrição; dente/região se a área usa); ciência obrigatória antes de cirurgia/implante com alerta; confirmação antes de gravar ("não pode ser alterado — só adendo"). Se a consulta já tem registro, o novo fica sem ligação com ela e a tela avisa.
- **Histórico**: registros do mais recente para o mais antigo; de outra área aparece só "atendimento de outra área — conteúdo restrito"; aviso se o hash não conferir; adendos embaixo; "Adicionar adendo" só nos registros do próprio profissional.
- **Sem vínculo**: a tela explica que o vínculo nasce na chegada à consulta e, se a área permite, oferece o **acesso de emergência** com justificativa (mín. 20 caracteres); com a emergência vigente, faixa "Acesso de emergência até…".
- **MASTER**: na aba Configurações → Prontuário, lista "Acessos de emergência (últimos 90 dias)" — quem, qual paciente, até quando, vigente/encerrado; sem justificativa. O aviso em tempo real leva a Configurações ("Ver").
- O profissional só chega ao paciente pela própria agenda (não tem a tela de Pacientes): a emergência serve, por exemplo, para abrir antes da chegada numa consulta que herdou de um colega.

**D-124 — Respostas às dúvidas Q-015 e Q-016** · 2026-12-01 · Confirma D-120, D-121
- **Q-016**: confirmado pelo autor — o profissional lê o conteúdo só dos registros da **própria área**; de outras áreas vê apenas que houve atendimento (data, área, profissional). A ficha de saúde continua visível a todos os vinculados. Abrir para outras áreas (exceto sigilo reforçado) só se um dia a clínica pedir, com o advogado.
- **Q-015**: confirmado pelo autor — o texto do aviso de sigilo reforçado e a regra de emergência na psicologia (hoje: exemplo desligado e alerta ao MASTER, sem bloquear) vão para o advogado junto da política de privacidade; se ele recomendar, a emergência na psicologia passa a ser bloqueada.

**D-125 — Acesso de emergência: motivo administrativo, aviso ao responsável e conferência do MASTER** · 2026-12-01 · Ajusta D-122; resolve Q-017
- **Discussão**: o autor perguntou se a emergência deveria precisar de validação do MASTER e aprovação do profissional responsável **antes**. Recusado (ver R abaixo): na emergência o paciente está na cadeira, o responsável pode estar de férias/inalcançável e o MASTER fora do sistema — atender sem ver alergias e histórico é o risco maior. Padrão adotado: **libera na hora, todos ficam sabendo e o MASTER confere depois**. Quando dá para planejar (colega vai assumir os pacientes), o caminho com aprovação já existe: recepção/MASTER criam ou transferem o **vínculo** com motivo (D-118).
- **Motivo administrativo**: o campo pergunta "Por que você precisa do acesso?", com exemplo ("cobrindo as férias da Dra. X; paciente chegou com urgência") e o aviso "não descreva o quadro de saúde — isso vai no registro do atendimento". Continua cifrado no banco.
- **Quem lê o motivo**: o **MASTER** (na lista de acessos e no aviso na tela) e o **profissional responsável** (quem tem vínculo ativo com o paciente), que agora também é **avisado na hora** (tela + e-mail). Os **e-mails** continuam sem nome do paciente e sem o motivo.
- **Usos**: cada abertura com a emergência grava na auditoria **o que** foi aberto (prontuário ou ficha de saúde) e quando; a lista do MASTER mostra isso, sem conteúdo clínico.
- **Conferência** (tabela `conferencia_acesso_emergencia`, V28, só `CREATE`, somente inclusão, uma por acesso): cada acesso aparece **"A conferir"** até o MASTER marcar **"Conferido"** ou **"Questionado"** (comentário obrigatório). `POST /api/v1/acessos-emergencia/{id}/conferencia`; auditoria `ACESSO_EMERGENCIA_CONFERIDO`. Questionado serve de base para conversar com o profissional ou, se for o caso, com o advogado; apuração formal (perícia) continua para o fluxo de pedidos LGPD (exportação da auditoria pelo DEV a pedido por escrito do MASTER).

**D-126 — Fase 5 (financeiro): decisões do autor** · 2026-12-04 · Resolve D-012, D-038, D-048 (taxas/repasses), D-015/D-036 (provisório), D-070 (repasses); detalha D-035
- **Base do repasse (D-012)**: o % do profissional incide **só sobre o valor do procedimento** (cheio), independente de desconto e taxa — a clínica arca com o desconto.
- **Carnê/boleto próprio (D-035)**: boletos **mensais, um por parcela**. O paciente pode **pagar um valor maior para adiantar** ou **quitar parcelas futuras** antes do vencimento O valor excedente **abate as últimas parcelas** (o carnê termina antes; o paciente segue pagando todo mês) — *observação do autor: regra a rever com a clínica*. Adiantar **não dá desconto** (valor cheio; o carnê próprio está com juros de 0%). **Momento do repasse** nesse caso ainda A CONFIRMAR (o autor vai ver como a clínica faz hoje): implementar **configurável** — `CONFORME_PAGAMENTO` (padrão: cada parcela paga ou adiantada libera a parte do profissional; atraso não gera repasse) ou `NA_CONTRATACAO` (parte inteira quando o orçamento é fechado).
- **Limite de desconto sem aprovação (D-038)**: configurável **só pelo MASTER e pelo DEV**; valor inicial 10%.
- **Taxas da maquininha e do boleto (D-015, D-036)**: começa com a **tabela de referência** (CONTEXTO §8.5); configurável **só pelo MASTER e pelo DEV**, com vigência (mudar não altera pagamentos já feitos — snapshot). Provedor real continua a confirmar.
- **Carga inicial (D-048)**: taxas e repasses entram por **botão "carregar exemplo"** do MASTER/DEV, como termos e categorias — sem migration de `INSERT`.
- **% de repasse por categoria (D-070)**: a clínica configura para cada categoria de cada área (a tabela da §8.6 é só o exemplo de odontologia) e **pode alterar depois de criada**: cada mudança vira nova vigência a partir de uma data; o passado não muda.

**D-127 — Fase 5, etapa 1: configurações do financeiro** · 2026-12-04 · Detalha D-126
- Tabelas `configuracao_taxa`, `configuracao_repasse` e `configuracao_financeira` (V29, só `CREATE`), **somente inclusão** (trigger). Taxa por **forma + nº de parcelas** (crédito 1x–12x; as demais só 1x), % (abaixo de 100) + valor fixo + provedor; repasse = % do profissional por **categoria** (clínica = 100 − %); geral = limite de desconto, modo de cálculo, momento do repasse no carnê e juros do carnê (padrões enquanto ninguém salvar: 10%, garantir o líquido, conforme o paciente paga, 0%).
- **Vigência**: cada mudança é uma nova linha a partir de uma data, **nunca antes de hoje**. Vale a de vigência mais recente até a data; mesma data gravada de novo = correção (a anterior fica "substituída"). A tela mostra a vigente e a próxima agendada.
- **Quem**: MASTER e DEV configuram; a recepção lê taxas e configurações gerais (vai orçar e cobrar); repasses só MASTER/DEV. Bandeira do cartão (Elo/Amex…) ficou de fora por enquanto (não pedida).
- **Carregar exemplo**: taxas de referência (se não houver nenhuma), % da odontologia para as categorias desse código ainda sem repasse e a configuração geral padrão — nada existente é alterado.
- Tela: aba **Financeiro** em Configurações (o DEV vê só essa aba). Valores formatados em pt-BR (dados de localidade registrados, sem trocar o padrão do app).

**D-128 — Fase 5, etapa 2: orçamento e desconto** · 2026-12-04 · Detalha D-012, D-126
- **Orçamento** do paciente (aba "Orçamentos" na ficha), feito pela recepção (ADMIN) ou pelo MASTER: itens com **categoria da área do profissional**, profissional, valor e descrição; situações **aberto** (editável), **fechado** (o paciente aceitou; não muda mais — segue para o pagamento) e **cancelado** (com motivo; fica registrado). Item pode ser tirado só com o orçamento aberto.
- **Desconto por item** em % ou em R$, **motivo obrigatório**; arredondamento meio para o par, 2 casas. Precisa da **aprovação do MASTER** quando passa do limite (D-126) **ou** quando a parte da clínica ficaria negativa (repasse sobre o valor cheio — D-012). Desconto dado pelo próprio MASTER já nasce aprovado (fica registrado quem deu). Recusado: a recepção ajusta (volta a ser avaliado) ou tira o item. **Fechar** exige pelo menos um item e nada aguardando/recusado. Alterar um item apaga a decisão anterior sobre o desconto.
- **Aviso em tempo real**: desconto aguardando → todos os MASTER ("Ver" leva a **Financeiro**, nova tela do MASTER com os descontos para aprovar/recusar); decisão → quem pediu.
- A **divisão do repasse** (parte do profissional e da clínica) só aparece para o MASTER. Consultar orçamentos é auditado, assim como criar, alterar, aprovar/recusar desconto, fechar e cancelar.
- Tabelas `orcamento` e `item_orcamento` (V30, só `CREATE`), com checagens no banco (desconto ≤ valor, final = valor − desconto, motivo quando há desconto).
- Ainda não: validade do orçamento, ligar itens a consultas/procedimentos do prontuário e a cobrança (próximas etapas).

**D-129 — Fase 5, etapa 3: calculadora e simulação do pagamento** · 2026-12-04 · Detalha D-010, D-035, D-036, D-126
- **Calculadora** (`CalculadoraPagamento`) com as fórmulas do CONTEXTO §8.3: `GARANTIR_LIQUIDO` (padrão) e `ACRESCIMO_SIMPLES`, meio para o par, 2 casas; parcelas truncadas no centavo e os centavos que sobram vão um em cada, **nas primeiras parcelas** (a soma é exatamente o total).
- **Carnê próprio** (boleto por mês, 2 a 12 parcelas): usa a taxa do **boleto à vista** vigente para cada boleto — o % sobre o total e o **valor fixo uma vez por boleto**. Juros do carnê 0% = divisão simples; acima de 0% = **tabela Price** (parcelas iguais) sobre o valor com a taxa, com os juros mostrados à parte. Tarifa real do boleto e juros seguem A CONFIRMAR (D-036).
- **Simulação** só de leitura (nada é gravado; o pagamento — etapa 4 — guarda o snapshot): para cada forma com **taxa vigente hoje** (PIX, dinheiro, débito, crédito 1x–12x, boleto à vista, carnê 2x–12x), mostra total, taxa (e juros) e parcelas. Botão **"Simular pagamento"** no orçamento (aberto ou fechado) — avisa quando há desconto esperando o MASTER. Também há a simulação de um valor avulso pela API (`GET /api/v1/financeiro/simulacao?valor=`), ainda sem tela. Recepção (ADMIN) e MASTER; a simulação do orçamento fica na auditoria como consulta do orçamento.
- Correção no CONTEXTO §8.3: no exemplo com 10% de desconto as parcelas são **319,56 + 319,56 + 319,55** (a tabela dizia 319,57 + 2×319,55, que não segue a regra de distribuir os centavos nas primeiras parcelas).

**D-130 — Fase 5, etapa 4: pagamento com snapshot, pagamento misto e carnê** · 2026-12-04 · Detalha D-010, D-035, D-126, D-129
- **Pagamento** só em orçamento **fechado**. Vários por orçamento = **pagamento misto**: cada um cobre uma parte (a "base"); a soma das partes dos pagamentos ativos nunca passa do total do orçamento (o orçamento fica travado durante o registro). A tela escolhe a forma pela simulação do valor daquela parte.
- **Snapshot** em cada pagamento: taxa usada (id, %, valor fixo, provedor), modo de cálculo e juros do carnê do dia, além do valor cobrado, taxa e juros. Mudar a configuração depois não muda pagamentos já registrados.
- **PIX, dinheiro, débito e crédito** nascem **quitados** (no crédito a operadora assume o parcelamento; as parcelas aparecem só como informação). **Boleto à vista e carnê** (2 a 12) têm parcelas com **vencimento mensal** a partir do primeiro vencimento (hoje ou depois; mesmo dia do mês ou o último dia do mês). Parcela **atrasada** é calculada na consulta (pendente e vencida), sem job.
- **Recebimento** de boleto/carnê: paga primeiro a parcela em aberto mais antiga; o que passar **abate as últimas parcelas** (D-035 — o carnê termina antes; sem desconto). Pode ser parcial. Situação do pagamento: a receber → recebendo → quitado.
- **Cancelar** (nada recebido): recepção ou MASTER, com motivo; as parcelas são canceladas. **Estornar** (já houve recebimento): **só o MASTER**, com motivo; gera um lançamento de **estorno** do valor recebido (nada é apagado). Pagamento cancelado/estornado libera a parte do orçamento para outro pagamento. Orçamento com pagamento ativo não pode ser cancelado.
- **Lançamentos** (recebimentos por parcela e estornos) numa tabela **somente inclusão**; consultar, registrar, receber, cancelar e estornar são auditados.
- Tabelas `pagamento`, `parcela` e `lancamento_pagamento` (V31, só `CREATE`).
- Ainda não: geração do boleto em si (banco/gateway — Fase 7), recibo, repasse ao profissional e relatórios (etapa 5). Estorno só pelo MASTER foi a escolha inicial do Claude; **ajustada pelo autor na D-131** (recepção também, com permissão ligada — ver D-133).

**D-131 — Fase 5, etapa 5: repasses, acerto, relatório e permissão de estorno da recepção** · 2026-12-04 · Detalha D-012, D-035, D-126, D-130
- **Estorno pela recepção (pedido do autor)**: o MASTER sempre estorna; a recepção (ADMIN) só com a permissão **"Recepção também pode estornar pagamentos já recebidos"** ligada pelo MASTER/DEV (Configurações → Financeiro → Geral; padrão desligada). Fica numa tabela nova `configuracao_permissao_financeira` (somente inclusão, auditada) em vez de uma coluna na `configuracao_financeira` — assim a migration só tem `CREATE` (D-047), sem precisar de `ALTER`.
- **Repasse** gerado ao registrar cada pagamento, **um por item** do orçamento: valor **cheio** do procedimento × **% vigente** da categoria (snapshot) × fração do orçamento que o pagamento cobre (base do pagamento ÷ total do orçamento). A clínica arca com o desconto (D-012/D-126). Categoria sem % configurado → repasse zero, marcado "sem %".
- **Liberação**: PIX/dinheiro/débito/crédito na hora; boleto/carnê conforme a configuração (Q-018, ainda a confirmar): **conforme o paciente paga** (liberado = repasse × recebido ÷ cobrado; atraso não libera) ou **na contratação** (tudo ao registrar).
- **Pagamento cancelado/estornado** cancela o repasse: o liberado zera; o que já tinha sido pago ao profissional vira **crédito da clínica**, descontado nos próximos acertos.
- **Acerto** (MASTER): paga ao profissional tudo o que está liberado (já descontado o crédito), registrado em `acerto_repasse` (somente inclusão, auditado); sem valor positivo a pagar, não há acerto. Dois acertos ao mesmo tempo são serializados por trava.
- **Tela Financeiro do MASTER**: relatório do período (recebido, estornado, líquido, taxas e juros, pago aos profissionais, por forma; em aberto e atrasado hoje) e repasses por profissional (devido, aguardando, liberado, pago, a pagar), com detalhe por paciente/procedimento e o acerto. Consultas auditadas.
- Tabelas `configuracao_permissao_financeira`, `repasse` e `acerto_repasse` (V32, só `CREATE`).
- Ainda não: o profissional ver os próprios repasses, exportar relatório (PDF/planilha) e recibo do acerto.

**D-132 — Convenções técnicas aprendidas na Fase 5** · 2026-12-04
Registradas no `CLAUDE.md`: (1) coluna `SMALLINT` mapeada como `short` na entidade — com `int` a validação do schema derrubou a aplicação no CI (`7599142`); (2) entidades com dinheiro/percentual fazem `setScale` na escala da coluna; (3) os ITs compartilham o banco, então cada teste grava no `@BeforeEach` a configuração de que depende e devolve ao padrão o que ligou; (4) no E2E `cadastro-paciente.spec.ts` a página do MASTER já aceita todo `confirm()` — um segundo tratador quebrou o teste (`9b5a295`). Motivo: evitar repetir falhas de CI já vistas.

**D-133 — Discussões da sessão de 2026-12-04 (Fase 5), com as palavras do autor** · 2026-12-04 · Registra o caminho das D-126 a D-132
Registro do que foi conversado, para não se perder só no resultado técnico:
- **Ponto de partida.** O Claude conferiu que local e repositório estavam iguais (`b219623`, CI verde, após corrigir um E2E instável vindo do outro PC), leu a documentação e propôs a Fase 5 com 6 perguntas (D-012, D-035, D-038, D-015/D-036, D-048, D-070). Respostas do autor, em resumo: (1) "sobre o valor do procedimento apenas"; (2) "boletos mensais por parcela, mas com opção de solicitar valores maiores pra adiantamento de parcelas ou adiantar parcelas futuras também"; (3) limite de desconto "configurável apenas pelo master e dev"; (4) "usa a tabela de referência, mas permite ser configurável apenas pelo master e dev"; (5) botão "carregar exemplo" — "pode ser"; (6) "pode deixar pra clínica configurar, mas [...] tem que ser configurável mesmo depois da configuração ser criada"; e autorizou corrigir a inconsistência do topo do CHECKLIST. Viraram a D-126.
- **Testes no PC do trabalho.** O autor pediu: "os testes devem ser simulados, aqui não tem o ambiente pra testar, é o pc do trabalho. Só vou poder testar em casa". Resposta do Claude, mantida: **não se simula resultado de teste** (R-001); o código e os testes são escritos aqui, quem executa é o **CI** (D-046), e só se diz "passou" depois de ver o CI verde. O que não puder ser executado fica como "implementado — testes pendentes de execução". Na prática, todas as etapas 1 a 5 foram executadas e aprovadas no CI.
- **Etapas aprovadas uma a uma.** O autor acompanhou e liberou cada etapa ("ok", "pode seguir com a próxima etapa", "pode seguir com a etapa 5 também"). Quando o CI falhou (coluna `SMALLINT` mapeada como `int`; limite de downloads do Maven Central; tratador de diálogo duplicado no E2E), o Claude corrigiu e só seguiu com o CI verde (D-132).
- **Estorno.** O Claude tinha definido, na etapa 4, que só o MASTER estorna e deixou para confirmar. O autor respondeu: "acho que dá pra pôr uma flag de configuração pra permitir que o admin possa registrar estorno. Mas o ideal é que o master possa, e o admin só com a flag ligada". Implementado assim (D-131, padrão desligada). **Onde guardar a flag**: para não precisar de `ALTER` (D-047), o Claude criou uma tabela nova (`configuracao_permissao_financeira`) em vez de uma coluna na `configuracao_financeira`, e ofereceu trocar pela coluna se o autor aprovar o `ALTER` — **sem resposta ainda (Q-021)**.
- **Boleto.** O Claude avisou que o sistema ainda não gera o boleto em si (depende do banco/gateway — Fase 7); a recepção só registra o que o paciente pagou. O autor: "sobre o boleto ok" (D-036, D-130).
- **Correção no CONTEXTO §8.3.** O Claude notou que o exemplo com 10% de desconto não seguia a regra de distribuir os centavos nas primeiras parcelas e corrigiu (D-129).
- **Documentação.** O autor pediu para atualizar toda a documentação (`a8d8a00`) e, em seguida, que ela registrasse também "nossas decisões e discussões aqui" — este item.
- **Em aberto ao fim da sessão:** Q-019 (assinatura juntos na hora ou o paciente depois — antes da Fase 6), Q-020 (confirmações da clínica sobre taxas, boleto, juros, repasse no carnê, adiantamento e estorno) e Q-021 (tabela ou coluna para a permissão de estorno).

**D-134 — Logo oficial nas telas** · 2026-12-05 · Ajusta D-082; resolve Q-012
- O autor enviou a arte oficial: uma **foto da fachada iluminada** (PNG 1536×1024, fundo cinza com brilho — não é arquivo com fundo transparente). Usá-la direto nas telas (fundo creme) ficaria ruim; por isso o **contorno do monograma foi extraído da foto** (região do símbolo, linha de contorno → máscara da faixa → contorno suavizado) e virou um **vetor** (`docs/identidade/monograma.svg`), nítido em qualquer tamanho. A foto original fica guardada em `docs/identidade/logo-oficial-fachada.png`.
- O desenho antigo (aproximação do "V") deu lugar ao monograma oficial: faixa contínua em forma de "V"/coração com duas alças.
- **Tipografia do nome** seguindo a arte: "VIENE" em letras **finas sem serifa** (Montserrat 300, espaçamento largo) e "ODONTOLOGIA & SAÚDE" fino e espaçado — antes "VIENE" usava a serifa Cormorant. Os títulos das telas continuam em Cormorant (D-082). Cores mantidas (monograma caramelo, nome marrom), porque a arte é para fundo escuro/iluminado.
- **Favicon** novo com o monograma (`favicon.svg` + `favicon.ico`).
- Vale em todas as telas que usam o componente da marca (login, 2FA, recuperar/trocar senha, cadastro público, documento e o menu do sistema). O PDF da ficha continua com a marca em texto (mudar o modelo do documento assinado fica para a Fase 6, se o autor quiser).
- Se um dia houver o arquivo vetorial original (designer), basta trocar o `path` do componente.

**D-135 — Respostas às dúvidas Q-019 e Q-021** · 2026-12-05 · Fase 6; D-131
- **Q-019 (assinatura do procedimento)**: o autor escolheu a opção (c) com ênfase: "o fluxo correto e natural é que paciente e profissional assinem na hora"; o **link** para o paciente assinar depois é só **alternativa** para quando realmente não der para fazer na hora. Na tela, o padrão é assinar juntos, no mesmo aparelho, logo após o registro; o link aparece como opção secundária, e o procedimento fica "aguardando assinatura do paciente" até ser usado.
- **Q-021 (permissão de estorno)**: mantida a **tabela própria** `configuracao_permissao_financeira` (só `CREATE`, guarda o histórico de quem ligou/desligou) — sem `ALTER`.

**D-136 — Fase 6A: assinatura do paciente no registro de procedimento, na hora** · 2026-12-05 · Detalha D-090, D-102, D-116, D-121, D-135
- **Plano da Fase 6** (em etapas): **6A** paciente assina o procedimento na hora, junto do profissional (esta); **6B** link para o paciente assinar depois — só alternativa (D-135); **6C** entrega e reenvio do PDF; **6D** ZapSign de verdade e ICP-Brasil do profissional (dependem do autor).
- **Quando**: todo registro de atendimento **com procedimentos** pede a assinatura do paciente; sem procedimentos (ex.: psicologia, só evolução) não pede. Logo depois de registrar, a tela abre **"Assinatura do paciente"**: o profissional entrega o aparelho, o paciente confere os procedimentos e assina (**desenho** ou **nome digitado**, a mesma do cadastro) com a declaração "Declaro que os procedimentos descritos acima foram realizados nesta data e que recebi as explicações e orientações do profissional". Se não der na hora, "Assinar depois": o registro fica **"Aguardando assinatura do paciente"** e o botão "Paciente assinar agora" aparece no histórico (o link entra na 6B).
- **Quem assina**: o paciente; se for **menor de idade** na data, o **responsável legal** cadastrado (o pré-cadastro já exige responsável para menor — LGPD art. 14). Nome digitado tem de ser o nome completo de quem assina.
- **Quem colhe**: só o **profissional autor** do registro, ainda com acesso ao paciente (vínculo ou emergência), na sessão dele. **Identidade** = assinatura presencial diante do profissional, na sessão autenticada dele (fica na trilha de evidências). ADMIN/MASTER/DEV não colhem.
- **Assinatura do profissional**: é o próprio registro do atendimento (gravado na sessão autenticada dele, com hash — D-121); o PDF mostra "registrado e assinado eletronicamente por … (CRO …) em …" e o hash do registro. Certificado ICP-Brasil fica para a 6D.
- **PDF "Registro de procedimento"** (Thymeleaf → openhtmltopdf): paciente, profissional e registro no conselho, data do atendimento, **procedimentos** (categoria, descrição, dente/região se a área usa), assinatura do profissional, declaração e assinatura do paciente, trilha de evidências (identidade, data/hora, IP, aparelho, ids, hash do conteúdo). **Não leva as anotações clínicas** (queixa, evolução, conduta, encaminhamento) — o paciente assina o que foi feito; as anotações ficam no prontuário (e o paciente pode pedi-las pelo direito de acesso).
- **Guarda**: mesmo esquema da ficha (D-102) — PDF cifrado no storage, `documento` (tipo novo `REGISTRO_PROCEDIMENTO`) + `assinatura` + tabela nova `assinatura_registro_atendimento` (V33, só `CREATE`, somente inclusão, **uma por registro** → segunda assinatura = 409). Auditoria `REGISTRO_ASSINADO_PACIENTE` e `REGISTRO_PDF_BAIXADO`.
- **Depois de assinar**: o paciente (ou o responsável) recebe por e-mail o **link de download** com pedido de CPF (D-094) — o mesmo da ficha, com texto próprio ("registro do seu atendimento"); sem e-mail, a recepção entrega pela aba **Documentos** (o documento aparece lá como "Registro de procedimento assinado"). O profissional baixa o PDF no histórico do prontuário ("Baixar PDF").
- **API**: `POST /api/v1/registros-atendimento/{id}/assinatura-paciente` (`assinatura` + `declaracao`), `GET /api/v1/registros-atendimento/{id}/pdf`; o prontuário passa a dizer, por registro, se pede assinatura e quem assinou.

**D-137 — Fase 6B: link para o paciente assinar o procedimento depois (alternativa)** · 2026-12-05 · Detalha D-094, D-135, D-136
- **Só alternativa** (D-135): no registro "Aguardando assinatura do paciente", o profissional autor pode, além de "Paciente assinar agora", gerar um **link de uso único** — **"Enviar por e-mail"** (a quem assina: o paciente, ou o responsável se menor) ou **"Mostrar QR code"** para o paciente ler no próprio celular. Gerar outro link **cancela** o anterior. Vale o mesmo prazo da entrega de documentos (**7 dias**, `clinicaviene.entrega-documento.validade`).
- **Página pública `/assinar#<token>`**: pede o **CPF de quem assina** (paciente; se menor ou sem CPF, o responsável) — **5 CPFs errados bloqueiam** o link (mesmo limite da entrega, D-094), com o limite por IP das rotas públicas. Com o CPF certo, mostra **só os procedimentos** (sem anotações clínicas), quem assina e a declaração; o paciente assina (desenho ou nome digitado). Gravação igual à da assinatura na hora (mesmo PDF, mesma guarda, um por registro); depois o link fica **usado**.
- **Evidências**: "Assinatura remota pelo link de uso único enviado ao e-mail … (ou mostrado na tela pelo profissional); CPF de quem assinou conferido", mais IP, aparelho, data/hora e hashes, como na hora.
- **Tabela** `pedido_assinatura_registro` (V34, só `CREATE`): só o **hash** do token, quem gerou, quando expira, e-mail (mascarado) que recebeu, tentativas de CPF, usado/cancelado. Auditoria `ASSINATURA_LINK_GERADO`, `ASSINATURA_LINK_ABERTO`, `ASSINATURA_LINK_CPF_INCORRETO` e a própria `REGISTRO_ASSINADO_PACIENTE` (sem usuário, "pelo link").
- **E-mail** do link sem dado de saúde (só "falta a sua assinatura no registro do atendimento" + link); a página pede o CPF. O download público do PDF passa a dar nome conforme o tipo (ficha ou registro de procedimento) e a página `/documento` diz "Seu documento assinado".
- **API**: `POST /api/v1/registros-atendimento/{id}/link-assinatura` (`enviarEmail`); públicas `POST /api/v1/publico/assinaturas-procedimento/resumo` e `/assinar` (token no cabeçalho `X-Assinatura-Procedimento`, CPF no corpo). Também ficou a regra de permissão antes da busca: quem não é profissional recebe 403 sem saber se o registro existe.

**D-138 — `docs/Integridade.md`: mapa de conformidade (LGPD e normas da saúde)** · 2026-12-05
- Pedido do autor: um arquivo que registre todos os pontos em que o sistema segue a LGPD e a lei, com o porquê de cada decisão, para dar segurança jurídica à clínica. Criado `docs/Integridade.md`: normas de referência, bases legais, princípios, quem acessa o quê, integridade e prova, assinatura eletrônica, segurança técnica, auditoria, comunicações, direitos do titular, pendências com o advogado e o que está em discussão.
- Passa a ser leitura obrigatória e de **atualização obrigatória** (CLAUDE.md) sempre que mudar quem acessa dados, como são guardados, o que é auditado ou o que sai da clínica. As referências legais são um levantamento técnico e precisam da validação do advogado.

**D-139 — MASTER continua sem acesso ao conteúdo clínico; profissional sem o PDF com contatos** · 2026-12-05 · Confirma D-088; detalha D-118, D-136
- **Pedido**: a dona da clínica (MASTER) queria ver os prontuários. Ela **não é dentista** nem profissional de saúde. Decisão do autor: "vamos seguir o mais legalmente correto".
- **Por que não**: a base legal do prontuário é a tutela da saúde, que a LGPD admite "exclusivamente em procedimento realizado por profissionais de saúde" (art. 11, II, "f"). Ler conteúdo clínico sem atender o paciente fere a **necessidade** (art. 6º, III) e o **sigilo profissional** (Código de Ética Odontológica). A clínica é a controladora dos dados, mas isso não dá a quem a administra o direito de ler o conteúdo. ⚖️
- **Nem por emergência**: o acesso de emergência existe para **prestar atendimento** (D-007). Quem não atende não tem a urgência que o justifica, então o MASTER continua fora dele.
- **Defesa da clínica num processo** (exercício regular de direitos, art. 7º, VI, e art. 11, II, "d"): é caso a caso, conduzido pelo advogado. A cópia controlada sai pelo fluxo de pedidos (Q-017), não por uma tela de leitura do MASTER.
- **Auditoria**: segue registrando toda leitura e alteração de dado de saúde, por qualquer perfil.
- **Psicologia e o dever de comunicar autoridades**: os deveres legais de comunicação (ex.: maus-tratos a criança ou adolescente — ECA, art. 13; violência contra pessoa idosa — Estatuto da Pessoa Idosa) e a quebra de sigilo prevista no Código de Ética do Psicólogo (restrita ao estritamente necessário) cabem ao **próprio profissional**, que já tem acesso ao registro. Não justificam que a dona leia a sessão. ⚖️
- **Emergência na psicologia**: continua sendo só entre psicólogos, nas áreas configuradas para isso. O exemplo vem com emergência desligada; ligar depende do advogado (Q-015).
- **Ficha de saúde e prontuário sem os contatos para o profissional** (aprovado pelo autor): na tela ele já via só o nome e as respostas. Agora também vê a **idade**, que é dado clínico útil. **Saíram** os downloads do **PDF da ficha** e do **PDF do registro de procedimento** para o profissional, porque o documento assinado traz CPF, endereço e contatos e não pode ser alterado. Os PDFs continuam com a **recepção**, para entregar ao paciente pela aba Documentos (D-104). Fundamento: necessidade (art. 6º, III). Os endpoints `GET /api/v1/fichas-saude/{id}/pdf` e `GET /api/v1/registros-atendimento/{id}/pdf` foram removidos.

**D-140 — Profissional envia à recepção os procedimentos do atendimento, com valor opcional** · 2026-12-05 · Detalha D-121, D-128
- **Pedido do autor**: na consulta, depois da chegada do paciente (quando o profissional é avisado e o vínculo nasce), ele envia à recepção o procedimento e a descrição, vindos do prontuário, e opcionalmente o valor de cada um.
- **Como funciona**: em cada registro de atendimento **com procedimentos**, o profissional autor tem **"Enviar à recepção"**. Os procedimentos vêm do registro, com categoria e descrição, e **não podem ser editados**. Cada um tem um campo de **valor opcional**. Um envio por registro: o segundo é recusado com 409.
- **O que vai**: só **categoria, descrição e o valor**, mais o nome do paciente no aviso. **Não vão** dente/região nem as anotações clínicas (queixa, evolução, conduta) — necessidade, LGPD art. 6º, III.
- **Recepção e MASTER**: recebem **aviso na hora** ("… enviou os procedimentos de … para orçamento"), e o "Ver" abre a ficha do paciente. Na aba **Orçamentos** aparece **"Pedidos dos profissionais"**, com os valores sugeridos já preenchidos. A recepção completa os que faltarem e **"Criar orçamento"** gera um orçamento **aberto** com os itens, no nome do profissional, que segue o fluxo normal de desconto, aprovação e fechamento (D-128). O pedido fica **atendido**, ligado ao orçamento.
- **Tabelas** (V35, só `CREATE`): `pedido_orcamento` (um por registro; pendente ou atendido) e `item_pedido_orcamento` (somente inclusão; valor sugerido opcional, maior que zero). Auditoria `PEDIDO_ORCAMENTO_ENVIADO`, `PEDIDOS_ORCAMENTO_CONSULTADOS` e `PEDIDO_ORCAMENTO_ATENDIDO`.
- **API**:
  - `POST /api/v1/registros-atendimento/{id}/pedido-orcamento` (`valores` na ordem dos procedimentos; só o profissional autor);
  - `GET /api/v1/pacientes/{id}/pedidos-orcamento` e `POST /api/v1/pedidos-orcamento/{id}/orcamento` (`valores` finais; recepção e MASTER).

**D-141 — Fase 6C: histórico e cancelamento dos links de download** · 2026-12-08 · Detalha D-094, D-102, D-104
- **O que já existia** (e por isso a 6C ficou pequena): a entrega segura por e-mail já era o link de uso limitado + CPF (D-094) — é o "link autenticado" do plano. **PDF com senha foi descartado**: o PDF nunca vai anexo (D-026), então não há o que proteger com senha; a senha ainda teria de ser enviada por outro canal. A interface `ProvedorAssinatura` com o provedor interno existe desde a Fase 2 (D-102) e é usada pela ficha e pelo registro de procedimento — falta só ligar a ZapSign (6D).
- **Histórico dos links**: na aba **Documentos**, cada documento tem "Ver links gerados": quando o link foi gerado, até quando vale, downloads usados (de 5), CPFs errados e a situação — **ativo, expirado, limite de downloads atingido, bloqueado por CPF errado ou cancelado** (calculada na consulta). Só metadados: nem o token (só o hash existe) nem o conteúdo do documento. Recepção e MASTER (D-088).
- **Cancelar um link ainda válido**, com motivo obrigatório (ex.: enviado ao e-mail errado, QR mostrado a quem não devia). Depois disso o link responde como **inválido** (a mesma mensagem de link expirado — não revela que existiu); para entregar o documento, gera-se outro. Link que já não vale não pode ser cancelado. O link fica travado durante o cancelamento (cancelar e baixar ao mesmo tempo não se cruzam). Fundamento: segurança e prevenção (LGPD art. 6º, VII e VIII; art. 46).
- **Guarda**: tabela nova `cancelamento_entrega_documento` (V36, só `CREATE`, somente inclusão, um por link) em vez de coluna na `entrega_documento` — sem `ALTER` (D-047), como na Q-021. Auditoria `DOCUMENTO_LINK_CANCELADO` (com o motivo). O histórico não é auditado (só metadados, como a lista de documentos).
- **API**: `GET /api/v1/pacientes/{id}/documentos/{documentoId}/entregas` e `POST …/entregas/{entregaId}/cancelar` (`motivo`).
- Gerar um link novo **não** cancela os anteriores (paciente e responsável podem ter cada um o seu); quem quiser, cancela.

**D-142 — Financeiro: meus repasses do profissional, recibo do acerto, planilha do relatório e calculadora avulsa** · 2026-12-08 · Detalha D-129, D-131
- **Pedido do autor** (2026-12-08): seguir com as melhorias que tinham ficado anotadas na Fase 5.
- **Meus repasses** (menu do PROFISSIONAL): o profissional vê **só os próprios** repasses — total dos procedimentos, aguardando o paciente pagar, liberado, já recebido e a receber no próximo acerto —, a lista por paciente/procedimento (como o MASTER vê) e os acertos. O backend usa o id da sessão: não há parâmetro para pedir os de outro. Vê o nome do paciente porque foi ele quem atendeu e é o que identifica o repasse (necessidade, LGPD art. 6º, III); nada clínico. Consulta auditada (`REPASSES_CONSULTADOS`).
- **Recibo do acerto** em PDF (Thymeleaf → openhtmltopdf): profissional e registro no conselho, valor, data, quem registrou, observação, identificador e linha para a assinatura do profissional (recibo impresso). Gerado na hora a partir do acerto, que é somente inclusão — o mesmo acerto sempre dá o mesmo recibo, por isso não é guardado no storage. **Sem nomes de pacientes.** Baixam: o MASTER e o próprio profissional. Auditoria `ACERTO_RECIBO_EMITIDO`. Valor por extenso ficou de fora (pode entrar se a clínica pedir).
- **Planilha do relatório** (botão "Exportar planilha", só o MASTER): CSV para Excel/LibreOffice (separador ";", vírgula decimal, UTF-8 com BOM) com o resumo do período, os totais por forma, **cada lançamento** (data, recebimento/estorno, forma, valor) e os repasses por profissional. **Sem nomes de pacientes** — a contabilidade não precisa deles. Campos que começam com "=", "+", "-" ou "@" ganham um apóstrofo (contra injeção de fórmula). Auditoria `RELATORIO_FINANCEIRO_EXPORTADO`. PDF do relatório não foi feito: a planilha atende à contabilidade; fica para se pedirem.
- **Calculadora avulsa** (menu "Calculadora", recepção e MASTER): simula um valor qualquer com as taxas vigentes hoje, sem criar orçamento (usa a API da D-129). Aceita "1.250,50", "1250,5" ou "1250.50".
- **API**: `GET /api/v1/financeiro/meus-repasses`, `GET /api/v1/financeiro/acertos/{id}/recibo`, `GET /api/v1/financeiro/relatorio/planilha?inicio&fim`. Sem migration.


**D-143 — Formatação do backend pelo CI e `spotless:check` ligado** · 2026-12-08 · Conclui D-063
- **Pedido do autor** (2026-12-08): formatar o backend e ligar a verificação no CI — "pode ser feito pelo próprio CI", já que o PC do trabalho não tem Java.
- **Como foi**: workflow manual **"Formatar backend"** (`.github/workflows/formatar.yml`, `workflow_dispatch`) roda `./mvnw spotless:apply`, confere com `spotless:check` e commita `style: aplica formatação palantir` na `main` como `github-actions[bot]` (`125aac7`, 231 arquivos). Versão do formatador fixada (`palantir-java-format` 2.103.0) para a formatação não mudar sozinha entre builds.
- **Diferença da D-063**: ela previa formatar e ligar o check no mesmo push. Pelo CI ficaram dois commits seguidos (o do robô e o que liga o check), porque o commit feito com o `GITHUB_TOKEN` não dispara o CI — o CI do commit seguinte é que confere tudo. Entre os dois, nada mudou além da formatação.
- **Agora**: `spotless:check` roda na fase `validate` de todo build (CI, imagem Docker, `./mvnw verify` local). Código fora do padrão derruba o CI: rodar `./mvnw spotless:apply` antes de commitar; sem Java, rodar o workflow "Formatar backend" (`gh workflow run formatar.yml`) e dar `git pull` depois.

**D-144 — Discussões da sessão de 2026-12-08** · 2026-12-08 · Registra o caminho das D-141 a D-143
- **Retomada**: o autor tinha continuado em casa (05/12: D-134 a D-140) e, de volta ao PC do trabalho, pediu para "mapear as alterações já feitas e onde a gente tá agora pra planejarmos os próximos passos", lembrando que "esse pc não tem ambientes de teste". O Claude listou os 8 commits de casa (todos com CI verde), notou o "Onde paramos" do CHECKLIST desatualizado e propôs 4 caminhos: fechar a Fase 6, melhorias do financeiro, Fase 7 e o Spotless.
- **Decisão do autor**: "vamos seguir todos esses próximos passos exceto o 3 (Fase 7, por ora)". A Fase 7 (gateway/boleto, SMS/WhatsApp, chatbot) fica para depois.
- **Testes nesta máquina**: sem Java/Docker, o backend e o E2E rodaram só no CI; o frontend (lint, Prettier, Vitest, build) rodou localmente, porque o Node está instalado. Nada foi dado como aprovado antes do CI verde.
- **Achados no caminho**: a 6C era menor do que o checklist sugeria (a `ProvedorAssinatura` e o link + CPF já existiam desde a Fase 2; PDF com senha descartado — D-141). O commit da 6C cortou por engano o título da D-055 neste arquivo; corrigido no commit seguinte. O job Docker falhou uma vez por limite de downloads do Maven Central (429) e passou ao rodar de novo.

**D-055 — `docs/DUVIDAS.md` para dúvidas abertas** · 2026-11-26
Dúvidas que surgirem com o autor ausente vão para `docs/DUVIDAS.md`; depois de discutidas, viram decisão em `DECISOES.md` e saem de lá.

## ❌ Recusadas

**R-001 — "Simular" execução de testes** · 2026-11-26
Motivo: um teste "simulado" é um resultado inventado. Testes só contam quando executados (localmente com JDK/Docker ou no CI).

**R-002 — Prontuário vinculado a um único profissional** · 2026-11-26 · Substituída por D-004.

**R-003 — Enums com `EnumType.ORDINAL`** · 2026-11-26 · Substituída por D-019.

**R-004 — 1 pagamento por procedimento (FK única)** · 2026-11-26 · Substituída por D-017.

**R-005 — Somar a taxa "por cima" como padrão** · 2026-11-26 · Substituída por D-010 (continua disponível como modo opcional).

**R-006 — Taxa única para "crédito 2x ou mais"** · 2026-11-26 · Substituída por D-014.

**R-007 — Enviar documentos clínicos como anexo comum por e-mail** · 2026-11-26 · Substituída por D-026.

**R-008 — Perfil DEV com acesso total a dados de pacientes em produção** · 2026-11-26 · Substituída por D-003.

**R-009 — Exigir confirmação por e-mail/SMS de todos os pacientes para concluir cadastro** · 2026-11-26 · Substituída por D-028.

**R-010 — Link de cadastro genérico (não vinculado a pré-cadastro)** · 2026-11-26 · Substituída por D-009.

**R-011 — Guardar refresh token em texto puro e URL pública de documento** · 2026-11-26
Motivo: vazamento do banco exporia sessões e documentos. Guardar hash do token e chave de storage privado.

**R-012 — Hash SHA-256 puro do CPF** · 2026-11-26 · Substituída por D-052 (HMAC com chave secreta).
Motivo: espaço de ~10⁹ CPFs é quebrável por força bruta em pouco tempo.

**R-013 — Criar extensões do Postgres por script de init do Docker** · 2026-11-26 · Substituída por D-050.
Motivo: só valeria no container de dev; produção e testes ficariam sem a extensão.

**R-014 — Imagens Docker com tag `latest`** · 2026-11-26 · Substituída por D-050.

**R-015 — Camadas no topo do projeto (um `controller/`, `service/`, `repository/` para o sistema todo)** · 2026-11-26 · Recusada inicialmente em favor da D-077; **revertida pelo autor: passou a ser a D-078**.
Motivo: perderia a verificação de limites entre módulos (D-002) e a garantia estrutural de que dados de saúde só são acessados pelos serviços que auditam.

---

**R-016 — Aprovação prévia (MASTER + profissional responsável) para o acesso de emergência** · 2026-12-01
Recusada em favor da conferência posterior (D-125): a espera por aprovação travaria o atendimento justamente na urgência; o controle fica no aviso imediato a todos, no registro de cada uso e na conferência obrigatória do MASTER. Para casos planejáveis existe o vínculo/transferência com motivo.

## ⏳ A confirmar

**D-012 — Base do repasse ao profissional** · ~~A CONFIRMAR~~ → decidida em 2026-12-04: valor cheio do procedimento (D-126) · 2026-11-26
Regra: `valorProfissional = valorProcedimento (cheio) × %profissional`, independente de desconto e taxa. Consequência: **a clínica arca integralmente com o desconto**. Com a decisão do autor (D-126), ficou fixa — a opção configurável `BASE_REPASSE` não foi implementada. Aplicada nos repasses (D-131).

**D-035 — Momento do repasse em pagamentos parcelados próprios (boleto/carnê)** · A CONFIRMAR (o autor vai ver como a clínica faz — Q-018; implementado configurável — D-126, D-131)
Repasse integral na contratação ou proporcional às parcelas recebidas? O que acontece em inadimplência? Implementado: `CONFORME_PAGAMENTO` (padrão; atraso não libera repasse) ou `NA_CONTRATACAO`, escolhido em Configurações → Financeiro.

**D-015 — Provedor da maquininha e tabela real de taxas** · A CONFIRMAR
Seed atual usa tabela pública da InfinitePay (até R$ 20 mil/mês, Visa/Master, 26/11/2026) apenas como referência ("carregar exemplo"). Quando a clínica informar a tabela real, basta cadastrar novas vigências em Configurações → Financeiro (D-126); pagamentos antigos mantêm o snapshot.

**D-036 — Tarifa do boleto e juros do carnê próprio** · A CONFIRMAR
Seed: boleto 5% (valor legado), juros 0% a.m. No carnê, a taxa do boleto à vista vale para cada boleto e juros acima de 0% usam a tabela Price (D-129). A geração do boleto em si (banco/gateway) fica para a Fase 7 (D-130; o autor concordou em 2026-12-04).

**D-016 — Plataforma de assinatura (Clicksign, ZapSign, D4Sign, outra)** · ~~A CONFIRMAR~~ → decidida em 2026-11-27: **ZapSign** (D-090)
Critérios: custo por documento, API, assinatura presencial em tablet, pacote de evidências, aceitação de ICP-Brasil.

**D-037 — Aquisição de tablet para a recepção** · A CONFIRMAR

**D-038 — Limite de desconto sem aprovação do MASTER** · ~~A CONFIRMAR~~ → configurável só por MASTER/DEV, inicial 10% (D-126)

**D-039 — Prazo de validade da anamnese** · ~~A CONFIRMAR~~ → 12 meses, configurável (D-092)

**D-040 — Prazo de retenção do prontuário e política de retenção dos demais dados** · A CONFIRMAR com advogado
Incluir na política (anotado em 2026-11-30): **solicitações de MASTER recusadas/canceladas** guardam nome, CPF cifrado e e-mail indefinidamente (D-114/D-117) — definir prazo e limpeza/anonimização por job quando a política existir.

**D-041 — Hospedagem (provedor, região) e backups** · A CONFIRMAR

**D-060 — Storage de produção (documentos)** · A CONFIRMAR · 2026-11-26 · decidir junto da D-041
Definido mais para o fim do projeto, após levantamento de custos: volume estimado de documentos, preço de armazenamento e de transferência, backup, e hospedagem no Brasil (LGPD). Qualquer opção precisa ser S3 compatível (o código usa o AWS SDK S3 com endpoint configurável — D-056).

**D-042 — Ações permitidas ao chatbot da recepção** · A CONFIRMAR (discutir quando chegar a fase)

**D-043 — Biblioteca de UI** · ~~A CONFIRMAR~~ → decidida em 2026-11-26 (ver Aceitas: hoje Angular Material — D-084 — e calendário próprio — D-085).

**D-048 — Como carregar dados de configuração reais (seeds) em produção** · A CONFIRMAR · 2026-11-26 · **Parte do primeiro usuário decidida em 2026-11-26** (ver Aceitas: inicializador cria o DEV). Taxas e repasses decididos em 2026-12-04 (botão "carregar exemplo" — D-126); anamnese e termos já seguem o mesmo modelo (D-089).
A D-047 só permite `INSERT` de dados fictícios em testes, mas o sistema precisa de configurações iniciais reais: taxas (§8.5), repasses (§8.6), modelo de anamnese, termos LGPD e o primeiro usuário MASTER. Opções: (a) migration de `INSERT` específica, aprovada caso a caso; (b) cadastro pela tela de configurações/endpoint administrativo, sem seed no banco; (c) inicializador na aplicação (ex.: `ApplicationRunner`) idempotente. Decidir antes da Fase 1 (primeiro usuário) e da Fase 5 (taxas/repasses).

**D-056 — Storage S3 local (substituto do MinIO)** · ~~A CONFIRMAR~~ → decidida em 2026-11-26 (ver Aceitas: SeaweedFS em dev/teste; produção em D-060).
A imagem oficial `minio/minio` não está mais disponível no Docker Hub nem no Quay (verificado em 26/11/2026). O compose de dev ficou **sem** storage por enquanto (só será necessário na Fase 2 — PDFs). Opções: SeaweedFS, Garage, RustFS, LocalStack (S3), ou fixar uma imagem MinIO antiga de terceiros. O código usará o AWS SDK S3 (compatível com qualquer uma). Ver `docs/DUVIDAS.md`.

**D-070 — Impactos da clínica multiprofissional nas próximas fases** · A CONFIRMAR · 2026-11-26
- Categorias de procedimento e percentuais de repasse por área (a lista atual da §8.6 é só de odontologia).
- Modelos de anamnese por área.
- Campos do prontuário por área (ex.: "dente/região" só em odontologia).
- Prazos de retenção e regras de assinatura que variam por conselho (CFO, CFP, CFM…).
- **Psicologia**: regras próprias de sigilo e registro documental (Resoluções CFP 01/2009 e 06/2019); avaliar se o acesso de emergência (D-007) pode abrir prontuário psicológico. Validar com advogado.

**D-083 — Licença do PrimeNG** · ~~A CONFIRMAR~~ → decidida em 2026-11-26 (ver Aceitas: D-084).