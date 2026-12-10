package com.github.andreytondo.oidcsuite.govbr;

import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Reliability level of a gov.br account. A higher level includes the lower ones, so
 * {@code @RolesAllowed("govbr:nivel:prata")} also admits gold accounts.
 */
public enum GovBrLevel {

    BRONZE("bronze", "bronze"),
    SILVER("silver", "prata"),
    GOLD("gold", "ouro");

    private final String claimValue;
    private final String roleSuffix;

    GovBrLevel(String claimValue, String roleSuffix) {
        this.claimValue = claimValue;
        this.roleSuffix = roleSuffix;
    }

    public String role() {
        return "govbr:nivel:" + roleSuffix;
    }

    /** The roles of this level and of every level below it. */
    public Set<String> roles() {
        return Arrays.stream(values()).filter(level -> level.compareTo(this) <= 0).map(GovBrLevel::role)
                .collect(Collectors.toUnmodifiableSet());
    }

    static Optional<GovBrLevel> fromClaim(String value) {
        return Arrays.stream(values()).filter(level -> level.claimValue.equals(value)).findFirst();
    }
}
