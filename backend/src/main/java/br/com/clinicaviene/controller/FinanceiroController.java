package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.AcertoRepasseRequest;
import br.com.clinicaviene.dto.DocumentoBaixadoDto;
import br.com.clinicaviene.dto.RelatorioFinanceiroResponse;
import br.com.clinicaviene.dto.RepassesResponse;
import br.com.clinicaviene.service.RelatorioFinanceiroService;
import br.com.clinicaviene.service.RepasseService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Repasses e relatório do financeiro (D-131), só o MASTER: {@code /api/v1/financeiro}. O profissional vê os próprios
 * repasses e o recibo dos próprios acertos (D-142).
 */
@RestController
@RequestMapping("/api/v1/financeiro")
@RequiredArgsConstructor
public class FinanceiroController {

    private final RepasseService repasseService;
    private final RelatorioFinanceiroService relatorioService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/repasses")
    public List<RepassesResponse.Resumo> repasses() {
        return repasseService.porProfissional(usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/repasses/{profissionalId}")
    public RepassesResponse.DoProfissional doProfissional(@PathVariable UUID profissionalId) {
        return repasseService.doProfissional(profissionalId, usuarioAutenticadoProvider.obter());
    }

    /** Acerto: paga ao profissional tudo o que está liberado. */
    @PostMapping("/repasses/{profissionalId}/acertos")
    public RepassesResponse.DoProfissional acertar(
            @PathVariable UUID profissionalId, @Valid @RequestBody(required = false) AcertoRepasseRequest request) {
        return repasseService.acertar(
                profissionalId, request == null ? null : request.observacao(), usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/relatorio")
    public RelatorioFinanceiroResponse relatorio(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        return relatorioService.gerar(inicio, fim, usuarioAutenticadoProvider.obter());
    }

    /** Planilha CSV do relatório (D-142). */
    @GetMapping("/relatorio/planilha")
    public ResponseEntity<byte[]> planilha(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate inicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fim) {
        byte[] csv = relatorioService.planilha(inicio, fim, usuarioAutenticadoProvider.obter());
        return arquivo(
                new DocumentoBaixadoDto("relatorio-financeiro-" + inicio + "-a-" + fim + ".csv", csv),
                new MediaType("text", "csv", StandardCharsets.UTF_8));
    }

    /** Os próprios repasses e acertos do profissional (D-142). */
    @GetMapping("/meus-repasses")
    public RepassesResponse.DoProfissional meusRepasses() {
        return repasseService.meus(usuarioAutenticadoProvider.obter());
    }

    /** Recibo do acerto em PDF: o MASTER ou o profissional que recebeu (D-142). */
    @GetMapping("/acertos/{acertoId}/recibo")
    public ResponseEntity<byte[]> recibo(@PathVariable UUID acertoId) {
        return arquivo(repasseService.recibo(acertoId, usuarioAutenticadoProvider.obter()), MediaType.APPLICATION_PDF);
    }

    private static ResponseEntity<byte[]> arquivo(DocumentoBaixadoDto arquivo, MediaType tipo) {
        return ResponseEntity.ok()
                .contentType(tipo)
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(arquivo.nomeArquivo())
                                .build()
                                .toString())
                .body(arquivo.conteudo());
    }
}
