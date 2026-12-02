package com.revibe.backend.application.ports.output.chat;

import java.util.UUID;

/** Ids de los mensajes del chat. En un puerto para poder fijarlos en los tests. */
public interface ChatMessageIdGeneratorPort {

    /** Un UUIDv7 nuevo: ordena por tiempo, así sirve de cursor para paginar. */
    UUID next();
}
