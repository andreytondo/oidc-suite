package com.github.andreytondo.oidcsuite.mock;

import java.util.List;

/** HTML shown by the authorization endpoint: the user picker and the error page. */
final class AuthorizePages {

    private static final String LAYOUT = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <title>Mock identity provider</title>
              <style>
                body { font-family: system-ui, sans-serif; max-width: 28rem; margin: 4rem auto; padding: 0 1rem; }
                button { width: 100%%; padding: .75rem 1rem; margin: .4rem 0; text-align: left; cursor: pointer; }
                small { color: #666; display: block; }
              </style>
            </head>
            <body>
            %s
            </body>
            </html>
            """;

    private AuthorizePages() {
    }

    static String login(AuthorizationRequest request, List<MockUser> users) {
        StringBuilder body = new StringBuilder("<h1>Sign in as</h1>\n");
        for (MockUser user : users) {
            body.append("<form method=\"post\" action=\"").append(Paths.AUTHORIZE).append("\">\n");
            request.toFormFields().forEach((name, value) -> body.append(hidden(name, value)));
            body.append(hidden("user", user.subject()));
            body.append("<button type=\"submit\">").append(escape(user.name()))
                    .append("<small>").append(escape(user.email())).append("</small></button>\n</form>\n");
        }
        return LAYOUT.formatted(body);
    }

    static String error(OAuthException error) {
        return LAYOUT.formatted("<h1>Authorization error</h1>\n<p><code>%s</code>: %s</p>"
                .formatted(escape(error.error()), escape(error.getMessage())));
    }

    private static String hidden(String name, String value) {
        return "<input type=\"hidden\" name=\"%s\" value=\"%s\">\n".formatted(escape(name), escape(value));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
