package it.mlf.fotobatch.service;

import it.mlf.fotobatch.model.TagExportItem;
import it.mlf.fotobatch.model.TagExportPayload;
import it.mlf.fotobatch.repository.PhotoMetadataRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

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

    private String csvEscape(String value) {
        if (value == null) {
            return "\"\"";
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
