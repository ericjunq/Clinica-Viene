# ClinicaViene — Checklist

> Atualizar a cada alteração. Legenda: `[ ]` pendente · `[~]` em andamento · `[x]` concluído
> Item concluído sem testes executados: marcar `[~]` e anotar **"testes pendentes de execução"**.
> Desenvolvimento direto na `main` (D-058). Itens antigos citam a branch em que foram feitos.

## ▶ Onde paramos / próximo passo (atualizado em 2026-12-08)
Estado: **Fases 0–5 concluídas** (a Fase 5 aguarda só as confirmações da clínica — Q-020), com CI verde até `ca91827`. A Fase 2 aguarda só itens do autor (revisão dos textos, ZapSign).

**Em andamento: Fase 6 — Documentos e assinaturas** (D-135 a D-141): 6A (assinatura do procedimento na hora), 6B (link para assinar depois, só alternativa), MASTER sem acesso clínico e profissional sem o PDF com contatos (D-139), envio dos procedimentos à recepção para orçamento (D-140) — todos com CI verde; **6C** (histórico e cancelamento dos links de download — D-141) com CI verde (`86d74fe`). Fica para o autor a 6D (ZapSign real e ICP-Brasil do profissional).

**Sessão de 2026-12-08 (PC do trabalho, sem Java/Docker — o backend e o E2E rodam no CI)** — tudo com CI verde: 6C (D-141, `86d74fe`); melhorias do financeiro — meus repasses do profissional, recibo do acerto, planilha do relatório e calculadora avulsa (D-142, `f34e41b`); backend formatado pelo CI e `spotless:check` ligado (D-143, `ca91827`). A Fase 7 (integrações) fica para depois, por decisão do autor (D-144).

**Próximo passo**: a Fase 6 só depende do autor (6D: ZapSign real e ICP-Brasil); a Fase 5, das confirmações da clínica (Q-020). A Fase 7 aguarda o autor liberar. **Formatação**: o build agora falha com código fora do padrão — `./mvnw spotless:apply` antes de commitar ou, sem Java, `gh workflow run formatar.yml` e `git pull`.

**Para continuar em outra máquina:** ler `CLAUDE.md` e `docs/` (CONTEXTO, DECISOES, CHECKLIST, DUVIDAS); perguntar o ambiente da sessão (completo ou só código). Numa das máquinas do autor não há Java/Docker: lá o backend é testado pelo CI (GitHub Actions) e o frontend roda local (`npm test`, `npm run lint`, `npx ng build`); outra máquina tem o ambiente completo. Rodando `./mvnw verify` localmente com o `.env` de dev (que liga o Swagger), use `OPENAPI_HABILITADO=false ./mvnw verify` — senão o `SecurityConfigIT.openApiDesligadoPorPadrao` falha (no CI não há `.env`). E2E local sem mexer no ambiente de dev: outro projeto do compose (`docker compose -p cv-e2e --env-file <env descartável com outras portas> --profile app up -d --build`) e `E2E_URL=http://localhost:<porta> npx playwright test`. No Windows com `core.autocrlf=true`, o `npm run format:check` acusa todos os arquivos por causa do CRLF — conferir com `npx prettier --check --end-of-line auto …` (no CI, Linux, vale o check normal). Depois de cada push, acompanhar o CI (`gh run watch`).

## Pendências em aberto (resumo — atualizado em 2026-12-04)
Itens que ficaram para depois, com o motivo. O detalhe fica na fase de origem.

**Dependem do autor**
- [ ] Revisão da ficha de saúde (dentista) e dos termos (advogado) — arquivo enviado: `Revisao-ficha-de-saude-e-termos` (PDF/DOCX) (D-089)
- [ ] Dados da clínica para os termos: razão social, CNPJ, endereço, encarregado de dados (DPO), prazo de guarda do prontuário (D-040)
- [ ] Ligar a ZapSign ao fluxo da ficha e testar com documento real — quando o projeto estiver avançado (plano gratuito: 3 documentos/mês) (D-103)
- [x] Logo oficial: monograma extraído da foto da fachada e vetorizado, nome em letras finas como na arte, favicon novo (D-134) — Vitest **145**, lint, build, conferido em tela (login, computador e celular) — **CI verde** (`ca17cb7`)
- [ ] Financeiro com a clínica: tabela real de taxas do provedor (D-015), tarifa do boleto e juros do carnê (D-036), momento do repasse no carnê (Q-018/D-035), regra do adiantamento no carnê (D-126) — hoje tudo configurável, com valores de referência
- [x] Q-019 respondida: assinam juntos na hora; link para o paciente só como alternativa (D-135)
- [x] Q-021 respondida: mantida a tabela própria (D-135)
- [ ] Decisões A CONFIRMAR das próximas fases: hospedagem e backups (D-041), storage de produção (D-060), retenção (D-040), tablet da recepção (D-037), impactos multiprofissionais (D-070)

