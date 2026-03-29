package soc.models;

import soc.enums.Priority;
import soc.enums.Severity;
import soc.enums.Status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Incident {
    private final int id;
    private String title;
    private String description;
    private Severity severity;
    private Priority priority;
    private Status status = Status.NEW;
    private String analyst = "-";
    private final String asset;
    private final LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private final List<String> tags = new ArrayList<>();
    private final List<Note> notes = new ArrayList<>();
    private final Set<Integer> linkedIncidentIds = new LinkedHashSet<>();

    public Incident(int id, String title, String description, Severity severity, Priority priority, String asset, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.severity = severity;
        this.priority = priority;
        this.asset = asset;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
        touch();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        touch();
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
        touch();
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
        touch();
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
        touch();
    }

    public String getAnalyst() {
        return analyst;
    }

    public void setAnalyst(String analyst) {
        this.analyst = analyst;
        touch();
    }

    public String getAsset() {
        return asset;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public List<String> getTags() {
        return tags;
    }

    public List<Note> getNotes() {
        return notes;
    }

    public Set<Integer> getLinkedIncidentIds() {
        return linkedIncidentIds;
    }

    public void addTag(String tag) {
        String clean = tag == null ? "" : tag.trim().toLowerCase();
        if (!clean.isEmpty() && !tags.contains(clean)) {
            tags.add(clean);
            touch();
        }
    }

    public void addNote(Note note) {
        if (note != null) {
            notes.add(note);
            touch();
        }
    }

    public void linkTo(int incidentId) {
        if (incidentId != id) {
            linkedIncidentIds.add(incidentId);
            touch();
        }
    }

    private void touch() {
        updatedAt = LocalDateTime.now();
    }
}
