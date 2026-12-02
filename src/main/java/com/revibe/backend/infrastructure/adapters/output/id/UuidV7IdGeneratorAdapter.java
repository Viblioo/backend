package com.revibe.backend.infrastructure.adapters.output.id;

import com.fasterxml.uuid.Generators;
import com.fasterxml.uuid.impl.TimeBasedEpochGenerator;
import com.revibe.backend.application.ports.output.chat.ChatMessageIdGeneratorPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** UUIDv7 con java-uuid-generator (Java 25 todavía no los genera). */
@Component
public class UuidV7IdGeneratorAdapter implements ChatMessageIdGeneratorPort {

    /** Thread-safe: una instancia para toda la app. */
    private static final TimeBasedEpochGenerator GENERATOR = Generators.timeBasedEpochGenerator();

    @Override
    public UUID next() {
        return GENERATOR.generate();
    }
}
