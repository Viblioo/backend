package com.revibe.backend.infrastructure.adapters.output.email;

import com.revibe.backend.application.ports.output.auth.EmailSenderPort;
import jakarta.mail.MessagingException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Un metodo por email: cada uno junta bloques de EmailLayout y lo envía por SMTP (Brevo) con Spring Mail.
 */
@Slf4j
@Component
public class EmailService implements EmailSenderPort {

    private final JavaMailSender mailSender;
    private final String from;
    private final String activationUrl;
    private final EmailBranding branding = EmailBranding.revibe();

    public EmailService(JavaMailSender mailSender,
            @Value("${revibe.mail.from}")
            String from,
            @Value("${revibe.mail.activation-url}")
            String activationUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.activationUrl = activationUrl;
    }

    @Override
    public void sendActivation(String to, String code) {
        String link = UriComponentsBuilder.fromUriString(activationUrl)
                .queryParam("code", code)
                .build()
                .toUriString();

        var email = EmailLayout.with(branding)
                .preheader("Confirma tu email para empezar a usar Revibe")
                .title("¡Bienvenido a Revibe!")
                .paragraph("Pulsa el botón para activar tu cuenta. El enlace caduca en 1 hora; si caduca, "
                        + "puedes pedir otro desde la app.")
                .button("Activar cuenta", link)
                .fallbackLink(link)
                .note("Si no has creado una cuenta, ignora este correo.")
                .render();

        send(to, "Activa tu cuenta de Revibe", email);
    }

    @Override
    public void sendPasswordReset(String to, String code) {
        var email = EmailLayout.with(branding)
                .preheader("Tu código para cambiar la contraseña de Revibe")
                .title("Recupera tu contraseña")
                .paragraph("Introduce este código en la app para elegir una contraseña nueva. Caduca en 15 minutos.")
                .code(code)
                .note("Si no lo has pedido tú, ignora este correo: tu contraseña no cambiará. Nunca te pediremos "
                        + "este código por teléfono ni por mensaje.")
                .render();

        send(to, code + " es tu código de Revibe", email);
    }

    @Override
    public void sendEmailChangeCode(String to, String code) {
        var email = EmailLayout.with(branding)
                .preheader("Confirma tu nuevo email de Revibe")
                .title("Confirma tu nuevo email")
                .paragraph("Introduce este código en la app para usar esta dirección en tu cuenta de Revibe. Caduca "
                        + "en 15 minutos.")
                .code(code)
                .note("Si no lo has pedido tú, ignora este correo: no cambiará nada.")
                .render();

        send(to, code + " es tu código de Revibe", email);
    }

    @Override
    public void sendEmailChanged(String to, String newEmail) {
        var email = EmailLayout.with(branding)
                .preheader("El email de tu cuenta de Revibe ha cambiado")
                .title("Tu email ha cambiado")
                .paragraph("El email de tu cuenta de Revibe ahora es " + maskEmail(newEmail) + ". Desde ahora los "
                        + "avisos y la recuperación de contraseña irán a esa dirección.")
                .note("Si no has sido tú, recupera tu cuenta cuanto antes cambiando la contraseña.")
                .render();

        send(to, "El email de tu cuenta de Revibe ha cambiado", email);
    }

    /** "maria.lopez@gmail.com" -> "ma***@gmail.com": que el aviso no regale la dirección nueva a quien lea el viejo. */
    static String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at < 1) {
            return "***";
        }
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }

    private void send(String to, String subject, RenderedEmail email) {
        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(email.text(), email.html());
            // addInline siempre después de setText (lo exige MimeMessageHelper)
            for (var image : email.inlineImages().entrySet()) {
                helper.addInline(image.getKey(), image.getValue());
            }
            mailSender.send(message);
            // Sin el asunto: en los de código lleva el código
            log.info("Email enviado a {}", maskEmail(to));
        } catch (MessagingException e) {
            // Sin el asunto: acabaría en los logs, y en los de código lleva el código
            throw new MailSendException("No se pudo construir el email", e);
        }
    }
}
