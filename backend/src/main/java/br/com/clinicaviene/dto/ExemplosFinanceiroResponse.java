package br.com.clinicaviene.dto;

/** Quantas linhas o "carregar exemplo" criou (o que já existia não é tocado). */
public record ExemplosFinanceiroResponse(int taxas, int repasses, boolean configuracaoGeral) {}
