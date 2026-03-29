package soc;

import soc.enums.Priority;
import soc.enums.Role;
import soc.enums.Severity;
import soc.enums.Status;
import soc.models.AuditLog;
import soc.models.Incident;
import soc.models.Note;
import soc.models.User;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LocalJsonDatabaseStorage {
    private static final Path DB_FILE = Path.of("soc_data.json");
    private static final Path BACKUP_DIR = Path.of("backups");
    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    public void loadInto(FakeDatabase database) {
        if (!Files.exists(DB_FILE)) return;
        try {
            String raw = Files.readString(DB_FILE, StandardCharsets.UTF_8);
            applyRawJson(database, raw);
        } catch (IOException | RuntimeException ignored) {
        }
    }

    public void save(FakeDatabase database) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("userSequence", database.getUserSequence());
        root.put("incidentSequence", database.getIncidentSequence());
        root.put("users", serializeUsers(database.getUsers()));
        root.put("incidents", serializeIncidents(database.getIncidents()));
        root.put("auditLogs", serializeAuditLogs(database.getAuditLogs()));

        try {
            String json = Json.stringify(root);
            Path parent = DB_FILE.getParent();
            if (parent != null) Files.createDirectories(parent);
            Path tempFile = Paths.get(DB_FILE.toString() + ".tmp");
            Files.writeString(tempFile, json, StandardCharsets.UTF_8);
            Files.move(tempFile, DB_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
        }
    }

    public String backup(String label) {
        if (!Files.exists(DB_FILE)) {
            return "Backup skipped: no database file yet.";
        }
        String cleanLabel = sanitizeLabel(label);
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path outputFile = BACKUP_DIR.resolve(cleanLabel + "_" + stamp + ".json");
        try {
            Files.createDirectories(BACKUP_DIR);
            Files.copy(DB_FILE, outputFile, StandardCopyOption.REPLACE_EXISTING);
            return "Backup created: " + outputFile.toAbsolutePath();
        } catch (IOException ex) {
            return "Backup failed: " + ex.getMessage();
        }
    }

    public String restore(FakeDatabase database, String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "Restore failed: missing file name.";
        }
        Path input = resolveBackupPath(fileName.trim());
        if (!Files.exists(input)) {
            return "Restore failed: file not found -> " + input.toAbsolutePath();
        }
        try {
            String raw = Files.readString(input, StandardCharsets.UTF_8);
            applyRawJson(database, raw);
            save(database);
            return "Database restored from: " + input.toAbsolutePath();
        } catch (IOException | RuntimeException ex) {
            return "Restore failed: " + ex.getMessage();
        }
    }

    public String getDatabaseFilePath() {
        return DB_FILE.toAbsolutePath().toString();
    }

    public String getBackupDirectoryPath() {
        return BACKUP_DIR.toAbsolutePath().toString();
    }

    public boolean databaseFileExists() {
        return Files.exists(DB_FILE);
    }

    public String validateCurrentDatabase() {
        if (!Files.exists(DB_FILE)) {
            return "Validation failed: database file does not exist yet.";
        }
        try {
            String raw = Files.readString(DB_FILE, StandardCharsets.UTF_8);
            return validateRaw(raw, DB_FILE.toAbsolutePath().toString());
        } catch (IOException ex) {
            return "Validation failed: " + ex.getMessage();
        }
    }

    public String validateFile(String filePath) {
        Path input = resolveAnyPath(filePath);
        if (input == null) {
            return "Validation failed: missing file path.";
        }
        if (!Files.exists(input)) {
            return "Validation failed: file not found -> " + input.toAbsolutePath();
        }
        try {
            String raw = Files.readString(input, StandardCharsets.UTF_8);
            return validateRaw(raw, input.toAbsolutePath().toString());
        } catch (IOException ex) {
            return "Validation failed: " + ex.getMessage();
        }
    }

    public String exportTo(String filePath) {
        if (!Files.exists(DB_FILE)) {
            return "Export failed: database file does not exist yet.";
        }
        Path target = resolveAnyPath(filePath);
        if (target == null) {
            return "Export failed: missing file path.";
        }
        try {
            Path parent = target.getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.copy(DB_FILE, target, StandardCopyOption.REPLACE_EXISTING);
            return "Database exported to: " + target.toAbsolutePath();
        } catch (IOException ex) {
            return "Export failed: " + ex.getMessage();
        }
    }

    public String importFrom(FakeDatabase database, String filePath) {
        Path input = resolveAnyPath(filePath);
        if (input == null) {
            return "Import failed: missing file path.";
        }
        if (!Files.exists(input)) {
            return "Import failed: file not found -> " + input.toAbsolutePath();
        }
        try {
            String raw = Files.readString(input, StandardCharsets.UTF_8);
            applyRawJson(database, raw);
            save(database);
            return "Database imported from: " + input.toAbsolutePath();
        } catch (IOException | RuntimeException ex) {
            return "Import failed: " + ex.getMessage();
        }
    }

    public List<String> listBackupFiles() {
        List<String> names = new ArrayList<>();
        if (!Files.exists(BACKUP_DIR)) return names;
        try (var stream = Files.list(BACKUP_DIR)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".json"))
                    .sorted(Comparator.comparingLong(this::lastModifiedSafe).reversed())
                    .forEach(path -> names.add(path.getFileName().toString()));
        } catch (IOException ignored) {
        }
        return names;
    }

    public String restoreLatest(FakeDatabase database) {
        List<String> files = listBackupFiles();
        if (files.isEmpty()) {
            return "Restore failed: no backup files found.";
        }
        return restore(database, files.get(0));
    }

    public String recoverFromLatestBackup(FakeDatabase database) {
        List<String> files = listBackupFiles();
        if (files.isEmpty()) {
            return "Recovery failed: no backup files found.";
        }
        return restore(database, files.get(0));
    }

    public String deleteBackup(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "Delete failed: missing file name.";
        }
        Path input = resolveBackupPath(fileName.trim());
        if (!Files.exists(input)) {
            return "Delete failed: file not found -> " + input.toAbsolutePath();
        }
        try {
            Files.delete(input);
            return "Backup deleted: " + input.toAbsolutePath();
        } catch (IOException ex) {
            return "Delete failed: " + ex.getMessage();
        }
    }

    private long lastModifiedSafe(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (IOException ignored) {
            return 0;
        }
    }

    private String validateRaw(String raw, String source) {
        try {
            Object parsed = Json.parse(raw);
            if (!(parsed instanceof Map<?, ?> rootRaw)) {
                return "Validation failed: root is not a JSON object -> " + source;
            }
            Map<?, ?> root = rootRaw;
            if (!(root.containsKey("users") && root.containsKey("incidents") && root.containsKey("auditLogs"))) {
                return "Validation failed: missing required arrays (users/incidents/auditLogs) -> " + source;
            }
            int users = parseUsers(asList(root.get("users"))).size();
            int incidents = parseIncidents(asList(root.get("incidents"))).size();
            int auditLogs = parseAuditLogs(asList(root.get("auditLogs"))).size();
            return "Validation OK: " + source
                    + " | users: " + users
                    + " | incidents: " + incidents
                    + " | audit logs: " + auditLogs;
        } catch (RuntimeException ex) {
            return "Validation failed: invalid JSON structure -> " + source + " (" + ex.getMessage() + ")";
        }
    }

    private void applyRawJson(FakeDatabase database, String raw) {
        Object parsed = Json.parse(raw);
        if (!(parsed instanceof Map<?, ?> rootRaw)) return;
        applyRoot(database, rootRaw);
    }

    private void applyRoot(FakeDatabase database, Map<?, ?> root) {
        List<User> loadedUsers = parseUsers(asList(root.get("users")));
        List<Incident> loadedIncidents = parseIncidents(asList(root.get("incidents")));
        List<AuditLog> loadedLogs = parseAuditLogs(asList(root.get("auditLogs")));

        database.replaceUsers(loadedUsers);
        database.replaceIncidents(loadedIncidents);
        database.replaceAuditLogs(loadedLogs);
        database.setSequences(
                asInt(root.get("userSequence"), 1),
                asInt(root.get("incidentSequence"), 1)
        );
        database.normalizeSequences();
    }

    private String sanitizeLabel(String label) {
        String fallback = "soc_backup";
        if (label == null || label.isBlank()) return fallback;
        return label.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }

    private Path resolveBackupPath(String fileName) {
        Path raw = Path.of(fileName);
        if (raw.isAbsolute()) return raw;
        if (fileName.contains("\\") || fileName.contains("/")) return raw.toAbsolutePath();
        return BACKUP_DIR.resolve(fileName);
    }

    private Path resolveAnyPath(String filePath) {
        if (filePath == null || filePath.isBlank()) return null;
        Path raw = Path.of(filePath.trim());
        if (raw.isAbsolute()) return raw;
        if (filePath.contains("\\") || filePath.contains("/")) return raw.toAbsolutePath();
        return raw.toAbsolutePath();
    }

    private List<Map<String, Object>> serializeUsers(List<User> users) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (User user : users) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", user.getId());
            row.put("username", user.getUsername());
            row.put("password", user.getPassword());
            row.put("role", user.getRole().name());
            row.put("lastLogin", user.getLastLogin() == null ? null : user.getLastLogin().format(DATE_TIME_FORMAT));
            row.put("active", user.isActive());
            list.add(row);
        }
        return list;
    }

    private List<Map<String, Object>> serializeIncidents(List<Incident> incidents) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Incident incident : incidents) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", incident.getId());
            row.put("title", incident.getTitle());
            row.put("description", incident.getDescription());
            row.put("severity", incident.getSeverity().name());
            row.put("priority", incident.getPriority().name());
            row.put("status", incident.getStatus().name());
            row.put("analyst", incident.getAnalyst());
            row.put("asset", incident.getAsset());
            row.put("createdAt", incident.getCreatedAt().format(DATE_TIME_FORMAT));
            row.put("tags", new ArrayList<>(incident.getTags()));

            List<Map<String, Object>> noteRows = new ArrayList<>();
            for (Note note : incident.getNotes()) {
                Map<String, Object> noteRow = new LinkedHashMap<>();
                noteRow.put("timestamp", note.getTimestamp().format(DATE_TIME_FORMAT));
                noteRow.put("author", note.getAuthor());
                noteRow.put("message", note.getMessage());
                noteRows.add(noteRow);
            }
            row.put("notes", noteRows);
            row.put("linkedIncidentIds", new ArrayList<>(incident.getLinkedIncidentIds()));
            list.add(row);
        }
        return list;
    }

    private List<Map<String, Object>> serializeAuditLogs(List<AuditLog> logs) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (AuditLog log : logs) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("timestamp", log.getTimestamp().format(DATE_TIME_FORMAT));
            row.put("actor", log.getActor());
            row.put("action", log.getAction());
            row.put("details", log.getDetails());
            list.add(row);
        }
        return list;
    }

    private List<User> parseUsers(List<?> rawList) {
        List<User> list = new ArrayList<>();
        for (Object item : rawList) {
            if (!(item instanceof Map<?, ?> row)) continue;
            int id = asInt(row.get("id"), 0);
            String username = asString(row.get("username"), "");
            if (id <= 0 || username.isBlank()) continue;

            User user = new User(
                    id,
                    username,
                    asString(row.get("password"), ""),
                    parseEnum(Role.class, asString(row.get("role"), "ANALYST"), Role.ANALYST)
            );
            String lastLogin = asString(row.get("lastLogin"), "");
            if (!lastLogin.isBlank()) {
                LocalDateTime dt = parseDateTime(lastLogin);
                if (dt != null) user.setLastLogin(dt);
            }
            user.setActive(asBoolean(row.get("active"), true));
            list.add(user);
        }
        return list;
    }

    private List<Incident> parseIncidents(List<?> rawList) {
        List<Incident> list = new ArrayList<>();
        for (Object item : rawList) {
            if (!(item instanceof Map<?, ?> row)) continue;
            int id = asInt(row.get("id"), 0);
            if (id <= 0) continue;

            LocalDateTime createdAt = parseDateTime(asString(row.get("createdAt"), ""));
            if (createdAt == null) createdAt = LocalDateTime.now();

            Incident incident = new Incident(
                    id,
                    asString(row.get("title"), "Untitled Incident"),
                    asString(row.get("description"), ""),
                    parseEnum(Severity.class, asString(row.get("severity"), "LOW"), Severity.LOW),
                    parseEnum(Priority.class, asString(row.get("priority"), "P4"), Priority.P4),
                    asString(row.get("asset"), "-"),
                    createdAt
            );
            incident.setStatus(parseEnum(Status.class, asString(row.get("status"), "OPEN"), Status.OPEN));
            incident.setAnalyst(asString(row.get("analyst"), "-"));

            for (Object tag : asList(row.get("tags"))) {
                String value = asString(tag, "").trim();
                if (!value.isBlank()) incident.getTags().add(value);
            }

            for (Object rawNote : asList(row.get("notes"))) {
                if (!(rawNote instanceof Map<?, ?> noteRow)) continue;
                LocalDateTime time = parseDateTime(asString(noteRow.get("timestamp"), ""));
                if (time == null) time = LocalDateTime.now();
                incident.getNotes().add(new Note(
                        time,
                        asString(noteRow.get("author"), "-"),
                        asString(noteRow.get("message"), "")
                ));
            }

            for (Object rawId : asList(row.get("linkedIncidentIds"))) {
                int linkedId = asInt(rawId, -1);
                if (linkedId > 0 && linkedId != incident.getId()) incident.getLinkedIncidentIds().add(linkedId);
            }
            list.add(incident);
        }
        return list;
    }

    private List<AuditLog> parseAuditLogs(List<?> rawList) {
        List<AuditLog> list = new ArrayList<>();
        for (Object item : rawList) {
            if (!(item instanceof Map<?, ?> row)) continue;
            LocalDateTime time = parseDateTime(asString(row.get("timestamp"), ""));
            if (time == null) time = LocalDateTime.now();
            list.add(new AuditLog(
                    time,
                    asString(row.get("actor"), "-"),
                    asString(row.get("action"), "-"),
                    asString(row.get("details"), "")
            ));
        }
        return list;
    }

    private LocalDateTime parseDateTime(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDateTime.parse(value, DATE_TIME_FORMAT);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private <E extends Enum<E>> E parseEnum(Class<E> enumClass, String value, E defaultValue) {
        try {
            return Enum.valueOf(enumClass, value.toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return defaultValue;
        }
    }

    private List<?> asList(Object value) {
        if (value instanceof List<?> list) return list;
        return new ArrayList<>();
    }

    private int asInt(Object value, int defaultValue) {
        if (value instanceof Number number) return number.intValue();
        if (value instanceof String raw) {
            try {
                return Integer.parseInt(raw.trim());
            } catch (NumberFormatException ignored) {
                return defaultValue;
            }
        }
        return defaultValue;
    }

    private String asString(Object value, String defaultValue) {
        if (value == null) return defaultValue;
        if (value instanceof String text) return text;
        return String.valueOf(value);
    }

    private boolean asBoolean(Object value, boolean defaultValue) {
        if (value instanceof Boolean flag) return flag;
        if (value instanceof String text) return Boolean.parseBoolean(text);
        return defaultValue;
    }

    private static class Json {
        static Object parse(String text) {
            Parser parser = new Parser(text);
            Object value = parser.parseValue();
            parser.skipWhitespace();
            if (!parser.isEnd()) throw new IllegalArgumentException("Unexpected trailing input");
            return value;
        }

        static String stringify(Object value) {
            StringBuilder out = new StringBuilder();
            writeValue(out, value);
            return out.toString();
        }

        private static void writeValue(StringBuilder out, Object value) {
            if (value == null) {
                out.append("null");
                return;
            }
            if (value instanceof String text) {
                out.append('"').append(escape(text)).append('"');
                return;
            }
            if (value instanceof Number || value instanceof Boolean) {
                out.append(value);
                return;
            }
            if (value instanceof Map<?, ?> map) {
                out.append("{");
                boolean first = true;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    if (!first) out.append(",");
                    first = false;
                    out.append('"').append(escape(String.valueOf(entry.getKey()))).append('"').append(":");
                    writeValue(out, entry.getValue());
                }
                out.append("}");
                return;
            }
            if (value instanceof Iterable<?> iterable) {
                out.append("[");
                boolean first = true;
                for (Object item : iterable) {
                    if (!first) out.append(",");
                    first = false;
                    writeValue(out, item);
                }
                out.append("]");
                return;
            }
            out.append('"').append(escape(String.valueOf(value))).append('"');
        }

        private static String escape(String text) {
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < text.length(); i++) {
                char ch = text.charAt(i);
                switch (ch) {
                    case '\\' -> out.append("\\\\");
                    case '"' -> out.append("\\\"");
                    case '\b' -> out.append("\\b");
                    case '\f' -> out.append("\\f");
                    case '\n' -> out.append("\\n");
                    case '\r' -> out.append("\\r");
                    case '\t' -> out.append("\\t");
                    default -> {
                        if (ch < 32) {
                            String hex = Integer.toHexString(ch);
                            out.append("\\u").append("0000", 0, 4 - hex.length()).append(hex);
                        } else {
                            out.append(ch);
                        }
                    }
                }
            }
            return out.toString();
        }

        private static class Parser {
            private final String text;
            private int index;

            Parser(String text) {
                this.text = text == null ? "" : text;
            }

            Object parseValue() {
                skipWhitespace();
                if (isEnd()) throw new IllegalArgumentException("Unexpected end");
                char ch = text.charAt(index);
                return switch (ch) {
                    case '{' -> parseObject();
                    case '[' -> parseArray();
                    case '"' -> parseString();
                    case 't' -> parseTrue();
                    case 'f' -> parseFalse();
                    case 'n' -> parseNull();
                    default -> parseNumber();
                };
            }

            private Map<String, Object> parseObject() {
                expect('{');
                Map<String, Object> map = new LinkedHashMap<>();
                skipWhitespace();
                if (peek('}')) {
                    index++;
                    return map;
                }
                while (true) {
                    String key = parseString();
                    skipWhitespace();
                    expect(':');
                    Object value = parseValue();
                    map.put(key, value);
                    skipWhitespace();
                    if (peek('}')) {
                        index++;
                        break;
                    }
                    expect(',');
                }
                return map;
            }

            private List<Object> parseArray() {
                expect('[');
                List<Object> list = new ArrayList<>();
                skipWhitespace();
                if (peek(']')) {
                    index++;
                    return list;
                }
                while (true) {
                    list.add(parseValue());
                    skipWhitespace();
                    if (peek(']')) {
                        index++;
                        break;
                    }
                    expect(',');
                }
                return list;
            }

            private String parseString() {
                expect('"');
                StringBuilder out = new StringBuilder();
                while (!isEnd()) {
                    char ch = text.charAt(index++);
                    if (ch == '"') return out.toString();
                    if (ch != '\\') {
                        out.append(ch);
                        continue;
                    }
                    if (isEnd()) throw new IllegalArgumentException("Invalid escape");
                    char esc = text.charAt(index++);
                    switch (esc) {
                        case '"' -> out.append('"');
                        case '\\' -> out.append('\\');
                        case '/' -> out.append('/');
                        case 'b' -> out.append('\b');
                        case 'f' -> out.append('\f');
                        case 'n' -> out.append('\n');
                        case 'r' -> out.append('\r');
                        case 't' -> out.append('\t');
                        case 'u' -> {
                            if (index + 4 > text.length()) throw new IllegalArgumentException("Invalid unicode");
                            String hex = text.substring(index, index + 4);
                            out.append((char) Integer.parseInt(hex, 16));
                            index += 4;
                        }
                        default -> throw new IllegalArgumentException("Invalid escape");
                    }
                }
                throw new IllegalArgumentException("Unterminated string");
            }

            private Boolean parseTrue() {
                expectWord("true");
                return Boolean.TRUE;
            }

            private Boolean parseFalse() {
                expectWord("false");
                return Boolean.FALSE;
            }

            private Object parseNull() {
                expectWord("null");
                return null;
            }

            private Number parseNumber() {
                int start = index;
                if (peek('-')) index++;
                while (!isEnd() && Character.isDigit(text.charAt(index))) index++;
                if (!isEnd() && text.charAt(index) == '.') {
                    index++;
                    while (!isEnd() && Character.isDigit(text.charAt(index))) index++;
                }
                if (!isEnd() && (text.charAt(index) == 'e' || text.charAt(index) == 'E')) {
                    index++;
                    if (!isEnd() && (text.charAt(index) == '+' || text.charAt(index) == '-')) index++;
                    while (!isEnd() && Character.isDigit(text.charAt(index))) index++;
                }
                if (text.indexOf('.', start) >= 0 || text.indexOf('e', start) >= 0 || text.indexOf('E', start) >= 0) {
                    return new java.math.BigDecimal(text.toCharArray(), start, index - start).doubleValue();
                }
                return Long.parseLong(text, start, index, 10);
            }

            void skipWhitespace() {
                while (!isEnd()) {
                    char ch = text.charAt(index);
                    if (ch == ' ' || ch == '\n' || ch == '\r' || ch == '\t') {
                        index++;
                        continue;
                    }
                    break;
                }
            }

            boolean isEnd() {
                return index >= text.length();
            }

            private boolean peek(char expected) {
                return !isEnd() && text.charAt(index) == expected;
            }

            private void expect(char expected) {
                skipWhitespace();
                if (isEnd() || text.charAt(index) != expected) throw new IllegalArgumentException("Unexpected token");
                index++;
            }

            private void expectWord(String word) {
                if (!text.startsWith(word, index)) throw new IllegalArgumentException("Unexpected token");
                index += word.length();
            }
        }
    }
}
