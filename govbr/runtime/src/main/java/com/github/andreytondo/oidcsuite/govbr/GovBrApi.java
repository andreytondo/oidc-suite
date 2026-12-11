package com.github.andreytondo.oidcsuite.govbr;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URLEncoder;
import java.util.Base64;
import java.util.List;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import com.github.andreytondo.oidcsuite.core.OidcSuiteUser;

import io.quarkus.oidc.AccessTokenCredential;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.mutiny.Uni;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.web.client.HttpResponse;
import io.vertx.ext.web.client.WebClient;

/**
 * Calls the gov.br services that the citizen's access token opens. The token is only present when the user
 * signed in through the session of {@code quarkus-oidc}.
 */
@ApplicationScoped
public class GovBrApi {

    private static final String DATA_URI_SEPARATOR = "base64,";

    private final GovBrConfig config;
    private final GovBrProvider provider;
    private final WebClient client;

    @Inject
    GovBrApi(GovBrConfig config, GovBrProvider provider, Vertx vertx) {
        this.config = config;
        this.provider = provider;
        this.client = WebClient.create(vertx);
    }

    @PreDestroy
    void close() {
        client.close();
    }

    /** The citizen's photo, decoded. */
    public Uni<byte[]> photo(SecurityIdentity identity) {
        return accessToken(identity)
                .chain(token -> get(provider.authServerUrl() + "/userinfo/picture", token))
                .map(response -> decode(response.bodyAsString()));
    }

    /** The companies linked to the citizen. Requires {@code quarkus.oidc-suite.govbr.companies.enabled}. */
    public Uni<List<GovBrCompany>> companies(SecurityIdentity identity) {
        String cpf = OidcSuiteUser.from(identity).map(user -> String.valueOf(user.attributes().get("cpf")))
                .orElse(null);
        if (cpf == null) {
            return Uni.createFrom().failure(new IllegalStateException("The identity is not a gov.br user"));
        }
        return accessToken(identity)
                .chain(token -> get(
                        apiUrl() + "/empresas/v2/empresas?filtrar-por-participante=" + URLEncoder.encode(cpf, UTF_8), token))
                .map(response -> response.bodyAsJsonArray().stream()
                        .map(entry -> toCompany((JsonObject) entry))
                        .toList());
    }

    private static Uni<String> accessToken(SecurityIdentity identity) {
        AccessTokenCredential credential = identity.getCredential(AccessTokenCredential.class);
        if (credential == null) {
            return Uni.createFrom().failure(new IllegalStateException(
                    "The gov.br access token is only available to users signed in through the OIDC session"));
        }
        return Uni.createFrom().item(credential.getToken());
    }

    private Uni<HttpResponse<Buffer>> get(String url, String accessToken) {
        return Uni.createFrom()
                .completionStage(
                        client.getAbs(url).timeout(config.apiTimeout().toMillis()).bearerTokenAuthentication(accessToken).send()
                                .toCompletionStage())
                .invoke(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("gov.br answered " + response.statusCode() + " for " + url);
                    }
                });
    }

    private String apiUrl() {
        return withoutTrailingSlash(config.apiUrl().orElseGet(config.environment()::apiUrl));
    }

    private static String withoutTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static byte[] decode(String picture) {
        int dataUri = picture.indexOf(DATA_URI_SEPARATOR);
        String base64 = dataUri < 0 ? picture : picture.substring(dataUri + DATA_URI_SEPARATOR.length());
        return Base64.getMimeDecoder().decode(base64.trim());
    }

    private static GovBrCompany toCompany(JsonObject json) {
        return new GovBrCompany(json.getString("cnpj"), json.getString("razaoSocial"), json.getString("dataCriacao"));
    }
}
