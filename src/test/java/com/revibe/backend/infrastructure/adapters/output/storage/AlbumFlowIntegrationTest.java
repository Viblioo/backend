package com.revibe.backend.infrastructure.adapters.output.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.revibe.backend.application.ports.input.album.AlbumPage;
import com.revibe.backend.application.ports.input.album.CleanupAbandonedUploadsUseCase;
import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.ConfirmPhotoUploadUseCase;
import com.revibe.backend.application.ports.input.album.DeletePhotoCommand;
import com.revibe.backend.application.ports.input.album.DeletePhotoUseCase;
import com.revibe.backend.application.ports.input.album.GalleryPhotoView;
import com.revibe.backend.application.ports.input.album.GetAlbumQuery;
import com.revibe.backend.application.ports.input.album.GetAlbumUseCase;
import com.revibe.backend.application.ports.input.album.PhotoFileSpec;
import com.revibe.backend.application.ports.input.album.PhotoUploadTicket;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadCommand;
import com.revibe.backend.application.ports.input.album.RequestPhotoUploadUseCase;
import com.revibe.backend.application.ports.output.storage.FileStoragePort;
import com.revibe.backend.domain.exception.PhotoRejectedException;
import com.revibe.backend.domain.exception.PhotoUploadNotCompletedException;
import com.revibe.backend.domain.model.AlbumPhase;
import com.revibe.backend.domain.model.MediaType;
import com.revibe.backend.domain.model.PhotoStatus;
import com.revibe.backend.support.IntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * El álbum secreto de punta a punta contra PostgreSQL y el RustFS de docker-compose: pedir URL, subir con PUT como
 * haría la app, confirmar, ver la galería borrosa, revelarla, borrar. Necesita docker compose up (incluido
 * storage-init).
 */
class AlbumFlowIntegrationTest extends IntegrationTest {

    private static final String HASH = "LEHV6nWB2yk8pyo0adR*.7kCMdnj";
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Autowired
    private RequestPhotoUploadUseCase requestUpload;
    @Autowired
    private ConfirmPhotoUploadUseCase confirmUpload;
    @Autowired
    private GetAlbumUseCase getAlbum;
    @Autowired
    private DeletePhotoUseCase deletePhoto;
    @Autowired
    private CleanupAbandonedUploadsUseCase cleanup;
    @Autowired
    private FileStoragePort storage;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> users = new ArrayList<>();
    private UUID owner;
    private UUID friend;
    private UUID eventId;