**Técnicas**
- [x] Formatar o backend (Spotless/palantir) e ligar `spotless:check` no CI (D-063, D-143) — formatado pelo workflow "Formatar backend" (`125aac7`); check ligado na fase `validate` — **CI verde** (`ca91827`)
- [ ] Fonte completa no PDF da ficha (hoje caracteres fora do português, como emoji, saem como `#`) — só se fizer falta (D-102)
- [x] E2E instável (falhou em `c564152`, `69a330a`, `1b75b1e`): reproduzido localmente — a busca de pacientes era digitada enquanto a tela recém-aberta ainda era montada e o texto se perdia; o teste agora espera a navegação e repete a busca até achar o paciente — **5 E2E passaram localmente** (ambiente isolado)
- [x] E2E intermitente (`007c2c2`, `77b8415`, `7a5c64c`): **causa encontrada** reproduzindo com o navegador em UTC (como no runner do CI) — o teste preenchia o dia da agenda no instante em que a tela abria, o Angular montava o campo de novo e voltava para "hoje"; a consulta ia para hoje às 9h (às vezes já passado → "horário que já passou"). Correção no teste: `irParaDia` preenche e espera as colunas mostrarem o dia, repetindo se o valor se perder — **E2E verde 2× em UTC e 1× no fuso local** — **CI verde** (`eeb1e0d`)
- [ ] Teste unitário `auth.service.spec.ts` (renovação concorrente, sensível a tempo) falha de vez em quando ao rodar a suíte inteira localmente; passa sozinho e no CI — investigar se aparecer no CI
- [ ] E2E do botão "Abrir neste aparelho" (encerra a sessão da recepção e abre o quiosque) — o E2E atual abre o link do convite direto (D-104)

## Fase 0 — Fundação do repositório
Feita inicialmente em branches empilhadas (D-054), integradas na `main` por fast-forward em 2026-11-26. Daqui em diante, tudo direto na `main` (D-058).

- [x] Gerar projeto no Spring Initializr e subir para o GitHub (commit inicial na `main`)
- [x] Adicionar `CLAUDE.md`, `docs/`, `.claude/settings.json` ao repositório — branch `docs-fundacao-projeto`
- [x] Registrar decisões da Fase 0 (D-043, D-044, D-046, D-047, D-049 a D-055) e criar `docs/DUVIDAS.md` — branch `docs-fundacao-projeto`
- [x] Mover projeto Spring para `backend/` + `.gitignore` geral na raiz — branch `backend-estrutura-monorepo`
- [x] Spring Modulith 2.2.0 GA; remover `thymeleaf-extras-springsecurity6` (D-049, D-051) — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
- [x] Dependências manuais no `pom.xml` (Actuator, springdoc, MapStruct, openhtmltopdf, ZXing, AWS SDK S3, Bucket4j, REST Assured, ArchUnit, GreenMail) — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
  - Testcontainers MinIO **não** adicionado: imagens oficiais removidas (D-056). Storage será testado com SeaweedFS via `GenericContainer`.
- [x] Lombok: `lombok.config`, ordem dos annotation processors, teste ArchUnit das regras (`EntidadesLombokArchTest`) (D-051) — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
- [x] Plugins: JaCoCo, Spotless, Surefire (`*Test`) / Failsafe (`*IT`) — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
  - [x] Formatação aplicada pelo CI (`125aac7`) e `spotless:check` ligado no build (D-143) — **CI verde** (`ca91827`)
  - [ ] Metas de cobertura JaCoCo por módulo quando os módulos existirem
- [x] Flyway: `ddl-auto=validate`, migration `btree_gist`, tabela `event_publication` do Modulith; `db/testdata` só no perfil de teste (`MigracoesIT`) — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
- [x] ~~Teste de módulos (`ModulosTest` — `ApplicationModules.verify()`)~~ — removido pela D-078 — branch `backend-estrutura-monorepo` — **CI verde** (2026-11-26)
- [x] `compose.yaml` na raiz (Postgres 18.7-alpine, Mailpit, backend no profile `app`), `.env.example`, Dockerfile multi-stage do backend (D-050) — branch `docker-compose-base` — **CI verde**: compose validado e imagem construída (2026-11-26)
  - [ ] Validar localmente (máquina com Docker): `cp .env.example .env && docker compose up -d`, rodar o backend pela IDE, e `docker compose --profile app up -d --build`
- [~] Storage S3 local no compose: SeaweedFS `4.55` (`server -s3`, porta 8333 só em localhost) — D-056 — compose validado no CI; não executado localmente
- [x] CI: testes do backend (`./mvnw verify`) + relatórios de teste e cobertura; validação do `compose.yaml` e build da imagem do backend (sem publicar) — a cada push e em PR para `main` (D-046) — branch `ci-pipeline-inicial` — **CI verde**: 8 testes unitários + 3 de integração passaram (2026-11-26)
- [x] CI: lint do backend (Spotless — D-063, D-143) — **CI verde** (`ca91827`)
- [ ] CI: metas de cobertura e scan de dependências (conforme existirem)
- [x] Gerar frontend Angular 22.3 (`frontend/`, standalone, zoneless, SCSS, Vitest, sem SSR) + casca mínima — branch `frontend-projeto-angular` — testes unitários **executados localmente: 2 passaram** (`npm test -- --watch=false`) e `npm run build` ok (2026-11-26)
- [x] Dockerfile multi-stage do frontend (Node 24 → nginx sem root, proxy `/api/` → backend) + serviço `frontend` no compose (profile `app`) + proxy do `ng serve` — branch `frontend-projeto-angular` — **CI verde**: imagem construída (2026-11-26)
- [x] CI: job `frontend` (npm ci, Vitest, build) e build da imagem do frontend — branch `frontend-projeto-angular` — **CI verde** (2026-11-26)
- [x] Atualizar actions do CI para versões com Node 24 (checkout v7, setup-java v6, setup-node v7, upload-artifact v7) — branch `ci-atualiza-actions` — **CI verde**, sem avisos de depreciação (2026-11-26)
- [x] Lint do frontend (angular-eslint 22.8.0) + Prettier (`npm run lint`, `npm run format:check`) no job `frontend` do CI — branch `frontend-lint` — **executados localmente: lint ok, formatação ok, 2 testes passaram** (2026-11-26)
- [ ] Playwright (E2E) — configurar junto com a primeira tela real (login, Fase 1)
- [x] Identidade visual Viene (cores, Cormorant Garamond + Montserrat hospedadas localmente, logo, fundos) (D-082)
- [x] Licença do PrimeNG: trocado por **Angular Material** (MIT) — D-084; telas refeitas mantendo o visual (32 testes unitários passaram localmente)
- [ ] Logo oficial em SVG/PNG para substituir o monograma desenhado (D-082)
- [ ] **Tarefa manual do autor**: ruleset na `main` no GitHub bloqueando force push e exclusão (sem exigir PR — desenvolvimento direto na `main`, D-058/D-065)
- [x] Política de migrations registrada (D-047) — branch `docs-fundacao-projeto`
- [~] Renomear pacote para `br.com.clinicaviene` (groupId, artifactId `clinica-viene`, fixtures em `fixtures.lombok`) — D-062
- [~] Eventos do Modulith: `completion-mode=archive`, republicação ao reiniciar, `event_publication_archive` via Flyway (V3), init automático desligado — D-059
- [ ] Limpeza periódica de `event_publication_archive` (job agendado; definir prazo de retenção junto da D-040)
- [x] Pasta `docker/` dispensada: Dockerfiles em `backend/` e `frontend/`, compose na raiz (D-064)
- [ ] Decidir forma de carregar seeds de configuração real (D-048 — A CONFIRMAR)

