package com.github.andreytondo.oidcsuite.govbr;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.runtime.CurrentUser;

import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;

@Path("/citizen")
public class ProtectedResource {

    @Inject
    CurrentUser currentUser;

    @Inject
    SecurityIdentity identity;

    @Inject
    GovBrApi api;

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    @RolesAllowed("govbr:nivel:bronze")
    public String describe() {
        OidcSuiteUser user = currentUser.require();
        return "cpf=%s;name=%s;level=%s;seals=%s;roles=%s".formatted(user.attributes().get("cpf"), user.name(),
                user.attributes().get("level"), user.attributes().get("seals"), user.roles().stream().sorted().toList());
    }

    @GET
    @Path("/photo")
    @RolesAllowed("govbr:nivel:bronze")
    public Uni<String> photo() {
        return api.photo(identity).map(bytes -> "photo bytes=" + bytes.length);
    }

    @GET
    @Path("/companies")
    @RolesAllowed("govbr:nivel:bronze")
    public Uni<String> companies() {
        return api.companies(identity).map(companies -> companies.stream()
                .map(company -> company.cnpj() + ":" + company.name()).toList().toString());
    }

    @GET
    @Path("/gold")
    @Produces(MediaType.TEXT_PLAIN)
    @RolesAllowed("govbr:nivel:ouro")
    public String gold() {
        return "gold area";
    }
}
