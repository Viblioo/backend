package com.revibe.backend.infrastructure.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.revibe.backend.application.ports.output.notification.PushSenderPort;
import com.revibe.backend.infrastructure.adapters.output.push.FirebasePushSenderAdapter;
import com.revibe.backend.infrastructure.adapters.output.push.LogPushSenderAdapter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Elige cómo se mandan los push: con FIREBASE_CREDENTIALS_FILE (el JSON de la cuenta de servicio), por Firebase; sin
 * ella, solo al log. Si la ruta está puesta pero el fichero no se puede leer, la app no arranca: mejor que quedarse sin
 * push en producción sin que nadie lo note.
 */
@Configuration
public class PushConfig {

    private static final String APP_NAME = "revibe-push";
    private static final int TIMEOUT_MS = 10_000;

    @Bean
    PushSenderPort pushSender(@Value("${revibe.push.firebase-credentials-file:}")
    String credentialsFile) throws IOException {
        if (credentialsFile.isBlank()) {
            return new LogPushSenderAdapter();
        }
        try (InputStream json = Files.newInputStream(Path.of(credentialsFile.strip()))) {
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(GoogleCredentials.fromStream(json))
                    .setConnectTimeout(TIMEOUT_MS)
                    .setReadTimeout(TIMEOUT_MS)
                    .build();
            return new FirebasePushSenderAdapter(FirebaseApp.initializeApp(options, APP_NAME));
        }
    }
}
