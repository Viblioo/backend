package com.revibe.backend.application.ports.input.moderation;

import com.revibe.backend.application.ports.output.moderation.ReportEntry;
import java.util.List;

/** Una denuncia con las URLs de las fotos de lo denunciado. */
public record ReportView(ReportEntry entry, List<String> photoUrls) {
}