- [x] README do projeto (raiz) e do frontend: visão geral, pré-requisitos, clonar, `.env`, como rodar, portas, testes, estrutura, segurança

## Fase 1 — Identidade, auditoria e login
Plano aprovado em 2026-11-26 (D-048, D-066 a D-076).

**1A. Base compartilhada**
- [x] Criptografia: `CampoCifradoConverter` + `Cifrador` (AES-256-GCM, chave versionada na AAD), `HashCpf` (HMAC-SHA256), validador `Cpf`; app não sobe sem as chaves; `.env` da raiz lido em dev — **CI verde** (26 testes unitários)
- [x] Problem Details (RFC 9457, inclusive 401/403 do Spring Security) + OpenAPI em `/api/v1` (desligado por padrão; `OPENAPI_HABILITADO=true` em dev) — **CI verde**
- [x] Spring Security base: tudo fechado por padrão, stateless, `@EnableMethodSecurity` (`SegurancaBaseIT`) — **CI verde**

**1B. Auditoria**
- [x] `audit_log` (V4) + trigger que rejeita `UPDATE`/`DELETE`/`TRUNCATE` (D-076) + `ServicoAuditoria` (`registrar` na transação da operação, `registrarIndependente` em transação própria) + IP real atrás do proxy (`AuditoriaIT`) — **CI verde**

**1C. Usuários**
- [x] `Usuario` (V5: CPF cifrado + `cpf_hash`, perfil, status ATIVO/INATIVO, área de atuação + registro profissional único, trocarSenha; CHECKs no banco) — D-061, D-068, D-069
- [x] Regras: DEV/MASTER criam ADMIN/PROFISSIONAL; DEV cria MASTER; MASTER cria MASTER; nenhum endpoint cria DEV; MASTER não gerencia DEV; DEV não desativa MASTER; ninguém altera o próprio status (D-067) — `RegrasDePerfil` + `ServicoUsuarios`; endpoints `/api/v1/usuarios` (testados via HTTP na 1D)
- [x] Política de senha (D-066) + Argon2id (D-074) + troca da própria senha — **CI verde**
- [x] Inicializador do DEV (D-048) — `DEV_INICIAL_*` — **CI verde**
- [x] Edição de dados do usuário e mudança de perfil (D-086): `PUT /usuarios/{id}`, `PATCH /usuarios/{id}/perfil`, tela com "Editar"; perfil passa a vir do banco a cada requisição — **CI verde**

**1D. Autenticação**
- [x] Sessões: JWT RS256 15 min (`JWT_CHAVE_PRIVADA`), token de renovação opaco (hash SHA-256) com rotação, fim absoluto de 12 h, reuso → revoga a cadeia (tolerância de 20 s para corrida entre abas → 409), logout (`ServicoSessoesIT`)
- [x] Login em 2 passos: `LoginService` (desafio), `DoisFatoresService`, `AuthController` (`/login`, `/2fa/cadastro`, `/2fa/confirmar`, `/2fa/verificar`, `/renovar`, `/logout`, `/eu`) + cookie `cv_renovacao` (D-071, D-079) — `AuthControllerIT` — **CI verde**
- [x] Status checado a cada requisição (`UsuarioJwtConverter`); desativar revoga sessões (D-068); troca de senha pendente → só rotas de troca de senha
- [x] Rate limit de login (Bucket4j: 20/IP, 5 falhas/CPF em 15 min → 429 + `Retry-After`) (D-079)
- [x] Limpeza periódica dos buckets ociosos do rate limit (a cada 15 min; Bucket4j com o relógio da aplicação) (D-087) — **CI verde**

**1E. 2FA**
- [x] TOTP (RFC 6238, janela ±1, anti-replay) + QR code (ZXing) + 10 códigos de recuperação (D-072, D-079)
- [x] Código 2FA por e-mail (`POST /auth/2fa/email`, método `EMAIL`) com regras de reenvio genéricas em `EnvioCodigoService` (espera 1/2/5/10 min, 5 envios, depois 1 h; 10 min de validade; 5 erros) (D-072, D-073) — `EnvioCodigoServiceIT`, `AuthControllerIT` — **CI verde**

