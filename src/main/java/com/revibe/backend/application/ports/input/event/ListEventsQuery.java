package com.revibe.backend.application.ports.input.event;

import java.util.UUID;
import org.springframework.lang.Nullable;

/** Lista de planes del mapa: quién la pide y cuántos como mucho (null = 50 por defecto). */
public record ListEventsQuery(UUID viewerId, @Nullable
Integer limit) {
}
