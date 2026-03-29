package soc.services;

import soc.enums.Severity;
import soc.enums.Status;
import soc.models.Incident;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class SearchService {
    private final IncidentService incidentService;

    public SearchService(IncidentService incidentService) {
        this.incidentService = incidentService;
    }

    public Incident byId(int id) {
        return incidentService.findById(id);
    }

    public List<Incident> bySeverity(Severity severity) {
        List<Incident> result = new ArrayList<>();
        for (Incident incident : incidentService.getAll()) {
            if (incident.getSeverity() == severity) result.add(incident);
        }
        return result;
    }

    public List<Incident> byAnalyst(String analyst) {
        List<Incident> result = new ArrayList<>();
        for (Incident incident : incidentService.getAll()) {
            if (incident.getAnalyst().equalsIgnoreCase(analyst.trim())) result.add(incident);
        }
        return result;
    }

    public List<Incident> byStatus(Status status) {
        List<Incident> result = new ArrayList<>();
        for (Incident incident : incidentService.getAll()) {
            if (incident.getStatus() == status) result.add(incident);
        }
        return result;
    }

    public List<Incident> byTag(String tag) {
        String clean = tag.trim().toLowerCase();
        List<Incident> result = new ArrayList<>();
        for (Incident incident : incidentService.getAll()) {
            if (incident.getTags().contains(clean)) result.add(incident);
        }
        return result;
    }

    public List<Incident> byDate(LocalDate date) {
        return incidentService.getByDate(date);
    }

    public List<Incident> openIncidents() {
        List<Incident> result = new ArrayList<>();
        for (Incident incident : incidentService.getAll()) {
            switch (incident.getStatus()) {
                case OPEN, INVESTIGATING, ESCALATED, REOPENED, NEW -> result.add(incident);
                default -> {}
            }
        }
        return result;
    }

    public List<Incident> criticalIncidents() {
        return bySeverity(Severity.CRITICAL);
    }

    public List<Incident> escalatedIncidents() {
        return byStatus(Status.ESCALATED);
    }
}