**1F. Frontend**
- [x] Telas (hoje em Angular Material — D-084) de login, 2FA (cadastro com QR, códigos de recuperação, verificação por app/e-mail/recuperação com contagem para reenvio), troca de senha, recuperação de senha, usuários (lista, cadastro, ativar/desativar) (D-081) — **testes unitários executados localmente: 31 passaram**; lint e build ok
- [x] Interceptor de renovação automática + guards por sessão, troca de senha e perfil (D-081) — testados (Vitest)
- [x] Playwright + job E2E no CI (compose completo, `.env` descartável): primeiro acesso do DEV, senha errada, rota protegida (D-081) — **CI verde (3 testes no navegador)**
- [x] Build da imagem do backend com a imagem oficial `maven:3.10.2-eclipse-temurin-25-alpine` (sem baixar o Maven a cada build) (D-087) — **CI verde**

**1G. Recuperação de senha por e-mail** (opcional)
- [x] Recuperação de senha: `POST /auth/senha/recuperar` (resposta sempre igual) → código de 6 dígitos por e-mail → `POST /auth/senha/redefinir`; senha validada antes de gastar o código; derruba as sessões; 2FA continua exigido no login (D-073, D-080) — `AuthControllerIT` — **CI verde**; tela no frontend

- [x] Reorganizar backend em camadas na raiz (`controller/`, `service/`, `repository/`, `entity/`, `dto/`, `enums/`, `exceptions/`…) com nomes `XxxService`/`XxxController`/`XxxRepository` (D-078; substitui a D-077); `ModulosTest` removido — **CI verde**
- [x] `@RequiredArgsConstructor` nos services, controllers e componentes (D-051)

- [ ] Avaliar regras ArchUnit de acesso a dados de saúde (só o service do assunto usa o repository) — D-078, na Fase 2

**Testes da fase**
- [x] Matriz de autorização (cada perfil × cada endpoint) — `UsuarioControllerIT` para `/api/v1/usuarios` — **CI verde** (repetir para cada endpoint novo)
- [x] Cobertura mínima no build: 85% total, 80% em `service` e `auth` (D-087) — **CI verde**

## Fase 2 — Pacientes e anamnese
Plano aprovado em 2026-11-27 (D-088 a D-095).

**2A. Cadastro do paciente**
- [x] `IdUtils.novoId()` (UUID v7) como gerador padrão de ids, aplicado às entidades (D-095) — **CI verde**
- [x] `Paciente` (CPF cifrado + `cpf_hash` único parcial), `ResponsavelLegal` (CPF cifrado obrigatório), `PacienteVersao` (histórico cifrado, somente inclusão no banco) — V11 — **CI verde**
- [x] Regras de CPF (D-053): menor sem CPF → responsável com CPF; adulto sem CPF só com aprovação do MASTER + justificativa + auditoria; alerta de duplicidade (409 + confirmação) — **CI verde**
- [x] Pré-cadastro pela recepção; busca por CPF/nome/nascimento; edição de endereço/telefone/e-mail com versão auditada; nome/CPF/nascimento não editáveis (D-092) — `/api/v1/pacientes` — **CI verde**
- [x] Leitura de ficha cadastral auditada; matriz de autorização (ADMIN/MASTER sim; PROFISSIONAL/DEV não) — `PacienteServiceIT`, `PacienteControllerIT` — **CI verde**

**2B. Termos LGPD**
- [x] `TermoVersao` + `AceiteTermo` (D-075) + consentimentos opcionais revogáveis (D-093) + textos-exemplo (D-096) — backend (V12) — **CI verde**; tela do MASTER na 2G

**2C. Modelo de anamnese**
- [x] `ModeloAnamnese` versionado por área (tipos de pergunta, perguntas de alerta clínico, validação de respostas), exemplo odontológico completo (46 perguntas) (D-089, D-096) — backend (V13) — **CI verde**; tela do MASTER na 2G

**2D. Convite**
- [x] `ConviteCadastro` (token hash, uso único, um ativo por paciente; LINK 72 h com QR/e-mail e reenvio D-073; QUIOSQUE 2 h com documento conferido) (D-098) — backend (V14) — `ConviteServiceIT`, `ConviteControllerIT` — **CI verde**; telas na 2G

**2E. Fluxo público do paciente**
- [x] Backend: abrir convite, código no e-mail (LINK) ou sessão direta (QUIOSQUE), sessão de preenchimento de 2 h, formulário (pré-cadastro + anamnese vigente + termos vigentes), revisão completa da ficha (D-091, D-100) — V15 — `CadastroPublicoServiceIT`, `CadastroPublicoControllerIT` — **CI verde**
- [x] Frontend: tela pública `/cadastro#<token>` (código ou quiosque, seus dados, ficha de saúde, privacidade, conferir) — Vitest — **CI verde**
- [x] E2E do fluxo do paciente (Playwright) — junto da 2G (`cadastro-paciente.spec.ts`) — **CI verde**

- [x] Área da ficha de saúde escolhida no convite (D-101, Q-013) — coluna no CREATE da V14 — **CI verde**

**2F. Assinatura e documento**
- [x] `ProvedorAssinatura` + provedor interno (desenho/nome digitado + evidências) — `ProvedorAssinaturaInternoTest` — **CI verde**
- [x] Estrutura do adaptador ZapSign (`ZapSignClient`, desligado por padrão, limite de 10 MB) (D-103) — `ZapSignClientTest` — **CI verde**
- [ ] Ligar a ZapSign ao fluxo da ficha e testar com documento real (quando o projeto estiver avançado — plano gratuito: 3 documentos/mês) (D-090, D-103)
- [x] PDF (Thymeleaf → openhtmltopdf) + SHA-256 + storage S3 privado cifrado pela aplicação (SeaweedFS em dev/teste, contêiner nos testes — D-056, D-102) — `ArmazenamentoServiceIT`, `CifradorAesGcmTest` — **CI verde**
- [x] `FichaAnamnese`, `Documento`, `Assinatura` imutáveis (V16, banco rejeita UPDATE/DELETE), respostas e evidências cifradas; ao assinar grava dados conferidos (versão), decisões dos termos e encerra o convite (D-088, D-102) — `FichaAssinaturaServiceIT`, `CadastroPublicoControllerIT` — **CI verde**
- [ ] Leitura da ficha pelo profissional vinculado (Fase 4) (D-088)
- [x] Entrega do PDF por link + CPF (backend: e-mail com link `/documento#<token>`, 7 dias, 5 downloads, 5 CPFs errados bloqueiam; confere o hash ao baixar) (D-094) — **CI verde**
- [x] Frontend: passo de assinatura (desenho no quadro ou nome digitado + declaração) e página `/documento` de download com CPF — Vitest — **CI verde**

