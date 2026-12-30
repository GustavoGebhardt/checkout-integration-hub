package dev.gustavogebhardt.hub.fulfillment.internal;

import dev.gustavogebhardt.hub.fulfillment.EmailClient;
import dev.gustavogebhardt.hub.shared.HubProperties;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.util.Properties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "hub.integrations", name = "email-mode", havingValue = "smtp")
public class SmtpEmailClient implements EmailClient {

    private final HubProperties properties;

    public SmtpEmailClient(HubProperties properties) {
        this.properties = properties;
    }

    @Override
    public void send(String recipient, String subject, String body) {
        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", properties.integrations().smtpHost());
            props.put("mail.smtp.port", String.valueOf(properties.integrations().smtpPort()));
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            // JavaMail waits forever by default, which would block the consumer thread.
            props.put("mail.smtp.connectiontimeout", "5000");
            props.put("mail.smtp.timeout", "8000");
            props.put("mail.smtp.writetimeout", "8000");
            Session session = Session.getInstance(props);
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(properties.integrations().emailFrom()));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(recipient));
            message.setSubject(subject, "UTF-8");
            message.setText(body, "UTF-8");
            Transport.send(message, properties.integrations().smtpUser(), properties.integrations().smtpPassword());
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao enviar e-mail: " + ex.getMessage(), ex);
        }
    }
}
