package br.com.clinicaviene.dto;

/** Endereço achado pelo CEP (D-119) — só para preencher o formulário; a pessoa confere e completa número etc. */
public record EnderecoCepResponse(String cep, String logradouro, String bairro, String cidade, String uf) {}
