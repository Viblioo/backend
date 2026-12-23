package com.revibe.backend.application.ports.output.discovery;

/** Un círculo en el mapa: el centro en grados y el radio en kilómetros. */
public record GeoArea(double lat, double lon, double radiusKm) {
}
