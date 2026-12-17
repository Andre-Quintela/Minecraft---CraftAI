package dev.craftai.bridge;

import dev.craftai.protocol.ProtocolVersion;

import java.net.URI;

/** Parâmetros de conexão recebidos do plugin Gradle via propriedades de sistema. */
public record BridgeConfig(URI url, String token, String instanceId) {

    static BridgeConfig fromSystemProperties() {
        String url = System.getProperty(ProtocolVersion.PROP_URL, "");
        String token = System.getProperty(ProtocolVersion.PROP_TOKEN, "");
        if (url.isBlank() || token.isBlank()) return null;
        URI uri = URI.create(url);
        String host = uri.getHost();
        // Defesa em profundidade: só conecta em loopback (ameaça T1).
        if (!"127.0.0.1".equals(host) && !"localhost".equals(host) && !"[::1]".equals(host)) {
            CraftAIBridge.LOGGER.warn("[CraftAI] URL recusada (não é loopback): {}", url);
            return null;
        }
        return new BridgeConfig(uri, token, System.getProperty(ProtocolVersion.PROP_INSTANCE, "unknown"));
    }
}