**2G. Telas internas**
- [x] Backend: documentos do paciente (só metadados) e novo link de entrega gerado pela recepção (QR na tela ou e-mail) (D-104) — `DocumentoControllerIT` — **CI verde**
- [x] Pacientes: lista/busca, pré-cadastro (menor, adulto sem CPF, duplicidade), ficha com cadastro/contato, convite (link/QR, quiosque, cancelar), documentos (QR de download), privacidade (revogar), histórico (D-104) — Vitest + E2E — **CI verde**
- [x] Configurações do MASTER: termos (exemplos, rascunho, publicar, nova versão) e fichas de saúde com editor de perguntas (D-104) — Vitest + E2E — **CI verde**

- [x] CI: cache de dependências na montagem das imagens (camada `dependency:go-offline` + cache do GitHub Actions) contra 429 do Maven Central (D-097) — **CI verde**; job Docker de 3m25s para 23s com cache

**Testes da fase**
- [x] Regras ArchUnit de camadas: só o `FichaAnamneseService` usa o `FichaAnamneseRepository`; controllers não acessam repositories (D-078, D-105) — `CamadasArchTest` — **CI verde**
- [x] E2E: pré-cadastro → quiosque → anamnese → termos → assinatura → ficha concluída → download com CPF (D-104) — **CI verde**

**Pendências que dependem do autor**
- [x] Conta ZapSign criada (plano gratuito, 3 documentos/mês) — teste real adiado (D-103)
- [ ] Revisão do exemplo de anamnese (dentista) e dos termos (advogado) antes de publicar (D-089) — arquivo de revisão gerado em 2026-11-27, aguardando retorno
- [ ] Ligar a ZapSign e testar com documento real (D-103)

## Fase 3 — Agenda
- [x] `Consultorio` e `CategoriaProcedimento` (por área, código estável, exemplo de odontologia) — MASTER (D-106) — V17 — `AgendaConfiguracaoControllerIT`, `CategoriaProcedimentoServiceTest` — **CI verde**
- [x] `DisponibilidadeProfissional` (fixos semanais) + `ExcecaoAgenda` (horário extra / ausência) + cálculo de disponibilidade, grade de 15 min (D-106) — `DisponibilidadeCalculoTest`, `AgendaConfiguracaoControllerIT` — **CI verde**
- [x] Bloqueio pelo próprio profissional (ausência com justificativa obrigatória; "Meus horários") (D-113) — `BloqueioHorarioIT`, Vitest, E2E — **executados localmente: backend 153 unitários + 187 integração (cobertura ok), Vitest 98, E2E 5** — **CI verde**
- [x] Pedido de bloqueio pela recepção, pendente até o profissional aprovar/recusar, com aviso em tempo real; MASTER bloqueia direto e o profissional é notificado (V20) (D-113) — mesmos testes — **CI verde**
- [x] Bloqueio de consultório (manutenção): recepção/MASTER com motivo, fora da disponibilidade de todos, recusado se houver consultas, hachurado na coluna do consultório, desfazer pelo clique (V21) (D-113) — `BloqueioHorarioIT`, `DisponibilidadeCalculoTest`, Vitest, E2E — **executados localmente: backend 154 unitários + 188 integração (cobertura ok), Vitest 101, E2E 5** — **CI verde**
- [x] Tela inicial da recepção com todas as consultas de hoje (agora, próximas 2 h, mais tarde, já passaram) e "Avisar {profissional}"; lembrete na hora da consulta; botão da lista do dia renomeado (D-112) — Vitest **executado localmente: 94 passaram**, lint e build ok — **CI verde**
- [x] `Agendamento` com itens (categoria + descrição), status completo, exclusão de conflitos no banco e recusa fora da disponibilidade (D-106); aviso de ficha pendente — V18 — `AgendamentoControllerIT`, `StatusAgendamentoTest` — **CI verde**
- [x] Marcar / remarcar / cancelar (com motivo), alterar itens, confirmar/check-in/atendimento/falta (backend) — **CI verde**
- [x] Mudança de horários recusada se deixar consulta marcada fora (D-106) — **CI verde**
- [x] Check-in na tela (detalhes da consulta: confirmar, chegou, faltou, iniciar/concluir atendimento, cancelar, remarcar) (D-107) — E2E (check-in) — **CI verde**
- [x] Aviso de chegada em tempo real ao profissional (STOMP/WebSocket, som + aviso até "Ciente") e atualização automática das agendas abertas (D-108) — `AvisosTempoRealIT`, `StompAutenticacaoInterceptorTest`, Vitest, E2E — **CI verde**
- [x] Promover ADMIN a MASTER com aprovação do DEV (tipo PROMOCAO na V22, editada com aprovação); e-mail repetido recusado no pedido; pedido simultâneo vira 409 (D-117) — `SolicitacaoMasterIT`, `SolicitacaoMasterServiceTest`, Vitest — **executados localmente: backend 155 unitários, Vitest 109, lint e build ok**; `SolicitacaoMasterIT` no CI — **CI verde**
- [x] Confirmação de leitura do aviso registrada no sistema: "Ciente" → `POST /agendamentos/{id}/aviso-chegada/ciente`, tabela somente inclusão (V19), auditoria, "Ciente às HH:mm" para a recepção (D-111) — `AgendamentoControllerIT`, Vitest, E2E — **CI verde**
- [x] Calendário próprio (D-085, D-107): visão do dia com uma coluna por consultório/profissional (grade de horários, agendamentos, indisponibilidade esmaecida, cor por status, aviso de ficha pendente); clicar em horário livre → nova consulta com itens — Vitest + E2E — **CI verde**
- [x] Telas: horários dos profissionais (fixos, extras, ausências) e configurações de consultórios e categorias (D-107) — E2E — **CI verde**
- [x] Calendário próprio: semana de um profissional (domingo a sábado, escolha do profissional, setas por semana) (D-109) — Vitest + E2E — **CI verde**
- [x] Calendário próprio: lista do dia para o check-in (um clique em "Chegou") (D-108) — E2E — **CI verde**
- [x] Calendário próprio: arrastar para remarcar (CDK Drag & Drop, confirmação "De → Para" com motivo; troca horário, consultório, profissional ou dia conforme a coluna) (D-110) — Vitest (`calendario.spec.ts`, `remarcar-arraste.dialog.spec.ts`) + E2E — **CI verde**
- [x] Testes do calendário: hora da clínica, posições e sobreposição (unitários, `calendario.spec.ts`) + marcar e check-in no navegador (E2E) — **CI verde**
- [x] E2E de remarcar pelo navegador: arrasta 9h → 10h na semana, confirma com motivo (`cadastro-paciente.spec.ts`) (D-110) — **CI verde**
- [x] Testes de concorrência de agendamento (4 recepcionistas no mesmo horário → 1 grava) — `AgendamentoControllerIT` — **CI verde**

