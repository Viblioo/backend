package com.revibe.backend.application.ports.input.moderation;

import com.revibe.backend.application.ports.output.moderation.ReportCursor;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * @param next
 *            null si no hay más
 */
public record ReportPage(List<ReportView> items, @Nullable ReportCursor next) {
}