    @BeforeEach
    void setUp() {
        owner = user();
        friend = user();
        // Plan en curso: empezó hace una hora y acaba dentro de una
        eventId = jdbc.queryForObject(
                """
                        INSERT INTO event (owner_id, title, category_id, starts_at, ends_at, visibility)
                        VALUES (?, 'Cena', (SELECT min(id) FROM category), now() - interval '1 hour', now() + interval '1 hour', 'private') RETURNING id
                        """,
                UUID.class, owner);
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'owner', 'accepted')",
                eventId, owner);
        jdbc.update(
                "INSERT INTO event_participant (event_id, user_id, role, status) VALUES (?, ?, 'member', 'accepted')",
                eventId, friend);
    }

    @AfterEach
    void cleanUp() {
        jdbc.query("""
                SELECT p.storage_key FROM photo p JOIN album a ON a.id = p.album_id WHERE a.event_id = ?
                UNION ALL
                SELECT p.poster_key FROM photo p JOIN album a ON a.id = p.album_id
                 WHERE a.event_id = ? AND p.poster_key IS NOT NULL
                """, (rs, n) -> rs.getString(1), eventId, eventId).forEach(storage::delete);
        jdbc.update("DELETE FROM event WHERE id = ?", eventId); // se lleva álbum, fotos y participantes
        users.forEach(id -> jdbc.update("DELETE FROM users WHERE id = ?", id));
    }

    @Test
    void uploadConfirmAndBlurredGalleryUntilTheEnd() throws Exception {
        byte[] jpeg = fakeJpeg(2048);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(PhotoFileSpec.photo("image/jpeg", jpeg.length, Instant.now())))).getFirst();

        // Antes de subir nada, confirmar dice que aún no ha llegado
        assertThatThrownBy(() -> confirm(ticket)).isInstanceOf(PhotoUploadNotCompletedException.class);

        assertThat(put(ticket, "image/jpeg", jpeg)).isEqualTo(200);
        assertThat(confirm(ticket).getStatus()).isEqualTo(PhotoStatus.READY);

        // Durante el plan: la ven los dos, ninguno con URL (ni quien la subió)
        for (UUID viewer : List.of(owner, friend)) {
            AlbumPage page = getAlbum.get(new GetAlbumQuery(eventId, viewer, null, null));
            assertThat(page.phase()).isEqualTo(AlbumPhase.OPEN);
            assertThat(page.totalPhotos()).isEqualTo(1);
            GalleryPhotoView photo = page.photos().getFirst();
            assertThat(photo.url()).isNull();
            assertThat(photo.blurHash()).isEqualTo(HASH);
            assertThat(photo.mine()).isEqualTo(viewer.equals(friend));
        }

        // Se acaba el plan: se revela y la URL firmada descarga la foto real
        jdbc.update("UPDATE event SET ends_at = now() - interval '1 second' WHERE id = ?", eventId);
        AlbumPage revealed = getAlbum.get(new GetAlbumQuery(eventId, owner, null, null));
        assertThat(revealed.phase()).isEqualTo(AlbumPhase.REVEALED);
        HttpResponse<byte[]> download = HTTP.send(HttpRequest.newBuilder(URI.create(revealed.photos().getFirst().url()))
                .build(), HttpResponse.BodyHandlers.ofByteArray());
        assertThat(download.statusCode()).isEqualTo(200);
        assertThat(download.body()).isEqualTo(jpeg);
    }

    @Test
    void videoWithItsPosterReadsTheDurationFromTheStoredFile() throws Exception {
        byte[] mp4 = fakeMp4(12_480);
        byte[] poster = fakeJpeg(3000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(new PhotoFileSpec("video/mp4", mp4.length, 12_000, "image/jpeg", (long) poster.length,
                        Instant.now()))))
                .getFirst();
        assertThat(ticket.posterUpload()).isNotNull();

        assertThat(put(ticket.upload().url(), "video/mp4", mp4)).isEqualTo(200);
        // Sin la portada aún no está terminado
        assertThatThrownBy(() -> confirm(ticket)).isInstanceOf(PhotoUploadNotCompletedException.class);
        assertThat(put(ticket.posterUpload().url(), "image/jpeg", poster)).isEqualTo(200);

        com.revibe.backend.domain.model.Photo video = confirm(ticket);
        assertThat(video.getStatus()).isEqualTo(PhotoStatus.READY);
        assertThat(video.getDurationMs()).isEqualTo(12_480); // leída del MP4 con peticiones Range a RustFS

        GalleryPhotoView during = getAlbum.get(new GetAlbumQuery(eventId, owner, null, null)).photos().getFirst();
        assertThat(during.mediaType()).isEqualTo(MediaType.VIDEO);
        assertThat(during.durationMs()).isEqualTo(12_480);
        assertThat(during.url()).isNull();
        assertThat(during.posterUrl()).isNull();

        jdbc.update("UPDATE event SET ends_at = now() - interval '1 second' WHERE id = ?", eventId);
        GalleryPhotoView revealed = getAlbum.get(new GetAlbumQuery(eventId, owner, null, null)).photos().getFirst();
        HttpResponse<byte[]> download = HTTP.send(HttpRequest.newBuilder(URI.create(revealed.posterUrl())).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(download.body()).isEqualTo(poster);
    }

    @Test
    void videoLongerThanThirtySecondsIsRejectedWithItsPoster() throws Exception {
        byte[] mp4 = fakeMp4(45_000); // la app dijo 20 s, pero el fichero dura 45
        byte[] poster = fakeJpeg(3000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(new PhotoFileSpec("video/mp4", mp4.length, 20_000, "image/jpeg", (long) poster.length,
                        Instant.now()))))
                .getFirst();
        put(ticket.upload().url(), "video/mp4", mp4);
        put(ticket.posterUpload().url(), "image/jpeg", poster);
        String key = storageKey(ticket.photoId());
        String posterKey = jdbc.queryForObject("SELECT poster_key FROM photo WHERE id = ?", String.class,
                ticket.photoId());

        assertThatThrownBy(() -> confirm(ticket)).isInstanceOf(PhotoRejectedException.class);
        assertThat(status(ticket.photoId())).isEqualTo("rejected");
        assertThat(storage.stat(key)).isEmpty();
        assertThat(storage.stat(posterKey)).isEmpty();
    }

    @Test
    void theStorageRefusesAnotherSizeOrType() throws Exception {
        byte[] jpeg = fakeJpeg(1000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(PhotoFileSpec.photo("image/jpeg", jpeg.length, Instant.now())))).getFirst();

        // La firma incluye tamaño y tipo: subir otra cosa no llega a guardarse
        assertThat(put(ticket, "image/jpeg", fakeJpeg(5000))).isEqualTo(403);
        assertThat(put(ticket, "image/png", jpeg)).isEqualTo(403);
        assertThat(storage.stat(storageKey(ticket.photoId()))).isEmpty();
    }

    @Test
    void mismatchFoundOnConfirmRejectsAndRemovesTheFile() throws Exception {
        byte[] jpeg = fakeJpeg(1000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(PhotoFileSpec.photo("image/jpeg", jpeg.length, Instant.now())))).getFirst();
        assertThat(put(ticket, "image/jpeg", jpeg)).isEqualTo(200);
        // Simula que lo guardado no es lo que se pidió (p. ej. un almacén que no respeta la firma)
        jdbc.update("UPDATE photo SET size_bytes = 999 WHERE id = ?", ticket.photoId());

        assertThatThrownBy(() -> confirm(ticket)).isInstanceOf(PhotoRejectedException.class);
        assertThat(status(ticket.photoId())).isEqualTo("rejected"); // se guarda aunque la petición falle
        assertThat(storage.stat(storageKey(ticket.photoId()))).isEmpty();
    }

    @Test
    void deleteHidesThePhotoAndRemovesTheFile() throws Exception {
        byte[] jpeg = fakeJpeg(1000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(PhotoFileSpec.photo("image/jpeg", jpeg.length, Instant.now())))).getFirst();
        put(ticket, "image/jpeg", jpeg);
        confirm(ticket);

        deletePhoto.delete(new DeletePhotoCommand(eventId, ticket.photoId(), owner)); // el organizador puede

        assertThat(getAlbum.get(new GetAlbumQuery(eventId, friend, null, null)).totalPhotos()).isZero();
        assertThat(storage.stat(storageKey(ticket.photoId()))).isEmpty();
    }

    @Test
    void abandonedUploadsAreCleaned() throws Exception {
        byte[] jpeg = fakeJpeg(1000);
        PhotoUploadTicket ticket = requestUpload.request(new RequestPhotoUploadCommand(eventId, friend,
                List.of(PhotoFileSpec.photo("image/jpeg", jpeg.length, Instant.now())))).getFirst();
        put(ticket, "image/jpeg", jpeg); // subida pero nunca confirmada
        jdbc.update("UPDATE photo SET created_at = now() - interval '2 hours' WHERE id = ?", ticket.photoId());
        String key = storageKey(ticket.photoId());

        assertThat(cleanup.cleanup()).isGreaterThanOrEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM photo WHERE id = ?", Integer.class, ticket.photoId()))
                .isZero();
        assertThat(storage.stat(key)).isEmpty();
    }

    private com.revibe.backend.domain.model.Photo confirm(PhotoUploadTicket ticket) {
        return confirmUpload.confirm(new ConfirmPhotoUploadCommand(eventId, ticket.photoId(), friend, 2048, 1536,
                HASH));
    }

    private static int put(PhotoUploadTicket ticket, String contentType, byte[] body) throws Exception {
        return put(ticket.upload().url(), contentType, body);
    }

    private static int put(String url, String contentType, byte[] body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", contentType)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return HTTP.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String storageKey(UUID photoId) {
        return jdbc.queryForObject("SELECT storage_key FROM photo WHERE id = ?", String.class, photoId);
    }

    private String status(UUID photoId) {
        return jdbc.queryForObject("SELECT status FROM photo WHERE id = ?", String.class, photoId);
    }

    private UUID user() {
        String name = "album_" + UUID.randomUUID().toString().substring(0, 8);
        UUID id = jdbc.queryForObject("""
                INSERT INTO users (username, email, password_hash, first_name, birth_date, status)
                VALUES (?, ?, 'x', 'Test', DATE '2000-01-01', 'active') RETURNING id
                """, UUID.class, name, name + "@example.com");
        users.add(id);
        return id;
    }

    /** Un MP4 mínimo: ftyp, mdat con relleno y moov al final con la duración en mvhd (timescale 1000). */
    private static byte[] fakeMp4(int durationMs) {
        java.nio.ByteBuffer mvhd = java.nio.ByteBuffer.allocate(8 + 100);
        mvhd.putInt(108).put("mvhd".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1));
        mvhd.putInt(0).putInt(0).putInt(0).putInt(1000).putInt(durationMs);
        java.nio.ByteBuffer file = java.nio.ByteBuffer.allocate(24 + 8 + 4096 + 8 + 108);
        file.putInt(24).put("ftypisom".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)).put(new byte[12]);
        file.putInt(8 + 4096).put("mdat".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)).put(new byte[4096]);
        file.putInt(8 + 108).put("moov".getBytes(java.nio.charset.StandardCharsets.ISO_8859_1)).put(mvhd.array());
        return file.array();
    }

    private static byte[] fakeJpeg(int size) {
        byte[] bytes = new byte[size];
        new java.util.Random(size).nextBytes(bytes);
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        return bytes;
    }
}
