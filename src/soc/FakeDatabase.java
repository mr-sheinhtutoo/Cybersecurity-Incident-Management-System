package soc;

import soc.enums.Priority;
import soc.enums.Role;
import soc.enums.Severity;
import soc.enums.Status;
import soc.models.Incident;
import soc.models.Note;
import soc.models.User;
import soc.models.AuditLog;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FakeDatabase {
    private final List<User> users = new ArrayList<>();
    private final List<Incident> incidents = new ArrayList<>();
    private final List<AuditLog> auditLogs = new ArrayList<>();
    private final LocalJsonDatabaseStorage storage = new LocalJsonDatabaseStorage();

    private int incidentSequence = 1;
    private int userSequence = 1;

    public FakeDatabase() {
    }

    public void initialize() {
        storage.loadInto(this);
        normalizeSequences();
    }

    public List<User> getUsers() {
        return users;
    }

    public List<Incident> getIncidents() {
        return incidents;
    }

    public List<AuditLog> getAuditLogs() {
        return auditLogs;
    }

    public int nextIncidentId() {
        return incidentSequence++;
    }

    public int nextUserId() {
        return userSequence++;
    }

    int getUserSequence() {
        return userSequence;
    }

    int getIncidentSequence() {
        return incidentSequence;
    }

    public void save() {
        storage.save(this);
    }

    public String saveNow() {
        save();
        return "Database saved: " + storage.getDatabaseFilePath();
    }

    public String createBackup(String label) {
        save();
        return storage.backup(label);
    }

    public String restoreBackup(String fileName) {
        return storage.restore(this, fileName);
    }

    public String restoreLatestBackup() {
        return storage.restoreLatest(this);
    }

    public String deleteBackup(String fileName) {
        return storage.deleteBackup(fileName);
    }

    public String listBackups() {
        List<String> files = storage.listBackupFiles();
        if (files.isEmpty()) return "No backups found in " + storage.getBackupDirectoryPath();

        StringBuilder out = new StringBuilder();
        out.append("Backups (latest first):");
        for (String file : files) {
            out.append(System.lineSeparator()).append(" - ").append(file);
        }
        return out.toString();
    }

    public String exportDatabase(String filePath) {
        save();
        return storage.exportTo(filePath);
    }

    public String importDatabase(String filePath) {
        return storage.importFrom(this, filePath);
    }

    public String validateDatabase() {
        return storage.validateCurrentDatabase();
    }

    public String validateDatabaseFile(String filePath) {
        return storage.validateFile(filePath);
    }

    public String recoverDatabaseFromLatestBackup() {
        return storage.recoverFromLatestBackup(this);
    }

    public String databaseStatus() {
        return "DB file: " + storage.getDatabaseFilePath()
                + " | exists: " + storage.databaseFileExists()
                + " | users: " + users.size()
                + " | incidents: " + incidents.size()
                + " | audit logs: " + auditLogs.size()
                + " | backup dir: " + storage.getBackupDirectoryPath();
    }

    void replaceUsers(List<User> loadedUsers) {
        users.clear();
        users.addAll(loadedUsers);
    }

    void replaceIncidents(List<Incident> loadedIncidents) {
        incidents.clear();
        incidents.addAll(loadedIncidents);
    }

    void replaceAuditLogs(List<AuditLog> loadedLogs) {
        auditLogs.clear();
        auditLogs.addAll(loadedLogs);
    }

    void setSequences(int loadedUserSequence, int loadedIncidentSequence) {
        userSequence = loadedUserSequence;
        incidentSequence = loadedIncidentSequence;
    }

    void normalizeSequences() {
        int maxUserId = 0;
        for (User user : users) {
            if (user.getId() > maxUserId) maxUserId = user.getId();
        }
        int maxIncidentId = 0;
        for (Incident incident : incidents) {
            if (incident.getId() > maxIncidentId) maxIncidentId = incident.getId();
        }
        if (userSequence <= maxUserId) userSequence = maxUserId + 1;
        if (incidentSequence <= maxIncidentId) incidentSequence = maxIncidentId + 1;
    }

    public void seed() {
        if (!users.isEmpty() || !incidents.isEmpty()) return;

        User admin = new User(nextUserId(), "admin", "admin123", Role.ADMIN);
        admin.setLastLogin(LocalDateTime.now().minusDays(1));
        users.add(admin);

        User john = new User(nextUserId(), "john", "soc123", Role.ANALYST);
        john.setLastLogin(LocalDateTime.now().minusHours(10));
        users.add(john);

        User mike = new User(nextUserId(), "mike", "soc123", Role.ANALYST);
        mike.setLastLogin(LocalDateTime.now().minusHours(3));
        users.add(mike);

        Incident i1 = new Incident(
                nextIncidentId(),
                "SQL Injection attempt",
                "Application firewall detected SQL payloads against /api/orders endpoint.",
                Severity.HIGH,
                Priority.P2,
                "Web App Cluster",
                LocalDateTime.now().minusHours(9)
        );
        i1.setStatus(Status.INVESTIGATING);
        i1.setAnalyst(john.getUsername());
        i1.addTag("web");
        i1.addTag("sqli");
        i1.addNote(new Note(LocalDateTime.now().minusHours(8).minusMinutes(30), "john", "Blocked source IP and started deep packet review."));
        incidents.add(i1);

        Incident i2 = new Incident(
                nextIncidentId(),
                "Suspicious login attempt",
                "Multiple failed login attempts followed by a successful login from new geolocation.",
                Severity.LOW,
                Priority.P4,
                "Identity Provider",
                LocalDateTime.now().minusHours(4)
        );
        i2.setStatus(Status.OPEN);
        i2.addTag("auth");
        i2.addTag("login");
        incidents.add(i2);

        Incident i3 = new Incident(
                nextIncidentId(),
                "Data breach detected",
                "Sensitive data exfiltration detected on outbound channel to unknown destination.",
                Severity.CRITICAL,
                Priority.P1,
                "Database Server",
                LocalDateTime.now().minusMinutes(50)
        );
        i3.setStatus(Status.ESCALATED);
        i3.setAnalyst(mike.getUsername());
        i3.addTag("database");
        i3.addTag("critical");
        i3.addTag("breach");
        i3.addNote(new Note(LocalDateTime.now().minusMinutes(49), "mike", "Investigating logs and egress flow records."));
        incidents.add(i3);
        save();
    }
}
