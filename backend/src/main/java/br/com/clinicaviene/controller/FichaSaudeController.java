package br.com.clinicaviene.controller;

import br.com.clinicaviene.auth.UsuarioAutenticadoProvider;
import br.com.clinicaviene.dto.DocumentoBaixadoDto;
import br.com.clinicaviene.dto.FichaSaudeResponse;
import br.com.clinicaviene.dto.FichaSaudeResumoResponse;
import br.com.clinicaviene.dto.NovaRevisaoFichaRequest;
import br.com.clinicaviene.service.FichaAnamneseService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.bind.annotation.RestController;

/** Ficha de saúde (anamnese) para o profissional vinculado ao paciente (D-088, D-118). */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FichaSaudeController {

    private final FichaAnamneseService fichaAnamneseService;
    private final UsuarioAutenticadoProvider usuarioAutenticadoProvider;

    @GetMapping("/pacientes/{pacienteId}/fichas-saude")
    public List<FichaSaudeResumoResponse> listar(@PathVariable UUID pacienteId) {
        return fichaAnamneseService.listar(pacienteId, usuarioAutenticadoProvider.obter());
    }

    @GetMapping("/fichas-saude/{id}")
    public FichaSaudeResponse ler(@PathVariable UUID id) {
        return fichaAnamneseService.ler(id, usuarioAutenticadoProvider.obter());
    }

    /** PDF assinado; sem cache (dado de saúde). */
    @GetMapping("/fichas-saude/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable UUID id) {
        DocumentoBaixadoDto documento = fichaAnamneseService.pdf(id, usuarioAutenticadoProvider.obter());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(documento.nomeArquivo()).build().toString())
                .body(documento.conteudo());
    }

    /** "Revisei a ficha de saúde com o paciente." */
    @PostMapping("/fichas-saude/{id}/revisoes")
    public FichaSaudeResumoResponse revisar(
            @PathVariable UUID id, @RequestBody(required = false) NovaRevisaoFichaRequest request) {
        return fichaAnamneseService.revisar(
                id, request == null ? null : request.agendamentoId(), usuarioAutenticadoProvider.obter());
    }
}
