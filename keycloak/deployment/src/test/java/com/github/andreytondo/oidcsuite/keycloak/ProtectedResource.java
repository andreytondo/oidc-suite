package com.github.andreytondo.oidcsuite.keycloak;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.runtime.CurrentUser;

import io.quarkus.security.Authenticated;

@Path("/me")
@Authenticated
public class ProtectedResource {

    @Inject
    CurrentUser currentUser;

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String describe() {
        OidcSuiteUser user = currentUser.require();
        return "subject=%s;email=%s;username=%s;roles=%s".formatted(user.subject(), user.email(),
                user.attributes().get("preferred_username"),
                user.roles().stream().sorted().toList());
    }
}
