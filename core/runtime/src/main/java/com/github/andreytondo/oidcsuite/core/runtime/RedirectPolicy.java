package com.github.andreytondo.oidcsuite.core.runtime;

import java.net.URI;
import java.util.List;

/**
 * Decides where a login may send the browser back to. Only paths of this application and allowlisted origins
 * are accepted; anything else falls back to the configured default, which prevents open redirects.
 */
record RedirectPolicy(List<String> allowedOrigins, String fallback) {

    String resolve(String requested) {
        if (requested == null || requested.isBlank()) {
            return fallback;
        }
        return isLocalPath(requested) || isAllowedOrigin(requested) ? requested : fallback;
    }

    private static boolean isLocalPath(String target) {
        return target.startsWith("/") && !target.startsWith("//") && target.indexOf('\\') < 0
                && target.chars().noneMatch(Character::isISOControl);
    }

    private boolean isAllowedOrigin(String target) {
        try {
            URI uri = URI.create(target);
            if (uri.getScheme() == null || uri.getHost() == null || uri.getUserInfo() != null) {
                return false;
            }
            String origin = uri.getScheme() + "://" + uri.getAuthority();
            return allowedOrigins.contains(origin);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
