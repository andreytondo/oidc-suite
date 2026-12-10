package com.github.andreytondo.oidcsuite.core.login;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;
import com.github.andreytondo.oidcsuite.core.runtime.CurrentUser;

import io.quarkus.security.Authenticated;

@Path("/protected")
@Authenticated
public class ProtectedResource {

    @Inject
    CurrentUser currentUser;

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String describeUser() {
        OidcSuiteUser user = currentUser.require();
        return "provider=%s;subject=%s;email=%s;roles=%s;trail=%s".formatted(user.provider(), user.subject(),
                user.email(), user.roles().stream().sorted().toList(), user.attributes().get("trail"));
    }
}
