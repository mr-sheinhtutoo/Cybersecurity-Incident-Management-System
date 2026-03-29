package soc.services;

import soc.enums.Severity;
import soc.enums.Status;
import soc.models.Incident;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ReportService {
    private final IncidentService incidentService;
    private final SearchService searchService;

    public ReportService(IncidentService incidentService, SearchService searchService) {
        this.incidentService = incidentService;
        this.searchService = searchService;
    }

    public int totalIncidents() {
        return incidentService.getAll().size();
    }

    public int openIncidents() {
        return searchService.openIncidents().size();
    }

    public int closedIncidents() {
        int count = 0;
        for (Incident incident : incidentService.getAll()) {
            if (incident.getStatus() == Status.CLOSED || incident.getStatus() == Status.RESOLVED) count++;
        }
        return count;
    }

    public int escalatedIncidents() {
        return searchService.escalatedIncidents().size();
    }

    public int falsePositives() {
        int count = 0;
        for (Incident incident : incidentService.getAll()) {
            if (incident.getStatus() == Status.FALSE_POSITIVE) count++;
        }
        return count;
    }

    public Map<Severity, Integer> bySeverity() {
        Map<Severity, Integer> map = new EnumMap<>(Severity.class);
        for (Severity severity : Severity.values()) map.put(severity, 0);

        for (Incident incident : incidentService.getAll()) {
            map.put(incident.getSeverity(), map.get(incident.getSeverity()) + 1);
        }
        return map;
    }

    public Map<String, Integer> byAnalyst() {
        Map<String, Integer> map = new HashMap<>();
        for (Incident incident : incidentService.getAll()) {
            String analyst = incident.getAnalyst();
            if ("-".equals(analyst)) continue;
            map.put(analyst, map.getOrDefault(analyst, 0) + 1);
        }
        return map;
    }

    public String topAnalyst() {
        String top = "-";
        int max = 0;
        for (Map.Entry<String, Integer> entry : byAnalyst().entrySet()) {
            if (entry.getValue() > max) {
                top = entry.getKey();
                max = entry.getValue();
            }
        }
        return top;
    }

    public Incident recentIncident() {
        List<Incident> incidents = incidentService.getAll();
        Incident latest = null;
        for (Incident incident : incidents) {
            if (latest == null || incident.getCreatedAt().isAfter(latest.getCreatedAt())) {
                latest = incident;
            }
        }
        return latest;
    }

    public List<Incident> dailyReport(LocalDate date) {
        return searchService.byDate(date);
    }
}
