package timeeval.config;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

/** Shared YAML/JSON reading with short, readable error messages. */
final class StructuredText {

    private static final ObjectMapper MAPPER = new YAMLMapper();

    private StructuredText() {}

    /**
     * Reads the text into the given type.
     *
     * @throws IllegalArgumentException with a one-line reason when the text is malformed or has the wrong shape
     */
    static <T> T read(String text, Class<T> type, String expectedShape) {
        try {
            JsonNode root = MAPPER.readTree(text);
            if (root == null || !root.isObject()) {
                throw new IllegalArgumentException("expected " + expectedShape);
            }
            return MAPPER.treeToValue(root, type);
        } catch (JsonProcessingException e) {
            String reason = e.getOriginalMessage().lines().findFirst().orElse("invalid content");
            int detail = reason.indexOf(" (class ");
            if (detail > 0) {
                reason = reason.substring(0, detail);
            }
            boolean hasLine = e.getLocation() != null && e.getLocation().getLineNr() > 0;
            throw new IllegalArgumentException(reason + (hasLine ? " (line " + e.getLocation().getLineNr() + ")" : ""));
        }
    }
}
