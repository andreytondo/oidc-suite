package com.github.andreytondo.oidcsuite.core.runtime;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;

/** The JSON shape of {@link OidcSuiteUser} in the HTTP responses. */
final class UserJson {

    private UserJson() {
    }

    static JsonObject of(OidcSuiteUser user) {
        return new JsonObject()
                .put("provider", user.provider())
                .put("subject", user.subject())
                .put("name", user.name())
                .put("email", user.email())
                .put("emailVerified", user.emailVerified())
                .put("picture", user.picture())
                .put("roles", new JsonArray(List.copyOf(user.roles())))
                .put("attributes", new JsonObject(user.attributes()));
    }

    /** The inverse of {@link #of(OidcSuiteUser)}. Attribute values come back as plain JSON types. */
    static OidcSuiteUser from(JsonObject json) {
        Set<String> roles = json.getJsonArray("roles", new JsonArray()).stream().map(String::valueOf)
                .collect(Collectors.toSet());
        JsonObject attributes = json.getJsonObject("attributes", new JsonObject());
        return new OidcSuiteUser(json.getString("provider"), json.getString("subject"), json.getString("name"),
                json.getString("email"), json.getBoolean("emailVerified", false), json.getString("picture"), roles,
                attributes.getMap());
    }
}
