package br.com.clinicaviene.enums;

/** Como o vínculo profissional↔paciente começou (D-118). */
public enum OrigemVinculo {
    /** Check-in da primeira consulta do paciente com o profissional. */
    CHECKIN,
    /** Criado pela recepção ou MASTER, com motivo. */
    MANUAL,
    /** Transferência: o vínculo com outro profissional foi encerrado e este aberto. */
    TRANSFERENCIA
}
