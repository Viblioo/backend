package com.revibe.backend.infrastructure.adapters.output.push;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.AndroidNotification;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.BatchResponse;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import com.google.firebase.messaging.SendResponse;
import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.notification.PushSenderPort;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/** Push con Firebase Cloud Messaging (Android, y iOS a través de APNs). Lo crea PushConfig si hay credenciales. */
@Slf4j
@RequiredArgsConstructor
public class FirebasePushSenderAdapter implements PushSenderPort, AutoCloseable {

    /** Máximo de tokens por llamada que admite el SDK. */
    private static final int MAX_BATCH = 500;

    private final FirebaseApp app;

    @Override
    public List<PushResult> send(List<String> pushTokens, PushMessage message) {
        List<PushResult> results = new ArrayList<>(pushTokens.size());
        for (int from = 0; from < pushTokens.size(); from += MAX_BATCH) {
            results.addAll(sendBatch(pushTokens.subList(from, Math.min(from + MAX_BATCH, pushTokens.size())), message));
        }
        return results;
    }

    private List<PushResult> sendBatch(List<String> tokens, PushMessage message) {
        BatchResponse response;
        try {
            response = FirebaseMessaging.getInstance(app).sendEachForMulticast(build(tokens, message));
        } catch (FirebaseMessagingException e) {
            log.warn("Firebase ha rechazado un envío a {} móviles", tokens.size(), e);
            return tokens.stream().map(token -> new PushResult(token, PushResult.Status.FAILED)).toList();
        }
        // Las respuestas vienen en el mismo orden que los tokens
        List<PushResult> results = new ArrayList<>(tokens.size());
        for (int i = 0; i < tokens.size(); i++) {
            results.add(new PushResult(tokens.get(i), statusOf(response.getResponses().get(i))));
        }
        return results;
    }

    private static PushResult.Status statusOf(SendResponse response) {
        if (response.isSuccessful()) {
            return PushResult.Status.SENT;
        }
        MessagingErrorCode code = response.getException().getMessagingErrorCode();
        if (code == MessagingErrorCode.UNREGISTERED || code == MessagingErrorCode.INVALID_ARGUMENT) {
            return PushResult.Status.INVALID_TOKEN;
        }
        log.warn("Fallo de Firebase al mandar un push: {} ({})", code, response.getException().getMessage());
        return PushResult.Status.FAILED;
    }

    private static MulticastMessage build(List<String> tokens, PushMessage message) {
        var android = AndroidNotification.builder().setSound("default");
        var apns = ApnsConfig.builder().setAps(Aps.builder().setSound("default").build());
        if (message.replaceKey() != null) {
            android.setTag(message.replaceKey());
            apns.putHeader("apns-collapse-id", message.replaceKey()); // como mucho 64 bytes
        }
        return MulticastMessage.builder()
                .addAllTokens(tokens)
                .setNotification(Notification.builder().setTitle(message.title()).setBody(message.body()).build())
                .putAllData(message.data())
                .setAndroidConfig(AndroidConfig.builder()
                        .setPriority(AndroidConfig.Priority.HIGH)
                        .setNotification(android.build())
                        .build())
                .setApnsConfig(apns.build())
                .build();
    }

    @Override
    public void close() {
        app.delete();
    }
}
