package br.com.rss.notificationengine.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

@Slf4j
@Component
@RequiredArgsConstructor
public class BrowserLauncher {

    private final NotificationProperties properties;

    @Value("${server.port:8080}")
    private int serverPort;

    @EventListener(ApplicationReadyEvent.class)
    public void openSwaggerOnStartup() {
        if (!properties.getBrowser().isOpenOnStartup()) {
            return;
        }
        String url = "http://localhost:" + serverPort + "/swagger-ui/index.html";
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                log.info("Swagger UI aberto em {}", url);
            }
        } catch (IOException | UnsupportedOperationException ex) {
            log.debug("Não foi possível abrir o navegador automaticamente: {}", ex.getMessage());
        }
    }
}
