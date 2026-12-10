package com.github.andreytondo.oidcsuite.demo;

import java.util.List;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.runtime.CurrentUser;
import com.github.andreytondo.oidcsuite.govbr.GovBrApi;
import com.github.andreytondo.oidcsuite.govbr.GovBrCompany;

import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;

@Path("/api")
public class ApiResource {

    @Inject
    CurrentUser currentUser;

    @Inject
    SecurityIdentity identity;

    @Inject
    GovBrApi govBr;

    @GET
    @Path("/hello")
    @RolesAllowed("member")
    @Produces(MediaType.TEXT_PLAIN)
    public String hello() {
        OidcSuiteUser user = currentUser.require();
        return "Olá, %s! Você entrou com %s.".formatted(user.name(), user.provider());
    }

    @GET
    @Path("/ouro")
    @RolesAllowed("govbr:nivel:ouro")
    @Produces(MediaType.TEXT_PLAIN)
    public String gold() {
        return "Área exclusiva para contas gov.br de nível ouro.";
    }

    @GET
    @Path("/empresas")
    @RolesAllowed("govbr:nivel:bronze")
    public Uni<List<GovBrCompany>> companies() {
        return govBr.companies(identity);
    }

    @GET
    @Path("/foto")
    @RolesAllowed("govbr:nivel:bronze")
    public Uni<Response> photo() {
        return govBr.photo(identity).map(bytes -> Response.ok(bytes, "image/png").build());
    }
}
