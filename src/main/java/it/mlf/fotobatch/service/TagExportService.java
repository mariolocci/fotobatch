package it.mlf.fotobatch.service;

import it.mlf.fotobatch.model.TagExportItem;
import it.mlf.fotobatch.model.TagExportPayload;
import it.mlf.fotobatch.model.TagImportResult;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Log4j2
public class TagExportService {

    private static final DateTimeFormatter TS_FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final PhotoMetadataRepository photoMetadataRepository;

    @Transactional(readOnly = true)
    public TagExportPayload buildExportPayload() {
        List<TagExportItem> items = photoMetadataRepository.findAll().stream()
                .map(entity -> new TagExportItem(entity.getFilePath(), entity.getManualTagList()))
                .filter(item -> !item.tags().isEmpty())
                .sorted(Comparator.comparing(TagExportItem::filePath, String.CASE_INSENSITIVE_ORDER))
                .toList();

        int assignments = items.stream().mapToInt(item -> item.tags().size()).sum();
        TagExportPayload payload = new TagExportPayload(
                OffsetDateTime.now(ZoneOffset.UTC).format(TS_FORMAT),
                items.size(),
                assignments,
                items
        );
        log.info("Prepared tag export taggedPhotos={} tagAssignments={}", payload.taggedPhotos(), payload.tagAssignments());
        return payload;
    }

    public String toCsv(TagExportPayload payload) {
        StringBuilder csv = new StringBuilder("filePath,tag\n");
        for (TagExportItem item : payload.items()) {
            for (String tag : item.tags()) {
                csv.append(csvEscape(item.filePath()))
                        .append(',')
                        .append(csvEscape(tag))
                        .append('\n');
            }
        }
        return csv.toString();
    }

    @Transactional
    public TagImportResult importFromPayload(TagExportPayload payload) {
        if (payload == null || payload.items() == null) {
            return new TagImportResult(0, 0, 0, 0, 0);
        }

        int taggedPhotos = 0;
        int processedAssignments = 0;
        int updatedAssignments = 0;
        int skippedAssignments = 0;
        int missingPhotos = 0;

        for (TagExportItem item : payload.items()) {
            if (item == null || item.filePath() == null || item.filePath().isBlank()) {
                continue;
            }
            if (item.tags() == null || item.tags().isEmpty()) {
                continue;
            }

            List<String> tags = item.tags().stream()
                    .filter(tag -> tag != null && !tag.isBlank())
                    .toList();
            if (tags.isEmpty()) {
                continue;
            }
            processedAssignments += tags.size();

            var photo = photoMetadataRepository.findByFilePath(item.filePath().trim());
            if (photo.isEmpty()) {
                missingPhotos++;
                skippedAssignments += tags.size();
                continue;
            }

            taggedPhotos++;
            for (String tag : tags) {
                if (photo.get().addManualTag(tag)) {
                    updatedAssignments++;
                } else {
                    skippedAssignments++;
                }
            }
        }

        TagImportResult result = new TagImportResult(
                taggedPhotos,
                processedAssignments,
                updatedAssignments,
                skippedAssignments,
                missingPhotos
        );
        log.info("Imported tags taggedPhotos={} processedAssignments={} updatedAssignments={} skippedAssignments={} missingPhotos={}",
                result.taggedPhotos(),
                result.processedAssignments(),
                result.updatedAssignments(),
                result.skippedAssignments(),
                result.missingPhotos());
        return result;
    }

    public TagExportPayload parseCsv(String csv) {
        if (csv == null || csv.isBlank()) {
            return new TagExportPayload(
                    OffsetDateTime.now(ZoneOffset.UTC).format(TS_FORMAT),
                    0,
                    0,
                    List.of()
            );
        }

        Map<String, List<String>> tagsByPath = new LinkedHashMap<>();
        int assignments = 0;
        String[] lines = csv.split("\\R");
        boolean headerSkipped = false;
        for (String line : lines) {
            if (line == null || line.isBlank()) {
                continue;
            }

            if (!headerSkipped) {
                headerSkipped = true;
                String normalizedHeader = line.trim().toLowerCase(Locale.ROOT);
                if ("filepath,tag".equals(normalizedHeader) || "\"filepath\",\"tag\"".equals(normalizedHeader)) {
                    continue;
                }
            }

            List<String> columns = parseCsvLine(line);
            if (columns.size() < 2) {
                continue;
            }

            String filePath = normalizeImportValue(columns.getFirst());
            String tag = normalizeImportValue(columns.get(1));
            if (filePath == null || tag == null) {
                continue;
            }

            tagsByPath.computeIfAbsent(filePath, ignored -> new ArrayList<>()).add(tag);
            assignments++;
        }

        List<TagExportItem> items = tagsByPath.entrySet().stream()
                .map(entry -> new TagExportItem(entry.getKey(), entry.getValue()))
                .toList();

        return new TagExportPayload(
                OffsetDateTime.now(ZoneOffset.UTC).format(TS_FORMAT),
                items.size(),
                assignments,
                items
        );
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    current.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                values.add(current.toString());
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        values.add(current.toString());
        return values;
    }

    private String normalizeImportValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }
}
