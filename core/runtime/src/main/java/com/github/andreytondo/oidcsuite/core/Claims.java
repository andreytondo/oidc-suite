package com.github.andreytondo.oidcsuite.core;

import java.util.List;
import java.util.Optional;

import jakarta.json.JsonString;

import org.eclipse.microprofile.jwt.JsonWebToken;

/** Helpers for provider extensions that read claims out of a token. */
public final class Claims {

    private Claims() {
    }

    /** A claim as text, whatever JSON type it had; empty when the token does not carry it. */
    public static Optional<String> string(JsonWebToken token, String name) {
        Object value = token.getClaim(name);
        if (value == null) {
            return Optional.empty();
        }
        return Optional.of(value instanceof JsonString json ? json.getString() : value.toString());
    }

    /** The entries of a claim that holds a list, as text; empty when it is absent or not a list. */
    public static List<String> strings(JsonWebToken token, String name) {
        if (token.getClaim(name) instanceof Iterable<?> entries) {
            return java.util.stream.StreamSupport.stream(entries.spliterator(), false)
                    .map(entry -> entry instanceof JsonString json ? json.getString() : String.valueOf(entry)).toList();
        }
        return List.of();
    }
}
