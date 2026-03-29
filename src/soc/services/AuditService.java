package soc.services;

import soc.FakeDatabase;
import soc.models.AuditLog;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AuditService {
    private final FakeDatabase database;

    public AuditService(FakeDatabase database) {
        this.database = database;
    }

    public void log(String actor, String action, String details) {
        database.getAuditLogs().add(new AuditLog(LocalDateTime.now(), actor, action, details));
        database.save();
    }

    public List<AuditLog> getAll() {
        List<AuditLog> logs = new ArrayList<>(database.getAuditLogs());
        Collections.reverse(logs);
        return logs;
    }
}
