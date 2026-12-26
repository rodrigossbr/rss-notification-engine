package br.com.rss.notificationengine.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;

@Slf4j
@Component
@RequiredArgsConstructor
public class BrowserLauncher {

    private final NotificationProperties properties;

    @Value("${server.port:8080}")
    private int serverPort = 8080;

    @EventListener(ApplicationReadyEvent.class)
    public void openSwaggerOnStartup() {
        if (!properties.getBrowser().isOpenOnStartup()) {
            return;
        }
        String url = "http://localhost:" + (serverPort > 0 ? serverPort : 8080) + "/swagger-ui/index.html";
        try {
            if (!GraphicsEnvironment.isHeadless()
                    && Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                log.info("Swagger UI aberto em {}", url);
                return;
            }
            List<String> command = buildNativeOpenCommand(System.getProperty("os.name", ""), url);
            if (!command.isEmpty()) {
                new ProcessBuilder(command).start();
                log.info("Swagger UI aberto em {}", url);
            }
        } catch (IOException | UnsupportedOperationException ex) {
            log.warn("Não foi possível abrir o navegador automaticamente em {}: {}", url, ex.getMessage());
        }
    }

    List<String> buildNativeOpenCommand(String osName, String url) {
        String normalized = osName == null ? "" : osName.toLowerCase(Locale.ROOT);
        if (normalized.contains("win")) {
            return List.of("rundll32", "url.dll,FileProtocolHandler", url);
        }
        if (normalized.contains("mac")) {
            return List.of("open", url);
        }
        if (normalized.contains("nix") || normalized.contains("nux") || normalized.contains("aix")) {
            return List.of("xdg-open", url);
        }
        return List.of();
    }
}
