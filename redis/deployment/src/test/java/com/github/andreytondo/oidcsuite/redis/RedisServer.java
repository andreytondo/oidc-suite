package com.github.andreytondo.oidcsuite.redis;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A real Redis around a test class. It uses a {@code redis-server} found on the PATH, or else a container
 * (Testcontainers) when Docker is there. With neither, the tests are skipped, except on CI, where a missing
 * Redis must fail the build instead of hiding the coverage.
 * <p>
 * The address is passed in the {@value #HOSTS_PROPERTY} system property: the test class is loaded once by
 * JUnit and once by Quarkus, so nothing lives in static fields.
 */
public final class RedisServer implements BeforeAllCallback, AfterAllCallback {

    public static final String HOSTS_PROPERTY = "test.redis.hosts";

    private Process process;
    private GenericContainer<?> container;

    @Override
    public void beforeAll(ExtensionContext context) throws Exception {
        if (startLocal() || startContainer()) {
            return;
        }
        if (System.getenv("CI") != null) {
            throw new IllegalStateException("CI needs a redis-server on the PATH or a Docker daemon");
        }
        Assumptions.abort("No redis-server and no Docker: skipping the Redis tests");
    }

    private boolean startLocal() throws IOException, InterruptedException {
        int port;
        try (ServerSocket free = new ServerSocket(0)) {
            port = free.getLocalPort();
        }
        try {
            process = new ProcessBuilder("redis-server", "--port", String.valueOf(port), "--save", "",
                    "--appendonly", "no", "--bind", "127.0.0.1").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException notInstalled) {
            return false;
        }
        for (int attempt = 0; attempt < 100; attempt++) {
            if (ping("127.0.0.1", port)) {
                System.setProperty(HOSTS_PROPERTY, "redis://127.0.0.1:" + port);
                return true;
            }
            Thread.sleep(50);
        }
        process.destroyForcibly();
        return false;
    }

    private boolean startContainer() {
        try {
            container = new GenericContainer<>(DockerImageName.parse("redis:7-alpine")).withExposedPorts(6379);
            container.start();
        } catch (RuntimeException noDocker) {
            container = null;
            return false;
        }
        System.setProperty(HOSTS_PROPERTY, "redis://" + container.getHost() + ":" + container.getMappedPort(6379));
        return true;
    }

    @Override
    public void afterAll(ExtensionContext context) throws InterruptedException {
        if (process != null) {
            process.destroy();
            process.waitFor(5, TimeUnit.SECONDS);
        }
        if (container != null) {
            container.stop();
        }
        System.clearProperty(HOSTS_PROPERTY);
    }

    private static boolean ping(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), 200);
            socket.getOutputStream().write("PING\r\n".getBytes(StandardCharsets.US_ASCII));
            return new String(socket.getInputStream().readNBytes(5), StandardCharsets.US_ASCII).startsWith("+PONG");
        } catch (IOException e) {
            return false;
        }
    }
}
