package br.com.clinicaviene.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import br.com.clinicaviene.CpfsFicticios;
import br.com.clinicaviene.dto.NovaSolicitacaoMasterRequest;
import br.com.clinicaviene.dto.UsuarioAutenticado;
import br.com.clinicaviene.enums.Perfil;
import br.com.clinicaviene.exceptions.ConflitoException;
import br.com.clinicaviene.repository.SolicitacaoMasterRepository;
import br.com.clinicaviene.repository.UsuarioRepository;
import br.com.clinicaviene.util.CpfHasher;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Duas solicitações para a mesma pessoa ao mesmo tempo (D-114): as duas passam pela conferência, mas o índice único do
 * banco segura a segunda — que deve virar 409 com mensagem clara, não um erro genérico.
 */
class SolicitacaoMasterServiceTest {

    @Test
    void segundaSolicitacaoSimultaneaParaAMesmaPessoaViraConflito() {
        SolicitacaoMasterRepository solicitacoes = mock(SolicitacaoMasterRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        CpfHasher hasher = mock(CpfHasher.class);
        AuditoriaService auditoria = mock(AuditoriaService.class);
        ApplicationEventPublisher eventos = mock(ApplicationEventPublisher.class);
        when(hasher.calcular(anyString())).thenReturn("hash");
        // a conferência não vê a outra (ainda não gravada)...
        when(usuarios.existsByCpfHash(any())).thenReturn(false);
        when(usuarios.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(solicitacoes.existsByCpfHashAndSituacao(any(), any())).thenReturn(false);
        // ...mas o índice único "um pedido pendente por CPF" recusa a gravação
        when(solicitacoes.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("duplicada"));
        SolicitacaoMasterService servico = new SolicitacaoMasterService(
                solicitacoes,
                usuarios,
                mock(UsuarioService.class),
                hasher,
                auditoria,
                eventos,
                Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC));
        UsuarioAutenticado master = new UsuarioAutenticado(UUID.randomUUID(), Perfil.MASTER);

        assertThatThrownBy(() -> servico.solicitar(
                        new NovaSolicitacaoMasterRequest(
                                "Sócia Fictícia", CpfsFicticios.gerar(), "socia@exemplo.com", null, "Nova sócia"),
                        master))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("Já existe uma solicitação pendente para esta pessoa.");
        // nada auditado nem avisado para a gravação que não aconteceu
        verifyNoInteractions(auditoria, eventos);
    }
}
