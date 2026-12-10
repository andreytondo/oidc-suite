package com.github.andreytondo.oidcsuite.core.login;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;

/** An endpoint of the application that is not served through the suite. */
@Path("/own")
@Authenticated
public class OwnResource {

    @Inject
    SecurityIdentity identity;

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String whoAmI() {
        return identity.getPrincipal().getName();
    }
}
