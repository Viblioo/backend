package com.revibe.backend.infrastructure.adapters.output.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.OptionalInt;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class Mp4DurationTest {

    @Test
    void readsTheDurationWhenMoovIsAtTheStart() {
        byte[] mp4 = concat(box("ftyp", new byte[16]), box("moov", mvhdV0(1000, 12_480)), box("mdat", new byte[500]));

        assertThat(Mp4Duration.read(reader(mp4))).hasValue(12_480);
    }

    @Test
    void readsTheDurationWhenMoovIsAtTheEndWithoutDownloadingTheVideo() {
        byte[] mdat = new byte[2_000_000];
        byte[] mp4 = concat(box("ftyp", new byte[16]), box("free", new byte[8]), box("mdat", mdat),
                box("moov", concat(box("udta", new byte[40]), mvhdV0(90_000, 90_000 * 29))));
        AtomicInteger bytesRead = new AtomicInteger();

        OptionalInt duration = Mp4Duration.read((offset, length) -> {
            byte[] part = slice(mp4, offset, length);
            bytesRead.addAndGet(part.length);
            return part;
        });

        assertThat(duration).hasValue(29_000);
        assertThat(bytesRead.get()).isLessThan(200); // solo cabeceras, ni un byte del vídeo
    }

    @Test
    void readsVersionOneHeaders() {
        byte[] mp4 = concat(box("ftyp", new byte[16]), box("moov", mvhdV1(600, 600L * 31)));

        assertThat(Mp4Duration.read(reader(mp4))).hasValue(31_000);
    }

    @Test
    void notAnMp4() {
        byte[] jpeg = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0, 1};

        assertThat(Mp4Duration.read(reader(jpeg))).isEmpty();
        assertThat(Mp4Duration.read(reader(new byte[0]))).isEmpty();
    }

    @Test
    void mp4WithoutMoovOrWithUnknownDuration() {
        assertThat(Mp4Duration.read(reader(concat(box("ftyp", new byte[16]), box("mdat", new byte[64]))))).isEmpty();

        byte[] unknown = mvhdV0(1000, 0);
        ByteBuffer.wrap(unknown).putInt(8 + 16, 0xFFFFFFFF);
        assertThat(Mp4Duration.read(reader(concat(box("ftyp", new byte[16]), box("moov", unknown))))).isEmpty();
    }

    @Test
    void brokenBoxSizesDoNotLoopForever() {
        byte[] broken = concat(box("ftyp", new byte[16]), new byte[]{0, 0, 0, 4, 'm', 'd', 'a', 't'});

        assertThat(Mp4Duration.read(reader(broken))).isEmpty();
    }

    private static Mp4Duration.RangeReader reader(byte[] file) {
        return (offset, length) -> slice(file, offset, length);
    }

    private static byte[] slice(byte[] file, long offset, int length) {
        if (offset >= file.length) {
            return new byte[0];
        }
        return Arrays.copyOfRange(file, (int) offset, (int) Math.min(file.length, offset + length));
    }

    private static byte[] mvhdV0(int timescale, int duration) {
        ByteBuffer body = ByteBuffer.allocate(100);
        body.putInt(0); // versión 0 y flags
        body.putInt(0).putInt(0); // creación y modificación
        body.putInt(timescale).putInt(duration);
        return box("mvhd", body.array());
    }

    private static byte[] mvhdV1(int timescale, long duration) {
        ByteBuffer body = ByteBuffer.allocate(112);
        body.put((byte) 1).put(new byte[3]);
        body.putLong(0).putLong(0);
        body.putInt(timescale).putLong(duration);
        return box("mvhd", body.array());
    }

    private static byte[] box(String type, byte[] body) {
        ByteBuffer box = ByteBuffer.allocate(8 + body.length);
        box.putInt(8 + body.length).put(type.getBytes(StandardCharsets.ISO_8859_1)).put(body);
        return box.array();
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }
}
