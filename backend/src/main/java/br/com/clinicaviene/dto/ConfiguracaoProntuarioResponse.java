package br.com.clinicaviene.dto;

import br.com.clinicaviene.enums.AreaAtuacao;
import java.time.Instant;
import java.util.UUID;

/**
 * Configuração do prontuário vigente numa área (D-120).
 *
 * @param id versão vigente ({@code null} quando a área ainda não foi configurada e vale o padrão)
 * @param configurada {@code false}: o MASTER ainda não configurou; valem os campos padrão (só evolução)
 * @param textoSigilo aviso mostrado ao registrar quando o sigilo reforçado está ligado
 * @param atualizadaEm quando a versão vigente foi salva ({@code null} se não configurada)
 */
public record ConfiguracaoProntuarioResponse(
        UUID id,
        AreaAtuacao area,
        boolean configurada,
        CamposProntuario campos,
        String textoSigilo,
        Instant atualizadaEm) {}
