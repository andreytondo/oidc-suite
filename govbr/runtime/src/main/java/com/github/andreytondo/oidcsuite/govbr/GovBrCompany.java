package com.github.andreytondo.oidcsuite.govbr;

/** A company (CNPJ) linked to a gov.br account. */
public record GovBrCompany(String cnpj, String name, String linkedAt) {
}
