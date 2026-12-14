package com.github.andreytondo.oidcsuite.entra;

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
        return "subject=%s;email=%s;tid=%s;account_type=%s;overage=%s;roles=%s".formatted(user.subject(), user.email(),
                user.attributes().get("tid"), user.attributes().get("account_type"), user.attributes().get("groups_overage"),
                user.roles().stream().sorted().toList());
    }
}
