package soc.services;

import soc.FakeDatabase;
import soc.enums.Priority;
import soc.enums.Severity;
import soc.enums.Status;
import soc.models.Incident;
import soc.models.Note;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class IncidentService {
    private final FakeDatabase database;
    private final AuditService auditService;

    public IncidentService(FakeDatabase database, AuditService auditService) {
        this.database = database;
        this.auditService = auditService;
    }

    public List<Incident> getAll() {
        List<Incident> incidents = new ArrayList<>(database.getIncidents());
        incidents.sort(Comparator.comparing(Incident::getId));
        return incidents;
    }

    public Incident findById(int id) {
        for (Incident incident : database.getIncidents()) {
            if (incident.getId() == id) return incident;
        }
        return null;
    }

    public Incident createIncident(String title, String description, Severity severity, Priority priority, String asset, String actor) {
        Incident incident = new Incident(
                database.nextIncidentId(),
                title,
                description,
                severity,
                priority,
                asset,
                LocalDateTime.now()
        );
        incident.setStatus(Status.OPEN);
        database.getIncidents().add(incident);
        auditService.log(actor, "INCIDENT_CREATED", "#" + incident.getId() + " " + title);
        return incident;
    }

    public boolean updateIncident(int id, String title, String description, Severity severity, Priority priority, String actor) {
        Incident incident = findById(id);
        if (incident == null) return false;

        incident.setTitle(title);
        incident.setDescription(description);
        incident.setSeverity(severity);
        incident.setPriority(priority);
        auditService.log(actor, "INCIDENT_UPDATED", "#" + id + " fields updated");
        return true;
    }

    public boolean deleteIncident(int id, String actor) {
        Incident incident = findById(id);
        if (incident == null) return false;

        database.getIncidents().remove(incident);
        auditService.log(actor, "INCIDENT_DELETED", "#" + id + " deleted");
        return true;
    }

    public boolean assignAnalyst(int id, String analyst, String actor) {
        Incident incident = findById(id);
        if (incident == null) return false;

        String previousAnalyst = incident.getAnalyst();
        incident.setAnalyst(analyst);
        if (incident.getStatus() == Status.NEW || incident.getStatus() == Status.OPEN || incident.getStatus() == Status.REOPENED) {
            incident.setStatus(Status.INVESTIGATING);
        }
        String changeType = "-".equals(previousAnalyst) ? "INCIDENT_ASSIGNED" : "INCIDENT_REASSIGNED";
        auditService.log(actor, changeType, "#" + id + " -> " + analyst);
        return true;
    }

    public boolean changeStatus(int id, Status status, String actor) {
        Incident incident = findById(id);
        if (incident == null) return false;

        Status old = incident.getStatus();
        incident.setStatus(status);
        auditService.log(actor, "STATUS_CHANGED", "#" + id + " " + old + " -> " + status);
        return true;
    }

    public boolean escalateIncident(int id, String actor) {
        Incident incident = findById(id);
        if (incident == null) return false;

        incident.setStatus(Status.ESCALATED);
        if (incident.getPriority() != Priority.P1) {
            incident.setPriority(Priority.P1);
        }
        auditService.log(actor, "INCIDENT_ESCALATED", "#" + id + " escalated");
        return true;
    }

    public boolean closeIncident(int id, String actor) {
        return changeStatus(id, Status.CLOSED, actor);
    }

    public boolean reopenIncident(int id, String actor) {
        return changeStatus(id, Status.REOPENED, actor);
    }

    public boolean markFalsePositive(int id, String actor) {
        return changeStatus(id, Status.FALSE_POSITIVE, actor);
    }

    public boolean addNote(int id, String author, String text) {
        Incident incident = findById(id);
        if (incident == null || text == null || text.isBlank()) return false;

        incident.addNote(new Note(LocalDateTime.now(), author, text.trim()));
        auditService.log(author, "NOTE_ADDED", "Incident #" + id);
        return true;
    }

    public boolean addTag(int id, String tag, String actor) {
        Incident incident = findById(id);
        if (incident == null || tag == null || tag.isBlank()) return false;

        incident.addTag(tag);
        auditService.log(actor, "TAG_ADDED", "Incident #" + id + " tag: " + tag.trim().toLowerCase());
        return true;
    }

    public boolean linkIncidents(int sourceId, int targetId, String actor) {
        Incident source = findById(sourceId);
        Incident target = findById(targetId);
        if (source == null || target == null || sourceId == targetId) return false;

        source.linkTo(targetId);
        target.linkTo(sourceId);
        auditService.log(actor, "INCIDENT_LINKED", "#" + sourceId + " <-> #" + targetId);
        return true;
    }

    public List<Incident> getByDate(LocalDate date) {
        List<Incident> matches = new ArrayList<>();
        for (Incident incident : database.getIncidents()) {
            if (incident.getCreatedAt().toLocalDate().equals(date)) {
                matches.add(incident);
            }
        }
        matches.sort(Comparator.comparing(Incident::getId));
        return matches;
    }
}