## Ajustes após a Fase 3
- [x] Trava no banco (profissional/consultório) contra marcar e bloquear ao mesmo tempo; bloqueio/pedido só onde o profissional atende (D-115) — `AgendaConfiguracaoControllerIT`, `BloqueioHorarioIT` — **CI verde**
- [x] Painel de avisos empilhados (chegada, horários, solicitações, lembretes) no lugar do snackbar; lembretes todos juntos e fechados quando a chegada é registrada; estilo da lista do dia separado (limite de tamanho) (D-115) — Vitest, E2E — **CI verde**
- [x] Só o DEV cria/promove MASTER; o MASTER solicita ao DEV pela tela de Usuários, o DEV atende (cria com senha provisória) ou recusa; avisos em tempo real (V22) (D-114) — `SolicitacaoMasterIT`, `PerfilPermissoesTest`, `UsuarioServiceIT`, `UsuarioControllerIT`, Vitest, E2E — **CI verde**

## Melhorias do autor (D-119)
- [x] "Conferir ficha" bloqueado até dados, perguntas obrigatórias e política de privacidade estarem completos, com a lista do que falta (inclui política não publicada pela clínica) — Vitest (`pendencias-ficha.spec.ts`) **116 passaram**, lint e build — **CI verde** (`84d3854`)
- [x] Pergunta condicional na ficha de saúde (`mostrarSe`; ex.: intensidade da dor só se "sentindo dor agora" = Sim), validada no modelo e nas respostas, editor do MASTER, leitura e PDF sem as que não se aplicaram (D-119) — `RespostasAnamneseValidatorTest`, `ModeloAnamneseValidatorTest`, ITs da ficha, Vitest **118**, E2E **6** — **CI verde** (`84d3854`)
- [x] Preencher endereço pelo CEP (ViaCEP pelo backend, só campos vazios, cadastro público e recepção; `CEP_HABILITADO`) (D-119) — `CepServiceTest` (servidor local), `CepControllerIT`, Vitest **121**, E2E **6**, consulta real conferida (01001-000) — **CI verde** (`eeb1e0d`)

