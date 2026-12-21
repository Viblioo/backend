package com.revibe.backend.application.service.notification;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.revibe.backend.application.ports.output.notification.PushMessage;
import com.revibe.backend.application.ports.output.notification.PushResult;
import com.revibe.backend.application.ports.output.notification.PushSenderPort;
import com.revibe.backend.application.ports.output.notification.UserDeviceRepositoryPort;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PushDispatcherTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final PushMessage MESSAGE = new PushMessage("t", "b", Map.of(), null);

    @Mock
    private UserDeviceRepositoryPort devices;
    @Mock
    private PushSenderPort sender;

    private final List<UUID> users = List.of(UUID.randomUUID());
    private PushDispatcher dispatcher;

    @BeforeEach
    void setUp() {
        dispatcher = new PushDispatcher(devices, sender, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void deletesInvalidTokensAndMarksTheOnesThatFail() {
        when(devices.findPushTokens(users, "chat")).thenReturn(List.of("ok", "old", "down"));
        when(sender.send(List.of("ok", "old", "down"), MESSAGE)).thenReturn(List.of(
                new PushResult("ok", PushResult.Status.SENT),
                new PushResult("old", PushResult.Status.INVALID_TOKEN),
                new PushResult("down", PushResult.Status.FAILED)));

        dispatcher.send(users, "chat", MESSAGE);

        verify(devices).deleteTokens(List.of("old"));
        verify(devices).markFailed(List.of("down"), NOW);
    }

    @Test
    void touchesNothingWhenEverythingIsSent() {
        when(devices.findPushTokens(users, "chat")).thenReturn(List.of("ok"));
        when(sender.send(any(), any())).thenReturn(List.of(new PushResult("ok", PushResult.Status.SENT)));

        dispatcher.send(users, "chat", MESSAGE);

        verify(devices).findPushTokens(users, "chat");
        verifyNoMoreInteractions(devices);
    }

    @Test
    void withoutDevicesOrUsersItDoesNotCallTheSender() {
        when(devices.findPushTokens(users, "chat")).thenReturn(List.of());
        dispatcher.send(users, "chat", MESSAGE);
        dispatcher.send(List.of(), "follow", MESSAGE);

        verify(devices, never()).findPushTokens(List.of(), "follow");
        verifyNoInteractions(sender);
    }
}
