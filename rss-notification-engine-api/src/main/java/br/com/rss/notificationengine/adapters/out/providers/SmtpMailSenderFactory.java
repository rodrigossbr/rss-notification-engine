package br.com.rss.notificationengine.adapters.out.providers;

import br.com.rss.notificationengine.core.domain.ProviderConfig;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

@Component
public class SmtpMailSenderFactory {

    public JavaMailSender create(ProviderConfig config) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(config.setting("host"));
        sender.setPort(config.settingAsInt("port", 587));
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        String username = config.setting("username");
        String password = config.setting("password");
        if (username != null && !username.isBlank()) {
            sender.setUsername(username);
            sender.setPassword(password);
        }

        Properties props = sender.getJavaMailProperties();
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", String.valueOf(config.settingAsBoolean("auth", false)));
        props.put("mail.smtp.starttls.enable", String.valueOf(config.settingAsBoolean("starttls", false)));
        props.put("mail.smtp.ssl.enable", String.valueOf(config.settingAsBoolean("ssl", false)));
        props.put("mail.smtp.connectiontimeout", "10000");
        props.put("mail.smtp.timeout", "15000");
        props.put("mail.smtp.writetimeout", "15000");
        return sender;
    }
}