## Fase 4 — Prontuário
Plano aprovado em 2026-11-30 (D-116).
- [x] 4A. `VinculoProfissionalPaciente` (V23): automático no check-in; recepção/MASTER criam, encerram e transferem com motivo; encerramento automático diário após 18 meses sem atendimento e sem consulta marcada; aba "Vínculos" na ficha do paciente (D-118) — `VinculoIT`, Vitest — **executados localmente: VinculoIT 3, AgendamentoControllerIT 8, AvisosTempoRealIT 2, CamadasArchTest; Vitest 111, lint e build** — **CI verde**
- [x] 4A. Validade da ficha de saúde: 12 meses a partir da assinatura (era 18; ajustado pelo autor em 2026-12-01) (configurável), paciente escolhe prazo menor, ciência na tela e no PDF (`validade_meses`/`valida_ate` na V16, editada com aprovação) (D-118) — `FichaAssinaturaServiceIT`, `CadastroPublicoServiceIT`, `CadastroPublicoControllerIT`, `MigracoesIT`, Vitest, E2E — **executados localmente: ITs verdes, Vitest 111, lint, build, E2E 6** — **CI verde** (E2E falhou na 1ª tentativa e passou no re-run sem mudança — intermitente; ver item de E2E instável)
- [x] 4A. Leitura da ficha de saúde (anamnese) pelo profissional vinculado, auditada, com alertas em destaque, PDF + revisão registrada "Revisei com o paciente" (V24); tela "Ficha de saúde" aberta pelos detalhes da consulta; regra ArchUnit do `RevisaoAnamneseRepository` (D-025, D-088, D-118) — `FichaSaudeIT`, `CamadasArchTest`, Vitest, E2E — **executados localmente: backend 155 unitários + 208 integração (cobertura ok), Vitest 113, lint, build, E2E 6** — **CI verde**
- [x] 4B. Configuração do prontuário por área (campos pré-definidos por flag, sigilo reforçado, emergência permitida) com exemplos de odontologia e psicologia — MASTER; versões somente inclusão (V25), aba "Prontuário" em Configurações (D-120) — `ConfiguracaoProntuarioIT` **12** (backend completo: 162 unitários + 222 integração, cobertura ok), Vitest **124**, lint, build, E2E **6** — **executados localmente** — **CI verde** (`5d43226`)
- [x] 4C. `Prontuario` (1 por paciente) + registro de atendimento imutável e cifrado com hash (campos da configuração da área guardados no registro; com consulta só depois da chegada, um por consulta), ciência obrigatória antes de cirurgia/implante com ficha faltando/vencida/não revisada, adendo só do autor; outras áreas só veem que houve atendimento (V26) (D-121) — API pronta (pré-preenchimento pela consulta fica na tela, 4E) — `ProntuarioIT` **5**, `ProntuarioControllerIT`, `FichaSaudeIT`, `CamadasArchTest` — **executados localmente** (backend completo: 162 unitários + 228 integração, cobertura ok) — **CI verde** (`97764d3`)
- [x] 4D. Acesso de emergência (profissional sem vínculo, justificativa cifrada, 24 h configurável, vence sozinho, só áreas que permitem; aviso ao MASTER na tela e por e-mail sem dados do paciente; lista para o MASTER sem justificativa; cada uso auditado) (V27) (D-122) — API pronta (telas na 4E) — `AcessoEmergenciaIT` **2**, `ProntuarioControllerIT` **2**, `ProntuarioIT`, `FichaSaudeIT`, ArchUnit — **executados localmente** (backend completo: 162 unitários + 231 integração, cobertura ok) — **CI verde** (`97764d3`)
- [x] 4E. Tela "Prontuário" do profissional (`/pacientes/{id}/prontuario`, botão nos detalhes da consulta): alerta da ficha de saúde, registrar atendimento com os campos da área e procedimentos pré-preenchidos pela consulta, ciência antes de cirurgia/implante, histórico (outras áreas sem conteúdo), adendo; sem vínculo, pedido de acesso de emergência; lista de acessos de emergência para o MASTER na aba Prontuário; aviso em tempo real ao MASTER (D-123) — conteúdo clínico já bloqueado no backend para ADMIN/MASTER/DEV e ArchUnit dos repositories (4C/4D) — Vitest **128**, lint, build, E2E **6** (registro + adendo no fluxo da agenda) — **executados localmente** — **CI verde** (`0f4a508`)
- [x] Acesso de emergência: motivo administrativo (orientação na tela), aviso na hora ao profissional responsável, usos (o que foi aberto e quando) e conferência do MASTER ("conferido"/"questionado") na aba Prontuário (V28) (D-125) — `AcessoEmergenciaIT`, `ProntuarioControllerIT`, Vitest **130**, lint, build, E2E **6** — **executados localmente** (backend completo: 162 unitários + 231 integração, cobertura ok) — **CI verde** (`9a8d30d`)

## Fase 5 — Financeiro
- [x] `ConfiguracaoTaxa`, `ConfiguracaoRepasse` e `ConfiguracaoFinanceira` com vigência (somente inclusão, sem retroagir) + "carregar exemplo" (taxas §8.5, repasses §8.6) — só MASTER/DEV (V29) (D-126, D-127) — `ConfiguracaoFinanceiraIT` — **CI verde** (`41b11ec`)
- [x] Tela: aba Financeiro em Configurações (geral, taxas, repasse por categoria; DEV vê só essa aba) (D-127) — Vitest — **CI verde**
- [x] `Orcamento` + `ItemOrcamento` + desconto (% ou valor, motivo, aprovação do MASTER acima do limite ou com a clínica no prejuízo; aviso em tempo real; tela Financeiro do MASTER) (V30) (D-128) — `OrcamentoIT`, `CalculoDescontoTest` — **CI verde** (`8e7c7d7`); telas: Vitest + E2E — **CI verde** (`4025071`)
- [x] Calculadora (GARANTIR_LIQUIDO / ACRESCIMO_SIMPLES, carnê com juros pela tabela Price) + testes com os exemplos de CONTEXTO §8.3 (D-129) — `CalculadoraPagamentoTest`, `SimulacaoPagamentoIT` — **CI verde** (`76e4c8e`)
- [x] `Pagamento` com snapshot; pagamento misto (V31) (D-130) — `PagamentoTest`, `PagamentoIT` — **CI verde** (`e4d14eb`)
- [x] `Parcela` com distribuição de centavos; status e acompanhamento; recebimento com adiantamento que abate as últimas (D-035, D-130) — tela "Pagamentos" no orçamento fechado — Vitest + E2E — **CI verde** (`e4d14eb`)
- [x] Simulação exibida ao paciente (total, taxa, nº e valor das parcelas): "Simular pagamento" no orçamento + `GET /api/v1/financeiro/simulacao` (D-129) — Vitest + `SimulacaoPagamentoIT` — **CI verde** (`76e4c8e`)
  - [x] Tela da calculadora avulsa (menu "Calculadora", recepção e MASTER) (D-142) — Vitest `calculadora.page` (2), E2E — **CI verde** (`f34e41b`)
- [x] Cancelamento e estorno (estorno só pelo MASTER, lançamento inverso) (D-130) — `PagamentoIT` — **CI verde** (`e4d14eb`)
  - [x] Recepção estorna só com a permissão ligada pelo MASTER/DEV (pedido do autor) (D-131) — `RepasseIT` — **CI verde** (`b5cb948`)
