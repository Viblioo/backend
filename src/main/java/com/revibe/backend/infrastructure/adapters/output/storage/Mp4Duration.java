package com.revibe.backend.infrastructure.adapters.output.storage;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.OptionalInt;

/**
 * Saca la duración de un MP4 leyendo solo las cabeceras de sus cajas (ISO BMFF): ftyp, luego salta de caja en caja
 * hasta moov y dentro de moov busca mvhd, que guarda timescale y duración. Unos pocos KB aunque el vídeo ocupe 40 MB, y
 * funciona tanto con moov al principio (faststart) como al final.
 */
final class Mp4Duration {

    /** Lee {@code length} bytes desde {@code offset}; puede devolver menos al final del fichero. */
    @FunctionalInterface
    interface RangeReader {
        byte[] read(long offset, int length);
    }

    /** Cajas que se recorren como mucho en cada nivel: un MP4 normal tiene 3 o 4 arriba. */
    private static final int MAX_BOXES = 64;
    private static final int HEADER = 16; // tamaño (4) + tipo (4) + tamaño largo opcional (8)
    private static final int MVHD_BODY = 32; // versión 1, la más larga, hasta la duración incluida

    private Mp4Duration() {
    }

    static OptionalInt read(RangeReader reader) {
        Box first = box(reader, 0, Long.MAX_VALUE);
        if (first == null || !first.type.equals("ftyp")) {
            return OptionalInt.empty();
        }
        Box moov = find(reader, 0, Long.MAX_VALUE, "moov");
        if (moov == null) {
            return OptionalInt.empty();
        }
        Box mvhd = find(reader, moov.bodyStart(), moov.end(), "mvhd");
        if (mvhd == null) {
            return OptionalInt.empty();
        }
        return parseMvhd(reader.read(mvhd.bodyStart(), MVHD_BODY));
    }

    /** La primera caja de tipo {@code type} entre {@code start} y {@code end}, o null. */
    private static Box find(RangeReader reader, long start, long end, String type) {
        long offset = start;
        for (int i = 0; i < MAX_BOXES && offset < end; i++) {
            Box box = box(reader, offset, end);
            if (box == null) {
                return null;
            }
            if (box.type.equals(type)) {
                return box;
            }
            offset = box.end();
        }
        return null;
    }

    private static Box box(RangeReader reader, long offset, long limit) {
        byte[] header = reader.read(offset, HEADER);
        if (header.length < 8) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(header);
        long size = Integer.toUnsignedLong(buffer.getInt());
        String type = new String(header, 4, 4, StandardCharsets.ISO_8859_1);
        int headerLength = 8;
        if (size == 1) {
            if (header.length < 16) {
                return null;
            }
            size = buffer.getLong(8);
            headerLength = 16;
        } else if (size == 0) {
            // Llega hasta el final del fichero (o del padre): solo puede ser la última caja
            size = limit == Long.MAX_VALUE ? Long.MAX_VALUE - offset : limit - offset;
        }
        if (size < headerLength) {
            return null;
        }
        return new Box(type, offset, headerLength, size);
    }

    private static OptionalInt parseMvhd(byte[] body) {
        if (body.length < 4) {
            return OptionalInt.empty();
        }
        ByteBuffer buffer = ByteBuffer.wrap(body);
        int version = body[0];
        long timescale;
        long duration;
        if (version == 1) {
            if (body.length < 32) {
                return OptionalInt.empty();
            }
            timescale = Integer.toUnsignedLong(buffer.getInt(20));
            duration = buffer.getLong(24);
        } else {
            if (body.length < 20) {
                return OptionalInt.empty();
            }
            timescale = Integer.toUnsignedLong(buffer.getInt(12));
            duration = Integer.toUnsignedLong(buffer.getInt(16));
            if (duration == 0xFFFFFFFFL) {
                return OptionalInt.empty(); // duración desconocida
            }
        }
        if (timescale == 0 || duration <= 0) {
            return OptionalInt.empty();
        }
        long millis = duration * 1000 / timescale;
        return millis > 0 && millis <= Integer.MAX_VALUE ? OptionalInt.of((int) millis) : OptionalInt.empty();
    }

    private record Box(String type, long start, int headerLength, long size) {

        long bodyStart() {
            return start + headerLength;
        }

        long end() {
            return start + size;
        }
    }
}
