package br.com.clinicaviene.service;

import br.com.clinicaviene.dto.CamposProntuario;
import br.com.clinicaviene.dto.ConfiguracaoProntuarioResponse;
import br.com.clinicaviene.dto.RegistroAuditoria;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.entity.ConfiguracaoProntuario;
import br.com.clinicaviene.enums.AcaoAuditoria;
import br.com.clinicaviene.enums.AreaAtuacao;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.exceptions.RegraNegocioException;
import br.com.clinicaviene.repository.ConfiguracaoProntuarioRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Configuração do prontuário por área de atuação (Fase 4B — D-116, D-120): o MASTER escolhe os campos pré-definidos do
 * registro de atendimento, o aviso de sigilo reforçado e se o acesso de emergência é permitido. Não tem dado de saúde.
 * Cada alteração vira uma nova versão (somente inclusão); vale a mais recente. Área não configurada: só evolução, sem
 * emergência.
 */
@Service
@RequiredArgsConstructor
public class ConfiguracaoProntuarioService {

    private static final String ENTIDADE = "ConfiguracaoProntuario";

    /** Aviso do sigilo reforçado (D-116) — texto a validar com o advogado. */
    public static final String TEXTO_SIGILO = "Sigilo reforçado: registre apenas o necessário ao acompanhamento do "
            + "paciente. Evite detalhes íntimos, falas literais e informações sobre terceiros que não sejam "
            + "indispensáveis ao cuidado.";

    /**
     * Exemplos prontos (D-116). Psicologia: emergência desligada até o advogado validar as regras do CFP (D-070).
     */
    static final Map<AreaAtuacao, CamposProntuario> EXEMPLOS = Map.of(
            AreaAtuacao.ODONTOLOGIA, new CamposProntuario(true, true, true, true, true, false, false, true),
            AreaAtuacao.PSICOLOGIA, new CamposProntuario(false, true, false, false, false, true, true, false));

    private final ConfiguracaoProntuarioRepository configuracaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoriaService;
    private final Clock clock;

    /** Todas as áreas (configuradas ou no padrão), para a tela do MASTER. */
    @Transactional(readOnly = true)
    public List<ConfiguracaoProntuarioResponse> listar(UsuarioAutenticado ator) {
        exigirMaster(ator);
        return Arrays.stream(AreaAtuacao.values()).map(this::vigente).toList();
    }

    /** A configuração de uma área: o MASTER vê qualquer uma; o profissional, só a da própria área. */
    @Transactional(readOnly = true)
    public ConfiguracaoProntuarioResponse daArea(AreaAtuacao area, UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER) && !(ator.eh(Perfil.PROFISSIONAL) && area == areaDoProfissional(ator))) {
            throw new AccessDeniedException("Sem acesso à configuração do prontuário desta área");
        }
        return vigente(area);
    }

    /** Salva uma nova versão; se nada mudou, devolve a vigente sem criar outra. */
    @Transactional
    public ConfiguracaoProntuarioResponse salvar(AreaAtuacao area, CamposProntuario campos, UsuarioAutenticado ator) {
        exigirMaster(ator);
        if (!campos.algumCampo()) {
            throw new RegraNegocioException("Ligue pelo menos um campo do registro de atendimento.");
        }
        if (campos.denteRegiao() && !campos.procedimentos()) {
            throw new RegraNegocioException("Dente/região faz parte do procedimento: ligue também os procedimentos.");
        }
        var atual = configuracaoRepository.findFirstByAreaAtuacaoOrderByCriadoEmDesc(area);
        if (atual.isPresent() && atual.get().campos().equals(campos)) {
            return resposta(atual.get());
        }
        ConfiguracaoProntuario nova =
                configuracaoRepository.save(new ConfiguracaoProntuario(area, campos, ator.id(), agora()));
        auditoriaService.registrar(RegistroAuditoria.sobre(
                ator.id(), AcaoAuditoria.CONFIGURACAO_PRONTUARIO_ALTERADA, ENTIDADE, nova.getId()));
        return resposta(nova);
    }

    /** Exemplos prontos para o MASTER aplicar (ele confere e salva). */
    public Map<AreaAtuacao, CamposProntuario> exemplos(UsuarioAutenticado ator) {
        exigirMaster(ator);
        return EXEMPLOS;
    }

    /** Para o registro de atendimento e o acesso de emergência (4C, 4D): o que vale agora na área. */
    @Transactional(readOnly = true)
    public ConfiguracaoProntuarioResponse vigente(AreaAtuacao area) {
        return configuracaoRepository
                .findFirstByAreaAtuacaoOrderByCriadoEmDesc(area)
                .map(ConfiguracaoProntuarioService::resposta)
                .orElseGet(() -> new ConfiguracaoProntuarioResponse(
                        null, area, false, CamposProntuario.PADRAO, TEXTO_SIGILO, null));
    }

    private static ConfiguracaoProntuarioResponse resposta(ConfiguracaoProntuario c) {
        return new ConfiguracaoProntuarioResponse(
                c.getId(), c.getAreaAtuacao(), true, c.campos(), TEXTO_SIGILO, c.getCriadoEm());
    }

    private AreaAtuacao areaDoProfissional(UsuarioAutenticado ator) {
        return usuarioRepository
                .findById(ator.id())
                .map(u -> u.getAreaAtuacao())
                .orElse(null);
    }

    private static void exigirMaster(UsuarioAutenticado ator) {
        if (!ator.eh(Perfil.MASTER)) {
            throw new AccessDeniedException("Só o MASTER configura o prontuário");
        }
    }

    private Instant agora() {
        return Instant.now(clock).truncatedTo(ChronoUnit.MICROS);
    }
}