- [x] `Repasse` por pagamento e item (valor cheio × % × fração; liberação imediata, conforme o paciente paga ou na contratação — configurável até a Q-018) + acerto com crédito de estornos (V32) (D-131) — `RepasseTest`, `RepasseIT` — **CI verde** (`b5cb948`)
  - [x] Profissional ver os próprios repasses ("Meus repasses"); recibo do acerto em PDF (MASTER e o próprio profissional) (D-142) — `RepasseIT` (+1), Vitest `meus-repasses.page` (1), E2E do recibo pelo MASTER — **CI verde** (`f34e41b`). Sem E2E do profissional abrindo "Meus repasses" (coberto pelo IT e pelo Vitest)
- [x] Relatórios: recebido, em aberto, atrasado, repasses por profissional — tela Financeiro do MASTER (D-131) — Vitest + E2E — **CI verde** (`b5cb948`)
  - [x] Exportar relatório em planilha CSV, sem nomes de pacientes, com proteção contra injeção de fórmula (D-142) — `PlanilhaCsvTest` (4), `RepasseIT` (+1), E2E — **CI verde** (`f34e41b`). PDF do relatório: só se pedirem

## Fase 6 — Documentos e assinaturas
Plano (D-136): 6A assinatura na hora → 6B link alternativo → 6C entrega/reenvio → 6D ZapSign e ICP-Brasil (dependem do autor).
- [x] Interface `ProvedorAssinatura` + implementação interna (desenho ou nome digitado + evidências) — feita na Fase 2 (D-102), usada pela ficha e pelo registro de procedimento; marcada em 2026-12-08 (D-141)
- [x] 6A. Assinatura de procedimento na hora: profissional (o próprio registro, com hash) + paciente ou responsável (desenho ou nome digitado, declaração), PDF "Registro de procedimento" só com os procedimentos, guardado cifrado, "aguardando assinatura" no histórico, e-mail com link + CPF, documento na aba Documentos (V33) (D-135, D-136) — `AssinaturaProcedimentoIT`, Vitest, E2E **2**, Vitest **146**, lint, build, E2E **9** — **executados localmente** (backend completo: 193 unitários + 269 integração, cobertura ok) — **CI verde** (`bb4180e`)
- [x] 6B. Link para o paciente assinar depois (alternativa): e-mail ou QR code, uso único, 7 dias, CPF de quem assina (5 erros bloqueiam), novo link cancela o anterior, página pública `/assinar` só com os procedimentos (V34) (D-137) — `AssinaturaProcedimentoIT`, `ProntuarioControllerIT`, Vitest, E2E **2** novos (link), `ProntuarioControllerIT`, Vitest **148**, lint, build, E2E **9** (link aberto no celular do paciente) — **executados localmente** (backend completo: 193 unitários + 272 integração, cobertura ok) — **CI verde** (`8766ed0`)
- [x] Profissional sem os contatos do paciente: só nome e idade na ficha e no prontuário; sem os downloads do PDF da ficha e do registro de procedimento (ficam com a recepção). MASTER segue sem acesso ao conteúdo clínico, nem por emergência (D-139) — `FichaSaudeIT`, `AssinaturaProcedimentoIT`, `ProntuarioIT`, `ProntuarioControllerIT`, Vitest **148**, lint, build — **executados localmente** (backend completo: 193 unitários + 272 integração, cobertura ok) — **CI verde** (`b86419c`)
- [x] Profissional envia à recepção os procedimentos do atendimento (do prontuário, não editáveis) com valor opcional; aviso na hora à recepção/MASTER; "Pedidos dos profissionais" na aba Orçamentos vira orçamento aberto (V35) (D-140) — `PedidoOrcamentoIT` **2**, Vitest **150**, lint, build, E2E **9** (envio + aviso + pedido na recepção) — **executados localmente** (backend completo: 193 unitários + 274 integração, cobertura ok) — **CI verde** (`63b30b2`)
- [x] Envio seguro por e-mail: link de uso limitado + CPF (D-094) desde a Fase 2; PDF com senha descartado — o PDF nunca vai anexo (D-026, D-141)
- [x] 6C. Histórico dos links de download na aba Documentos (situação, downloads, CPFs errados) e cancelamento de link ainda válido, com motivo (V36) (D-141) — `DocumentoControllerIT` (+2), `EntregaDocumentoTest` (5), Vitest `entregas-documento` (3), E2E (link cancelado não baixa) — **CI verde** (`86d74fe`; frontend também executado localmente)
- [ ] Integração com plataforma escolhida (D-016)
- [ ] ICP-Brasil para profissional

## Fase 7 — Integrações
- [ ] `GatewayPagamento` + webhooks idempotentes
- [ ] SMS / WhatsApp (`CanalNotificacao`)
- [ ] Chatbot da recepção (ações a definir — D-042)

## Fase 8 — CD e deploy (adiado — D-046)
- [ ] Definir hospedagem e backups (D-041)
- [ ] Definir storage de produção com análise de custos (volume de documentos, armazenamento, transferência, backup, hospedagem no Brasil — D-060)
- [ ] Publicar imagem Docker no GHCR em merge na `main`
- [ ] Pipeline de deploy

## Governança LGPD (fora do código)
- [ ] Procedimento de backup e rotação das chaves de criptografia (D-052) — antes de produção
- [ ] Nomear Encarregado (DPO)
- [ ] Política de privacidade e termos (revisados por advogado)
- [ ] RIPD
- [ ] Registro das operações de tratamento
- [ ] Política de retenção
- [ ] Plano de resposta a incidentes
- [ ] Contratos com operadores (hospedagem, e-mail, assinatura, gateway)
