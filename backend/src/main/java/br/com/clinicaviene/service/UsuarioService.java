package br.com.clinicaviene.service;

import br.com.clinicaviene.auth.PerfilPermissoes;
import br.com.clinicaviene.dto.NovoUsuarioDto;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.RegistroProfissionalDto;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.Usuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.enums.StatusUsuario;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.exceptions.UsuarioNaoEncontradoException;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import br.com.clinicaviene.util.CpfUtils;
import br.com.clinicaviene.validation.PoliticaSenhaValidator;
import br.com.clinicaviene.validation.UfValidator;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gestão de usuários internos. A autorização é feita aqui (camada de serviço), não só no controller: cada
 * método recebe quem está agindo ({@link UsuarioAutenticado}) e aplica {@link PerfilPermissoes}.
 */
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private static final String ENTIDADE = "Usuario";

    private final UsuarioRepository repositorio;
    private final CpfHasher hashCpf;
    private final PasswordEncoder codificador;
    private final AuditoriaService auditoria;
    private final SessaoService sessoes;
    private final Clock relogio;

    @Transactional
    public Usuario criar(NovoUsuarioDto dados, UsuarioAutenticado ator) {
        if (!PerfilPermissoes.gerenciaUsuarios(ator.perfil())) {
            throw new AccessDeniedException("Sem permissão para criar usuários");
        }
        if (dados.perfil() == Perfil.DEV) {
            throw new RegraNegocioException("Usuários DEV não podem ser criados pelo sistema.");
        }
        if (!PerfilPermissoes.podeCriar(ator.perfil(), dados.perfil())) {
            throw new AccessDeniedException("Sem permissão para criar este perfil");
        }
        Usuario usuario = salvarNovo(normalizar(dados), ator.id());
        auditoria.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.USUARIO_CRIADO, ENTIDADE, usuario.getId()));
        return usuario;
    }

    /** Usado só pelo inicializador, com o banco sem usuários (D-048). */
    @Transactional
    public Usuario criarDevInicial(NovoUsuarioDto dados) {
        if (repositorio.count() > 0) {
            throw new IllegalStateException("O usuário DEV inicial só pode ser criado com o banco sem usuários");
        }
        Usuario usuario = salvarNovo(normalizar(dados), null);
        auditoria.registrar(
                RegistroAuditoria.sobre(null, AcaoAuditoria.USUARIO_INICIAL_CRIADO, ENTIDADE, usuario.getId()));
        return usuario;
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar(UsuarioAutenticado ator) {
        return switch (ator.perfil()) {
            case DEV -> repositorio.findAllByOrderByNomeCompletoAsc();
            case MASTER -> repositorio.findAllByPerfilNotOrderByNomeCompletoAsc(Perfil.DEV);
            case ADMIN, PROFISSIONAL -> throw new AccessDeniedException("Sem permissão para listar usuários");
        };
    }

    @Transactional(readOnly = true)
    public Usuario buscar(UUID id, UsuarioAutenticado ator) {
        if (!PerfilPermissoes.gerenciaUsuarios(ator.perfil()) && !ator.id().equals(id)) {
            throw new AccessDeniedException("Sem permissão para ver usuários");
        }
        Usuario usuario = repositorio.findById(id).orElseThrow(UsuarioNaoEncontradoException::new);
        if (!ator.id().equals(id) && !PerfilPermissoes.podeVer(ator.perfil(), usuario.getPerfil())) {
            // MASTER não pode nem saber que um DEV existe: responde como inexistente.
            throw new UsuarioNaoEncontradoException();
        }
        return usuario;
    }

    @Transactional
    public Usuario alterarStatus(UUID id, StatusUsuario novoStatus, UsuarioAutenticado ator) {
        if (!PerfilPermissoes.gerenciaUsuarios(ator.perfil())) {
            throw new AccessDeniedException("Sem permissão para alterar usuários");
        }
        if (ator.id().equals(id)) {
            throw new RegraNegocioException("Não é possível alterar o próprio status.");
        }
        Usuario usuario = repositorio.findById(id).orElseThrow(UsuarioNaoEncontradoException::new);
        if (!PerfilPermissoes.podeVer(ator.perfil(), usuario.getPerfil())) {
            throw new UsuarioNaoEncontradoException();
        }
        if (!PerfilPermissoes.podeAlterarStatus(ator.perfil(), usuario.getPerfil())) {
            throw new AccessDeniedException("Sem permissão para alterar o status deste usuário");
        }
        if (usuario.getStatus() == novoStatus) {
            return usuario;
        }
        usuario.alterarStatus(novoStatus, agora());
        if (novoStatus == StatusUsuario.INATIVO) {
            // D-068: inativo perde o acesso na hora (o UsuarioJwtConverter já barra o JWT; aqui caem as renovações).
            sessoes.revogarTodas(usuario.getId());
        }
        AcaoAuditoria acao =
                novoStatus == StatusUsuario.ATIVO ? AcaoAuditoria.USUARIO_ATIVADO : AcaoAuditoria.USUARIO_DESATIVADO;
        auditoria.registrar(RegistroAuditoria.sobre(ator.id(), acao, ENTIDADE, usuario.getId()));
        return usuario;
    }

    @Transactional
    public void trocarPropriaSenha(UsuarioAutenticado ator, String senhaAtual, String novaSenha) {
        Usuario usuario = repositorio.findById(ator.id()).orElseThrow(UsuarioNaoEncontradoException::new);
        if (senhaAtual == null || !codificador.matches(senhaAtual, usuario.senhaHash())) {
            throw new RegraNegocioException("Senha atual incorreta.");
        }
        if (senhaAtual.equals(novaSenha)) {
            throw new RegraNegocioException("A nova senha precisa ser diferente da atual.");
        }
        exigirSenhaValida(novaSenha);
        usuario.definirSenha(codificador.encode(novaSenha), false, agora());
        auditoria.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.SENHA_ALTERADA, ENTIDADE, usuario.getId()));
    }

    /**
     * Edita os dados do usuário (D-086): nome, e-mail, telefone e registro profissional. O CPF não muda. Pode
     * editar quem pode alterar o status do usuário (MASTER: todos menos DEV; DEV: ADMIN e PROFISSIONAL) e o
     * próprio usuário gestor nos próprios dados.
     */
    @Transactional
    public Usuario atualizarDados(
            UUID id,
            String nomeCompleto,
            String email,
            String telefone,
            RegistroProfissionalDto registro,
            UsuarioAutenticado ator) {
        Usuario usuario = buscarParaGerenciar(id, ator, true);
        String nome = semEspacos(nomeCompleto);
        String emailNormalizado = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        RegistroProfissionalDto reg = normalizarRegistro(registro);
        if (nome == null || nome.isBlank()) {
            throw new RegraNegocioException("Informe o nome completo.");
        }
        validarEmail(emailNormalizado);
        if (repositorio.existsByEmailIgnoreCaseAndIdNot(emailNormalizado, id)) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail.");
        }
        validarRegistro(usuario.getPerfil(), reg, id);
        usuario.atualizarDados(
                nome,
                emailNormalizado,
                vazioComoNulo(telefone),
                reg.areaAtuacao(),
                reg.conselho(),
                reg.numeroRegistro(),
                reg.ufRegistro(),
                agora());
        auditoria.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.USUARIO_ALTERADO, ENTIDADE, usuario.getId()));
        return usuario;
    }

    /**
     * Muda o perfil (D-086): nunca para DEV nem de DEV; ninguém muda o próprio perfil; o ator precisa poder
     * gerenciar o usuário e poder criar o perfil novo. As sessões do usuário caem (ele entra de novo).
     */
    @Transactional
    public Usuario alterarPerfil(
            UUID id, Perfil novoPerfil, RegistroProfissionalDto registro, UsuarioAutenticado ator) {
        if (novoPerfil == Perfil.DEV) {
            throw new RegraNegocioException("Usuários DEV não podem ser criados pelo sistema.");
        }
        Usuario usuario = buscarParaGerenciar(id, ator, false);
        if (usuario.getPerfil() == Perfil.DEV) {
            throw new RegraNegocioException("O perfil de um usuário DEV não pode ser alterado.");
        }
        if (!PerfilPermissoes.podeCriar(ator.perfil(), novoPerfil)) {
            throw new AccessDeniedException("Sem permissão para atribuir este perfil");
        }
        RegistroProfissionalDto reg = novoPerfil == Perfil.PROFISSIONAL
                ? normalizarRegistro(registro)
                : new RegistroProfissionalDto(null, null, null, null);
        validarRegistro(novoPerfil, reg, id);
        if (usuario.getPerfil() == novoPerfil && novoPerfil != Perfil.PROFISSIONAL) {
            return usuario;
        }
        usuario.alterarPerfil(
                novoPerfil, reg.areaAtuacao(), reg.conselho(), reg.numeroRegistro(), reg.ufRegistro(), agora());
        sessoes.revogarTodas(usuario.getId());
        auditoria.registrar(
                RegistroAuditoria.sobre(ator.id(), AcaoAuditoria.USUARIO_PERFIL_ALTERADO, ENTIDADE, usuario.getId()));
        return usuario;
    }

    /** Carrega o usuário aplicando as regras de quem pode gerenciar quem (as mesmas do status). */
    private Usuario buscarParaGerenciar(UUID id, UsuarioAutenticado ator, boolean permitirASiMesmo) {
        if (!PerfilPermissoes.gerenciaUsuarios(ator.perfil())) {
            throw new AccessDeniedException("Sem permissão para alterar usuários");
        }
        boolean aSiMesmo = ator.id().equals(id);
        if (aSiMesmo && !permitirASiMesmo) {
            throw new RegraNegocioException("Não é possível alterar o próprio perfil.");
        }
        Usuario usuario = repositorio.findById(id).orElseThrow(UsuarioNaoEncontradoException::new);
        if (!aSiMesmo && !PerfilPermissoes.podeVer(ator.perfil(), usuario.getPerfil())) {
            throw new UsuarioNaoEncontradoException();
        }
        if (!aSiMesmo && !PerfilPermissoes.podeAlterarStatus(ator.perfil(), usuario.getPerfil())) {
            throw new AccessDeniedException("Sem permissão para alterar este usuário");
        }
        return usuario;
    }

    /** Registro obrigatório e único para PROFISSIONAL; ausente para os demais perfis. */
    private void validarRegistro(Perfil perfil, RegistroProfissionalDto reg, UUID idAtual) {
        if (perfil == Perfil.PROFISSIONAL) {
            if (!reg.completo()) {
                throw new RegraNegocioException(
                        "Profissional precisa de área de atuação e registro profissional (conselho, número e UF).");
            }
            if (!UfValidator.valida(reg.ufRegistro())) {
                throw new RegraNegocioException("UF do registro profissional inválida.");
            }
            if (repositorio.existsByConselhoAndNumeroRegistroAndUfRegistroAndIdNot(
                    reg.conselho(), reg.numeroRegistro(), reg.ufRegistro(), idAtual)) {
                throw new RegraNegocioException("Já existe um usuário com este registro profissional.");
            }
        } else if (!reg.vazio()) {
            throw new RegraNegocioException(
                    "Área de atuação e registro profissional são só para o perfil PROFISSIONAL.");
        }
    }

    private static void validarEmail(String email) {
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new RegraNegocioException("E-mail inválido.");
        }
    }

    private static RegistroProfissionalDto normalizarRegistro(RegistroProfissionalDto r) {
        if (r == null) {
            return new RegistroProfissionalDto(null, null, null, null);
        }
        return new RegistroProfissionalDto(
                r.areaAtuacao(),
                r.conselho(),
                vazioComoNulo(r.numeroRegistro()),
                r.ufRegistro() == null ? null : vazioComoNulo(r.ufRegistro().toUpperCase(Locale.ROOT)));
    }

    private Usuario salvarNovo(NovoUsuarioDto dados, UUID criadoPor) {
        validar(dados);
        String hash = hashCpf.calcular(dados.cpf());
        if (repositorio.existsByCpfHash(hash)) {
            throw new RegraNegocioException("Já existe um usuário com este CPF.");
        }
        if (repositorio.existsByEmailIgnoreCase(dados.email())) {
            throw new RegraNegocioException("Já existe um usuário com este e-mail.");
        }
        if (dados.perfil() == Perfil.PROFISSIONAL
                && repositorio.existsByConselhoAndNumeroRegistroAndUfRegistro(
                        dados.conselho(), dados.numeroRegistro(), dados.ufRegistro())) {
            throw new RegraNegocioException("Já existe um usuário com este registro profissional.");
        }
        Usuario usuario = new Usuario(dados, hash, codificador.encode(dados.senhaProvisoria()), criadoPor, agora());
        return repositorio.save(usuario);
    }

    private static void validar(NovoUsuarioDto dados) {
        if (dados.nomeCompleto() == null || dados.nomeCompleto().isBlank()) {
            throw new RegraNegocioException("Informe o nome completo.");
        }
        if (!CpfUtils.valido(dados.cpf())) {
            throw new RegraNegocioException("CPF inválido.");
        }
        if (dados.email() == null || !dados.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new RegraNegocioException("E-mail inválido.");
        }
        if (dados.perfil() == null) {
            throw new RegraNegocioException("Informe o perfil.");
        }
        boolean temRegistro = dados.areaAtuacao() != null
                || dados.conselho() != null
                || dados.numeroRegistro() != null
                || dados.ufRegistro() != null;
        if (dados.perfil() == Perfil.PROFISSIONAL) {
            if (dados.areaAtuacao() == null
                    || dados.conselho() == null
                    || dados.numeroRegistro() == null
                    || dados.ufRegistro() == null) {
                throw new RegraNegocioException(
                        "Profissional precisa de área de atuação e registro profissional (conselho, número e UF).");
            }
            if (!UfValidator.valida(dados.ufRegistro())) {
                throw new RegraNegocioException("UF do registro profissional inválida.");
            }
        } else if (temRegistro) {
            throw new RegraNegocioException(
                    "Área de atuação e registro profissional são só para o perfil PROFISSIONAL.");
        }
        exigirSenhaValida(dados.senhaProvisoria());
    }

    private static void exigirSenhaValida(String senha) {
        PoliticaSenhaValidator.exigirValida(senha);
    }

    private static NovoUsuarioDto normalizar(NovoUsuarioDto d) {
        return new NovoUsuarioDto(
                semEspacos(d.nomeCompleto()),
                CpfUtils.normalizar(d.cpf()),
                d.email() == null ? null : d.email().trim().toLowerCase(Locale.ROOT),
                vazioComoNulo(d.telefone()),
                d.perfil(),
                d.areaAtuacao(),
                d.conselho(),
                vazioComoNulo(d.numeroRegistro()),
                d.ufRegistro() == null ? null : vazioComoNulo(d.ufRegistro().toUpperCase(Locale.ROOT)),
                d.senhaProvisoria());
    }

    private static String semEspacos(String texto) {
        return texto == null ? null : texto.trim().replaceAll("\\s+", " ");
    }

    private static String vazioComoNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private Instant agora() {
        return Instant.now(relogio);
    }
}
