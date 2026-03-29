package soc;

import soc.enums.Priority;
import soc.enums.Role;
import soc.enums.Severity;
import soc.enums.Status;
import soc.models.AuditLog;
import soc.models.Incident;
import soc.models.Note;
import soc.models.User;
import soc.services.AuditService;
import soc.services.IncidentService;
import soc.services.ReportService;
import soc.services.SearchService;
import soc.services.UserService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Scanner;

public class Menu {
    private final FakeDatabase database;
    private final Scanner scanner = new Scanner(System.in);
    private final IncidentService incidentService;
    private final UserService userService;
    private final ReportService reportService;
    private final SearchService searchService;
    private final AuditService auditService;
    private boolean exitRequested = false;

    private final DateTimeFormatter dateTimeFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private final DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public Menu(FakeDatabase database) {
        this.database = database;
        auditService = new AuditService(database);
        incidentService = new IncidentService(database, auditService);
        userService = new UserService(database, auditService);
        searchService = new SearchService(incidentService);
        reportService = new ReportService(incidentService, searchService);
    }

    public void start() {
        loginLoop();
        if (exitRequested) return;
        mainLoop();
    }

    private void loginLoop() {
        while (userService.getCurrentUser() == null) {
            drawLine("=");
            printCentered("SOC ACCESS TERMINAL", 50);
            drawLine("=");
            System.out.println("[1] Login");
            System.out.println("[2] Sign up (Analyst)");
            System.out.println("[3] Show demo credentials");
            System.out.println("[0] Exit");
            System.out.print("soc/access > ");
            String option = scanner.nextLine().trim();

            switch (option) {
                case "1" -> loginFlow();
                case "2" -> signupFlow();
                case "3" -> showDemoCredentials();
                case "0" -> {
                    exitRequested = true;
                    return;
                }
                default -> System.out.println("Invalid option.");
            }
            System.out.println();
        }
    }

    private void loginFlow() {
        System.out.print("Username > ");
        String username = scanner.nextLine().trim();
        System.out.print("Password > ");
        String password = scanner.nextLine().trim();

        User knownUser = userService.findByUsername(username);
        LocalDateTime previousLogin = knownUser == null ? null : knownUser.getLastLogin();
        User user = userService.login(username, password);
        if (user == null) {
            System.out.println("Authentication failed. Try again.");
            return;
        }

        String lastLogin = previousLogin == null ? "Never" : previousLogin.format(dateTimeFormat);
        System.out.println("Welcome back, " + user.getUsername() + ".");
        System.out.println("Last login: " + lastLogin);
    }

    private void signupFlow() {
        System.out.print("New username > ");
        String username = scanner.nextLine().trim();
        if (username.isBlank()) {
            System.out.println("Username cannot be empty.");
            return;
        }

        if (userService.findByUsername(username) != null) {
            System.out.println("Username already exists.");
            return;
        }

        System.out.print("New password > ");
        String password = scanner.nextLine().trim();
        if (password.length() < 4) {
            System.out.println("Password must be at least 4 characters.");
            return;
        }

        User created = userService.createUser(username, password, Role.ANALYST, "self-service");
        if (created == null) {
            System.out.println("Unable to create account.");
            return;
        }
        System.out.println("Account created for " + created.getUsername() + ". Please login.");
    }

    private void showDemoCredentials() {
        drawLine("-");
        System.out.println("Demo users");
        drawLine("-");
        System.out.println("admin / admin123  (ADMIN)");
        System.out.println("john  / soc123    (ANALYST)");
        System.out.println("mike  / soc123    (ANALYST)");
    }

    private void mainLoop() {
        boolean running = true;
        while (running) {
            User current = userService.getCurrentUser();
            if (current == null) {
                loginLoop();
                continue;
            }

            drawLine("=");
            printCentered("CYBERSECURITY INCIDENT SOC SYSTEM", 50);
            drawLine("=");
            System.out.printf("Logged in as: %s (%s)%n", current.getUsername(), current.getRole());
            System.out.println("Time: " + LocalDateTime.now().format(dateTimeFormat));
            System.out.println("[1] Dashboard");
            System.out.println("[2] Incident Management");
            System.out.println("[3] User Management");
            System.out.println("[4] Search & Filter");
            System.out.println("[5] Reports & Analytics");
            System.out.println("[6] Audit Logs");
            System.out.println("[7] Database Tools");
            System.out.println("[8] Logout");
            System.out.println("[0] Exit");
            System.out.print("Select option > ");

            switch (scanner.nextLine().trim()) {
                case "1" -> showDashboard();
                case "2" -> incidentMenu();
                case "3" -> userMenu();
                case "4" -> searchMenu();
                case "5" -> reportMenu();
                case "6" -> auditMenu();
                case "7" -> databaseToolsMenu();
                case "8" -> {
                    userService.logout();
                    System.out.println("Session closed.");
                }
                case "0" -> {
                    running = false;
                    userService.logout();
                    System.out.println("Goodbye.");
                }
                default -> System.out.println("Unknown option.");
            }
            if (running) pause();
        }
    }

    private void showDashboard() {
        drawLine("-");
        printCentered("SOC DASHBOARD", 50);
        drawLine("-");
        System.out.printf("Total Incidents     : %d%n", reportService.totalIncidents());
        System.out.printf("Open Incidents      : %d%n", reportService.openIncidents());
        System.out.printf("Critical Incidents  : %d%n", searchService.criticalIncidents().size());
        System.out.printf("Escalated Incidents : %d%n", reportService.escalatedIncidents());
        System.out.printf("False Positives     : %d%n", reportService.falsePositives());
        System.out.printf("Top Analyst         : %s%n", reportService.topAnalyst());
        Incident recent = reportService.recentIncident();
        System.out.printf("Recent Incident     : %s%n", recent == null ? "-" : recent.getTitle());
    }

    private void incidentMenu() {
        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("Incident Management");
            drawLine("-");
            System.out.println("[1] List incidents");
            System.out.println("[2] Incident details");
            System.out.println("[3] Create incident");
            System.out.println("[4] Update incident");
            System.out.println("[5] Delete incident");
            System.out.println("[6] Assign / Reassign analyst");
            System.out.println("[7] Escalate incident");
            System.out.println("[8] Close incident");
            System.out.println("[9] Reopen incident");
            System.out.println("[10] Change incident status");
            System.out.println("[11] Mark false positive");
            System.out.println("[12] Add note");
            System.out.println("[13] Add tag");
            System.out.println("[14] Link incidents");
            System.out.println("[15] Command mode");
            System.out.println("[0] Back");
            System.out.print("soc/incident > ");
            String option = scanner.nextLine().trim();

            switch (option) {
                case "1" -> printIncidentTable(incidentService.getAll());
                case "2" -> showIncidentDetails();
                case "3" -> createIncidentFlow();
                case "4" -> updateIncidentFlow();
                case "5" -> deleteIncidentFlow();
                case "6" -> assignIncidentFlow();
                case "7" -> escalateIncidentFlow();
                case "8" -> closeIncidentFlow();
                case "9" -> reopenIncidentFlow();
                case "10" -> changeStatusFlow();
                case "11" -> falsePositiveFlow();
                case "12" -> addNoteFlow();
                case "13" -> addTagFlow();
                case "14" -> linkIncidentsFlow();
                case "15" -> commandMode();
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private void userMenu() {
        if (!userService.isAdmin()) {
            System.out.println("Access denied. Admin role required.");
            return;
        }

        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("User Management");
            drawLine("-");
            System.out.println("[1] List users");
            System.out.println("[2] Create user");
            System.out.println("[0] Back");
            System.out.print("soc/user > ");

            switch (scanner.nextLine().trim()) {
                case "1" -> printUserTable(userService.getAllUsers());
                case "2" -> createUserFlow();
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private void searchMenu() {
        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("Search & Filter");
            drawLine("-");
            System.out.println("[1] Search by ID");
            System.out.println("[2] Search by severity");
            System.out.println("[3] Search by analyst");
            System.out.println("[4] Search by status");
            System.out.println("[5] Search by tag");
            System.out.println("[6] Search by date");
            System.out.println("[7] Filter open incidents");
            System.out.println("[8] Filter critical incidents");
            System.out.println("[9] Filter escalated incidents");
            System.out.println("[10] Analyst workload");
            System.out.println("[0] Back");
            System.out.print("soc/search > ");
            String option = scanner.nextLine().trim();

            switch (option) {
                case "1" -> {
                    int id = askInt("Incident ID > ");
                    Incident incident = searchService.byId(id);
                    if (incident == null) System.out.println("No incident found.");
                    else printIncidentTable(List.of(incident));
                }
                case "2" -> printIncidentTable(searchService.bySeverity(askEnum(Severity.class, "Severity (LOW/MEDIUM/HIGH/CRITICAL) > ")));
                case "3" -> {
                    System.out.print("Analyst username > ");
                    printIncidentTable(searchService.byAnalyst(scanner.nextLine().trim()));
                }
                case "4" -> printIncidentTable(searchService.byStatus(askEnum(Status.class, "Status > ")));
                case "5" -> {
                    System.out.print("Tag > ");
                    printIncidentTable(searchService.byTag(scanner.nextLine().trim()));
                }
                case "6" -> {
                    LocalDate date = askDate("Date (yyyy-MM-dd) > ");
                    printIncidentTable(searchService.byDate(date));
                }
                case "7" -> printIncidentTable(searchService.openIncidents());
                case "8" -> printIncidentTable(searchService.criticalIncidents());
                case "9" -> printIncidentTable(searchService.escalatedIncidents());
                case "10" -> printAnalystWorkload();
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private void reportMenu() {
        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("Reports & Analytics");
            drawLine("-");
            System.out.println("[1] Summary");
            System.out.println("[2] By severity");
            System.out.println("[3] By analyst");
            System.out.println("[4] Critical incident report");
            System.out.println("[5] Daily report");
            System.out.println("[6] Export CSV");
            System.out.println("[0] Back");
            System.out.print("soc/report > ");

            String option = scanner.nextLine().trim();
            switch (option) {
                case "1" -> printReportSummary();
                case "2" -> printSeverityBreakdown();
                case "3" -> printAnalystBreakdown();
                case "4" -> printCriticalReport();
                case "5" -> printDailyReport();
                case "6" -> exportReportCsvFlow();
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private void auditMenu() {
        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("Audit Logs");
            drawLine("-");
            System.out.println("[1] View recent logs");
            System.out.println("[2] Filter by actor");
            System.out.println("[3] Filter by action");
            System.out.println("[4] Filter by date");
            System.out.println("[5] Export CSV");
            System.out.println("[0] Back");
            System.out.print("soc/audit > ");

            String option = scanner.nextLine().trim();
            switch (option) {
                case "1" -> printAuditTable(auditService.getAll());
                case "2" -> {
                    System.out.print("Actor username > ");
                    String actor = scanner.nextLine().trim();
                    printAuditTable(filterAuditByActor(actor));
                }
                case "3" -> {
                    System.out.print("Action keyword > ");
                    String action = scanner.nextLine().trim();
                    printAuditTable(filterAuditByAction(action));
                }
                case "4" -> {
                    LocalDate date = askDate("Date (yyyy-MM-dd) > ");
                    printAuditTable(filterAuditByDate(date));
                }
                case "5" -> exportAuditCsvFlow();
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private void commandMode() {
        System.out.println("Command mode started. Type 'help' for commands, 'back' to return.");
        while (true) {
            System.out.print("soc> ");
            String line = scanner.nextLine().trim();
            if (line.equalsIgnoreCase("back") || line.equalsIgnoreCase("exit")) break;
            if (line.isBlank()) continue;
            if (line.equalsIgnoreCase("help")) {
                printCommandHelp();
                continue;
            }

            String[] parts = line.split("\\s+");
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("list")) {
                printIncidentTable(incidentService.getAll());
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("save")) {
                System.out.println(database.saveNow());
                continue;
            }
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("backup")) {
                String label = parts.length >= 3 ? parts[2] : "soc_backup";
                System.out.println(database.createBackup(label));
                continue;
            }
            if (parts.length >= 3 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("restore")) {
                System.out.println(database.restoreBackup(parts[2]));
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("status")) {
                System.out.println(database.databaseStatus());
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("backups")) {
                System.out.println(database.listBackups());
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("restore-latest")) {
                System.out.println(database.restoreLatestBackup());
                continue;
            }
            if (parts.length >= 3 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("delete-backup")) {
                System.out.println(database.deleteBackup(parts[2]));
                continue;
            }
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("export")) {
                String filePath = parts.length >= 3 ? joinPartsFrom(parts, 2) : askLine("Export file path > ");
                System.out.println(database.exportDatabase(filePath));
                continue;
            }
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("import")) {
                String filePath = parts.length >= 3 ? joinPartsFrom(parts, 2) : askLine("Import file path > ");
                System.out.println(database.importDatabase(filePath));
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("validate")) {
                System.out.println(database.validateDatabase());
                continue;
            }
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("validate-file")) {
                String filePath = parts.length >= 3 ? joinPartsFrom(parts, 2) : askLine("Validate file path > ");
                System.out.println(database.validateDatabaseFile(filePath));
                continue;
            }
            if (parts.length == 2 && parts[0].equalsIgnoreCase("db") && parts[1].equalsIgnoreCase("recover")) {
                System.out.println(database.recoverDatabaseFromLatestBackup());
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("report") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("critical")) {
                System.out.println(exportIncidentsCsv(searchService.criticalIncidents(), "report_critical"));
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("report") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("daily")) {
                try {
                    LocalDate date = LocalDate.parse(parts[3], dateFormat);
                    System.out.println(exportIncidentsCsv(reportService.dailyReport(date), "report_daily_" + date));
                } catch (DateTimeParseException ignored) {
                    System.out.println("Invalid date. Use yyyy-MM-dd.");
                }
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("audit") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("all")) {
                System.out.println(exportAuditCsv(auditService.getAll(), "audit_all"));
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("audit") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("actor")) {
                System.out.println(exportAuditCsv(filterAuditByActor(parts[3]), "audit_actor_" + parts[3].toLowerCase()));
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("audit") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("action")) {
                System.out.println(exportAuditCsv(filterAuditByAction(parts[3]), "audit_action_" + parts[3].toLowerCase()));
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("audit") && parts[1].equalsIgnoreCase("export")
                    && parts[2].equalsIgnoreCase("date")) {
                try {
                    LocalDate date = LocalDate.parse(parts[3], dateFormat);
                    System.out.println(exportAuditCsv(filterAuditByDate(date), "audit_date_" + date));
                } catch (DateTimeParseException ignored) {
                    System.out.println("Invalid date. Use yyyy-MM-dd.");
                }
                continue;
            }
            if (parts.length >= 2 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("create")) {
                createIncidentFlow();
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("show")) {
                int id = parseIntSafe(parts[2]);
                if (id < 0) {
                    System.out.println("Invalid incident id.");
                    continue;
                }
                printSingleIncidentDetails(id);
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("assign")) {
                int id = parseIntSafe(parts[2]);
                if (id < 0) {
                    System.out.println("Invalid incident id.");
                    continue;
                }
                if (incidentService.assignAnalyst(id, parts[3], userService.getCurrentUser().getUsername())) {
                    System.out.println("Assignment updated.");
                } else {
                    System.out.println("Assignment failed.");
                }
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("close")) {
                int id = parseIntSafe(parts[2]);
                if (id >= 0 && incidentService.closeIncident(id, userService.getCurrentUser().getUsername())) {
                    System.out.println("Incident closed.");
                } else {
                    System.out.println("Close operation failed.");
                }
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("escalate")) {
                int id = parseIntSafe(parts[2]);
                if (id >= 0 && incidentService.escalateIncident(id, userService.getCurrentUser().getUsername())) {
                    System.out.println("Incident escalated.");
                } else {
                    System.out.println("Escalation failed.");
                }
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("reopen")) {
                int id = parseIntSafe(parts[2]);
                if (id >= 0 && incidentService.reopenIncident(id, userService.getCurrentUser().getUsername())) {
                    System.out.println("Incident reopened.");
                } else {
                    System.out.println("Reopen operation failed.");
                }
                continue;
            }
            if (parts.length == 3 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("false-positive")) {
                int id = parseIntSafe(parts[2]);
                if (id >= 0 && incidentService.markFalsePositive(id, userService.getCurrentUser().getUsername())) {
                    System.out.println("Incident marked as false positive.");
                } else {
                    System.out.println("Operation failed.");
                }
                continue;
            }
            if (parts.length == 4 && parts[0].equalsIgnoreCase("incident") && parts[1].equalsIgnoreCase("status")) {
                int id = parseIntSafe(parts[2]);
                if (id < 0) {
                    System.out.println("Invalid incident id.");
                    continue;
                }
                Status status;
                try {
                    status = Status.valueOf(parts[3].toUpperCase());
                } catch (IllegalArgumentException ignored) {
                    System.out.println("Invalid status.");
                    continue;
                }
                if (incidentService.changeStatus(id, status, userService.getCurrentUser().getUsername())) {
                    System.out.println("Status updated to " + status + ".");
                } else {
                    System.out.println("Status update failed.");
                }
                continue;
            }
            System.out.println("Unknown command.");
        }
    }

    private void showIncidentDetails() {
        int id = askInt("Incident ID > ");
        printSingleIncidentDetails(id);
    }

    private void printSingleIncidentDetails(int id) {
        Incident incident = incidentService.findById(id);
        if (incident == null) {
            System.out.println("Incident not found.");
            return;
        }

        drawLine("=");
        System.out.printf("Incident ID : %d%n", incident.getId());
        System.out.printf("Title       : %s%n", incident.getTitle());
        System.out.printf("Severity    : %s%n", incident.getSeverity());
        System.out.printf("Priority    : %s%n", incident.getPriority());
        System.out.printf("Status      : %s%n", incident.getStatus());
        System.out.printf("Analyst     : %s%n", incident.getAnalyst());
        System.out.printf("Asset       : %s%n", incident.getAsset());
        System.out.printf("Created     : %s%n", incident.getCreatedAt().format(dateTimeFormat));
        System.out.println("Description :");
        System.out.println(crop(incident.getDescription(), 120));
        System.out.println("Tags        :");
        System.out.println(incident.getTags().isEmpty() ? "-" : String.join(", ", incident.getTags()));
        System.out.println("Linked      :");
        System.out.println(incident.getLinkedIncidentIds().isEmpty() ? "-" : incident.getLinkedIncidentIds().toString());
        System.out.println("Notes       :");
        if (incident.getNotes().isEmpty()) {
            System.out.println("-");
        } else {
            for (Note note : incident.getNotes()) {
                System.out.printf("[%s] %s: %s%n", note.getTimestamp().format(dateTimeFormat), note.getAuthor(), note.getMessage());
            }
        }
    }

    private void createIncidentFlow() {
        System.out.print("Title > ");
        String title = scanner.nextLine().trim();
        System.out.print("Description > ");
        String description = scanner.nextLine().trim();
        Severity severity = askEnum(Severity.class, "Severity (LOW/MEDIUM/HIGH/CRITICAL) > ");
        Priority priority = askEnum(Priority.class, "Priority (P1/P2/P3/P4) > ");
        System.out.print("Asset > ");
        String asset = scanner.nextLine().trim();

        Incident created = incidentService.createIncident(
                title,
                description,
                severity,
                priority,
                asset,
                userService.getCurrentUser().getUsername()
        );
        System.out.println("Incident created with ID: " + created.getId());
    }

    private void updateIncidentFlow() {
        int id = askInt("Incident ID to update > ");
        Incident incident = incidentService.findById(id);
        if (incident == null) {
            System.out.println("Incident not found.");
            return;
        }

        System.out.print("Title [" + incident.getTitle() + "] > ");
        String title = scanner.nextLine().trim();
        if (title.isBlank()) title = incident.getTitle();

        System.out.print("Description [" + crop(incident.getDescription(), 35) + "] > ");
        String description = scanner.nextLine().trim();
        if (description.isBlank()) description = incident.getDescription();

        Severity severity = askEnumOrDefault(Severity.class, "Severity [" + incident.getSeverity() + "] > ", incident.getSeverity());
        Priority priority = askEnumOrDefault(Priority.class, "Priority [" + incident.getPriority() + "] > ", incident.getPriority());

        boolean ok = incidentService.updateIncident(
                id,
                title,
                description,
                severity,
                priority,
                userService.getCurrentUser().getUsername()
        );
        System.out.println(ok ? "Incident updated." : "Update failed.");
    }

    private void deleteIncidentFlow() {
        if (!userService.isAdmin()) {
            System.out.println("Only admin can delete incidents.");
            return;
        }
        int id = askInt("Incident ID to delete > ");
        boolean ok = incidentService.deleteIncident(id, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incident deleted." : "Incident not found.");
    }

    private void assignIncidentFlow() {
        int id = askInt("Incident ID > ");
        System.out.print("Analyst username > ");
        String analyst = scanner.nextLine().trim();
        User user = userService.findByUsername(analyst);
        if (user == null || user.getRole() != Role.ANALYST) {
            System.out.println("Analyst account not found.");
            return;
        }
        boolean ok = incidentService.assignAnalyst(id, analyst, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incident assignment updated." : "Incident not found.");
    }

    private void escalateIncidentFlow() {
        int id = askInt("Incident ID > ");
        boolean ok = incidentService.escalateIncident(id, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incident escalated to P1." : "Incident not found.");
    }

    private void closeIncidentFlow() {
        int id = askInt("Incident ID > ");
        boolean ok = incidentService.closeIncident(id, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incident closed." : "Incident not found.");
    }

    private void reopenIncidentFlow() {
        int id = askInt("Incident ID > ");
        boolean ok = incidentService.reopenIncident(id, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incident reopened." : "Incident not found.");
    }

    private void falsePositiveFlow() {
        int id = askInt("Incident ID > ");
        boolean ok = incidentService.markFalsePositive(id, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Marked as false positive." : "Incident not found.");
    }

    private void changeStatusFlow() {
        int id = askInt("Incident ID > ");
        Status status = askEnum(Status.class, "New status > ");
        boolean ok = incidentService.changeStatus(id, status, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Status updated to " + status + "." : "Incident not found.");
    }

    private void addNoteFlow() {
        int id = askInt("Incident ID > ");
        System.out.print("Note text > ");
        String text = scanner.nextLine();
        boolean ok = incidentService.addNote(id, userService.getCurrentUser().getUsername(), text);
        System.out.println(ok ? "Note added." : "Unable to add note.");
    }

    private void addTagFlow() {
        int id = askInt("Incident ID > ");
        System.out.print("Tag > ");
        String tag = scanner.nextLine().trim();
        boolean ok = incidentService.addTag(id, tag, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Tag added." : "Unable to add tag.");
    }

    private void linkIncidentsFlow() {
        int sourceId = askInt("Source incident ID > ");
        int targetId = askInt("Target incident ID > ");
        boolean ok = incidentService.linkIncidents(sourceId, targetId, userService.getCurrentUser().getUsername());
        System.out.println(ok ? "Incidents linked." : "Failed to link incidents.");
    }

    private void createUserFlow() {
        System.out.print("Username > ");
        String username = scanner.nextLine().trim();
        System.out.print("Password > ");
        String password = scanner.nextLine().trim();
        Role role = askEnum(Role.class, "Role (ADMIN/ANALYST) > ");
        User created = userService.createUser(username, password, role, userService.getCurrentUser().getUsername());
        if (created == null) {
            System.out.println("Username already exists.");
            return;
        }
        System.out.println("User created: " + created.getUsername());
    }

    private void printIncidentTable(List<Incident> incidents) {
        if (incidents == null || incidents.isEmpty()) {
            System.out.println("No incidents to display.");
            return;
        }
        List<Incident> safeList = new ArrayList<>(incidents);
        safeList.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        int pageSize = 10;
        int totalPages = (safeList.size() + pageSize - 1) / pageSize;
        int page = 0;

        while (page < totalPages) {
            int start = page * pageSize;
            int end = Math.min(start + pageSize, safeList.size());

            System.out.printf("%-4s %-10s %-14s %-10s %-36s%n", "ID", "Severity", "Status", "Analyst", "Title");
            drawLine("-");
            for (int i = start; i < end; i++) {
                Incident incident = safeList.get(i);
                System.out.printf("%-4d %-10s %-14s %-10s %-36s%n",
                        incident.getId(),
                        incident.getSeverity(),
                        incident.getStatus(),
                        crop(incident.getAnalyst(), 10),
                        crop(incident.getTitle(), 36));
            }

            if (totalPages <= 1) break;

            System.out.printf("Page %d/%d  (n = next, q = quit) > ", page + 1, totalPages);
            String action = scanner.nextLine().trim();
            if (action.equalsIgnoreCase("q")) break;
            if (action.equalsIgnoreCase("n")) {
                page++;
            } else {
                System.out.println("Use n or q.");
            }
        }
    }

    private void printUserTable(List<User> users) {
        if (users.isEmpty()) {
            System.out.println("No users available.");
            return;
        }
        System.out.printf("%-4s %-15s %-10s %-17s %-8s%n", "ID", "Username", "Role", "Last Login", "Active");
        drawLine("-");
        for (User user : users) {
            String last = user.getLastLogin() == null ? "-" : user.getLastLogin().format(dateTimeFormat);
            System.out.printf("%-4d %-15s %-10s %-17s %-8s%n",
                    user.getId(), user.getUsername(), user.getRole(), last, user.isActive());
        }
    }

    private void printAnalystWorkload() {
        Map<String, Integer> byAnalyst = reportService.byAnalyst();
        if (byAnalyst.isEmpty()) {
            System.out.println("No analyst workload data.");
            return;
        }
        System.out.printf("%-15s %-10s%n", "Analyst", "Incidents");
        drawLine("-");
        for (Map.Entry<String, Integer> entry : byAnalyst.entrySet()) {
            System.out.printf("%-15s %-10d%n", entry.getKey(), entry.getValue());
        }
    }

    private void printReportSummary() {
        drawLine("-");
        System.out.printf("Total incidents : %d%n", reportService.totalIncidents());
        System.out.printf("Open incidents  : %d%n", reportService.openIncidents());
        System.out.printf("Closed incidents: %d%n", reportService.closedIncidents());
        System.out.printf("Critical count  : %d%n", searchService.criticalIncidents().size());
    }

    private void printSeverityBreakdown() {
        drawLine("-");
        System.out.printf("%-10s %s%n", "Severity", "Incidents");
        drawLine("-");
        for (Map.Entry<Severity, Integer> entry : reportService.bySeverity().entrySet()) {
            System.out.printf("%-10s %d%n", entry.getKey(), entry.getValue());
        }
    }

    private void printAnalystBreakdown() {
        drawLine("-");
        System.out.printf("%-12s %s%n", "Analyst", "Incidents");
        drawLine("-");
        Map<String, Integer> analystCounts = reportService.byAnalyst();
        if (analystCounts.isEmpty()) {
            System.out.println("No assignments yet.");
            return;
        }
        for (Map.Entry<String, Integer> entry : analystCounts.entrySet()) {
            System.out.printf("%-12s %d%n", entry.getKey(), entry.getValue());
        }
    }

    private void printCriticalReport() {
        drawLine("-");
        System.out.println("Critical Incident Report");
        drawLine("-");
        printIncidentTable(searchService.criticalIncidents());
    }

    private void printDailyReport() {
        LocalDate date = askDate("Daily report date (yyyy-MM-dd) > ");
        List<Incident> daily = reportService.dailyReport(date);
        System.out.println("Daily incidents for " + date.format(dateFormat));
        printIncidentTable(daily);
    }

    private int askInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim();
            try {
                return Integer.parseInt(raw);
            } catch (NumberFormatException ignored) {
                System.out.println("Enter a valid number.");
            }
        }
    }

    private int parseIntSafe(String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private LocalDate askDate(String prompt) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim();
            try {
                return LocalDate.parse(raw, dateFormat);
            } catch (DateTimeParseException ignored) {
                System.out.println("Invalid date. Expected format: yyyy-MM-dd");
            }
        }
    }

    private <E extends Enum<E>> E askEnum(Class<E> enumClass, String prompt) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim();
            if (raw.isBlank()) {
                System.out.println("Input cannot be empty.");
                continue;
            }
            try {
                return Enum.valueOf(enumClass, raw.toUpperCase());
            } catch (IllegalArgumentException ignored) {
                System.out.println("Invalid input.");
            }
        }
    }

    private <E extends Enum<E>> E askEnumOrDefault(Class<E> enumClass, String prompt, E defaultValue) {
        while (true) {
            System.out.print(prompt);
            String raw = scanner.nextLine().trim();
            if (raw.isBlank()) return defaultValue;
            try {
                return Enum.valueOf(enumClass, raw.toUpperCase());
            } catch (IllegalArgumentException ignored) {
                System.out.println("Invalid input.");
            }
        }
    }

    private void printCommandHelp() {
        drawLine("-");
        System.out.println("Command Reference");
        drawLine("-");
        System.out.println("db save");
        System.out.println("db backup <label>");
        System.out.println("db restore <backup-file>");
        System.out.println("db restore-latest");
        System.out.println("db backups");
        System.out.println("db delete-backup <backup-file>");
        System.out.println("db export <file-path>");
        System.out.println("db import <file-path>");
        System.out.println("db validate");
        System.out.println("db validate-file <file-path>");
        System.out.println("db recover");
        System.out.println("db status");
        System.out.println("incident list");
        System.out.println("incident show <id>");
        System.out.println("incident create");
        System.out.println("incident assign <id> <analyst>");
        System.out.println("incident close <id>");
        System.out.println("incident reopen <id>");
        System.out.println("incident escalate <id>");
        System.out.println("incident false-positive <id>");
        System.out.println("incident status <id> <STATUS>");
        System.out.println("report export critical");
        System.out.println("report export daily <yyyy-MM-dd>");
        System.out.println("audit export all");
        System.out.println("audit export actor <username>");
        System.out.println("audit export action <keyword>");
        System.out.println("audit export date <yyyy-MM-dd>");
    }

    private void databaseToolsMenu() {
        boolean stay = true;
        while (stay) {
            drawLine("-");
            System.out.println("Database Tools");
            drawLine("-");
            System.out.println("[1] Save now");
            System.out.println("[2] Create backup");
            System.out.println("[3] Restore backup (file)");
            System.out.println("[4] Restore latest backup");
            System.out.println("[5] List backups");
            System.out.println("[6] Delete backup");
            System.out.println("[7] Export database JSON");
            System.out.println("[8] Import database JSON");
            System.out.println("[9] Validate current database");
            System.out.println("[10] Validate JSON file");
            System.out.println("[11] Recover from latest backup");
            System.out.println("[12] Status");
            System.out.println("[0] Back");
            System.out.print("soc/db > ");

            String option = scanner.nextLine().trim();
            switch (option) {
                case "1" -> System.out.println(database.saveNow());
                case "2" -> {
                    System.out.print("Backup label > ");
                    String label = scanner.nextLine().trim();
                    System.out.println(database.createBackup(label.isBlank() ? "soc_backup" : label));
                }
                case "3" -> {
                    System.out.print("Backup file name > ");
                    String file = scanner.nextLine().trim();
                    System.out.println(database.restoreBackup(file));
                }
                case "4" -> System.out.println(database.restoreLatestBackup());
                case "5" -> System.out.println(database.listBackups());
                case "6" -> {
                    System.out.print("Backup file name to delete > ");
                    String file = scanner.nextLine().trim();
                    System.out.println(database.deleteBackup(file));
                }
                case "7" -> {
                    System.out.print("Export file path > ");
                    String filePath = scanner.nextLine().trim();
                    System.out.println(database.exportDatabase(filePath));
                }
                case "8" -> {
                    System.out.print("Import file path > ");
                    String filePath = scanner.nextLine().trim();
                    System.out.println(database.importDatabase(filePath));
                }
                case "9" -> System.out.println(database.validateDatabase());
                case "10" -> {
                    System.out.print("Validate file path > ");
                    String filePath = scanner.nextLine().trim();
                    System.out.println(database.validateDatabaseFile(filePath));
                }
                case "11" -> System.out.println(database.recoverDatabaseFromLatestBackup());
                case "12" -> System.out.println(database.databaseStatus());
                case "0" -> stay = false;
                default -> System.out.println("Invalid option.");
            }
            if (stay) pause();
        }
    }

    private String joinPartsFrom(String[] parts, int startIndex) {
        if (parts == null || startIndex >= parts.length) return "";
        StringBuilder out = new StringBuilder();
        for (int i = startIndex; i < parts.length; i++) {
            if (i > startIndex) out.append(" ");
            out.append(parts[i]);
        }
        return out.toString().trim();
    }

    private String askLine(String prompt) {
        System.out.print(prompt);
        return scanner.nextLine().trim();
    }

    private void printAuditTable(List<AuditLog> logs) {
        if (logs == null || logs.isEmpty()) {
            System.out.println("No audit logs found.");
            return;
        }

        int pageSize = 12;
        int totalPages = (logs.size() + pageSize - 1) / pageSize;
        int page = 0;
        while (page < totalPages) {
            int start = page * pageSize;
            int end = Math.min(start + pageSize, logs.size());

            System.out.printf("%-17s %-10s %-20s %s%n", "Timestamp", "Actor", "Action", "Details");
            drawLine("-");
            for (int i = start; i < end; i++) {
                AuditLog log = logs.get(i);
                System.out.printf("%-17s %-10s %-20s %s%n",
                        log.getTimestamp().format(dateTimeFormat),
                        crop(log.getActor(), 10),
                        crop(log.getAction(), 20),
                        crop(log.getDetails(), 60));
            }

            if (totalPages <= 1) break;

            System.out.printf("Page %d/%d  (n = next, q = quit) > ", page + 1, totalPages);
            String action = scanner.nextLine().trim();
            if (action.equalsIgnoreCase("q")) break;
            if (action.equalsIgnoreCase("n")) {
                page++;
            } else {
                System.out.println("Use n or q.");
            }
        }
    }

    private List<AuditLog> filterAuditByActor(String actor) {
        String keyword = actor == null ? "" : actor.trim().toLowerCase();
        List<AuditLog> matches = new ArrayList<>();
        for (AuditLog log : auditService.getAll()) {
            if (log.getActor().toLowerCase().contains(keyword)) {
                matches.add(log);
            }
        }
        return matches;
    }

    private List<AuditLog> filterAuditByAction(String action) {
        String keyword = action == null ? "" : action.trim().toLowerCase();
        List<AuditLog> matches = new ArrayList<>();
        for (AuditLog log : auditService.getAll()) {
            if (log.getAction().toLowerCase().contains(keyword)) {
                matches.add(log);
            }
        }
        return matches;
    }

    private List<AuditLog> filterAuditByDate(LocalDate date) {
        List<AuditLog> matches = new ArrayList<>();
        for (AuditLog log : auditService.getAll()) {
            if (log.getTimestamp().toLocalDate().equals(date)) {
                matches.add(log);
            }
        }
        return matches;
    }

    private void exportReportCsvFlow() {
        drawLine("-");
        System.out.println("Report CSV Export");
        drawLine("-");
        System.out.println("[1] Summary");
        System.out.println("[2] Severity breakdown");
        System.out.println("[3] Analyst breakdown");
        System.out.println("[4] Critical incidents");
        System.out.println("[5] Daily incidents");
        System.out.print("Select export > ");

        String option = scanner.nextLine().trim();
        String result;
        switch (option) {
            case "1" -> result = exportSummaryCsv();
            case "2" -> result = exportSeverityCsv();
            case "3" -> result = exportAnalystCsv();
            case "4" -> result = exportIncidentsCsv(searchService.criticalIncidents(), "report_critical");
            case "5" -> {
                LocalDate date = askDate("Daily report date (yyyy-MM-dd) > ");
                result = exportIncidentsCsv(reportService.dailyReport(date), "report_daily_" + date);
            }
            default -> {
                System.out.println("Invalid export option.");
                return;
            }
        }
        System.out.println(result);
    }

    private void exportAuditCsvFlow() {
        drawLine("-");
        System.out.println("Audit CSV Export");
        drawLine("-");
        System.out.println("[1] All logs");
        System.out.println("[2] Logs by actor");
        System.out.println("[3] Logs by action");
        System.out.println("[4] Logs by date");
        System.out.print("Select export > ");

        String option = scanner.nextLine().trim();
        String result;
        switch (option) {
            case "1" -> result = exportAuditCsv(auditService.getAll(), "audit_all");
            case "2" -> {
                System.out.print("Actor username > ");
                String actor = scanner.nextLine().trim();
                result = exportAuditCsv(filterAuditByActor(actor), "audit_actor_" + actor.toLowerCase());
            }
            case "3" -> {
                System.out.print("Action keyword > ");
                String action = scanner.nextLine().trim();
                result = exportAuditCsv(filterAuditByAction(action), "audit_action_" + action.toLowerCase());
            }
            case "4" -> {
                LocalDate date = askDate("Date (yyyy-MM-dd) > ");
                result = exportAuditCsv(filterAuditByDate(date), "audit_date_" + date);
            }
            default -> {
                System.out.println("Invalid export option.");
                return;
            }
        }
        System.out.println(result);
    }

    private String exportSummaryCsv() {
        List<String> lines = new ArrayList<>();
        lines.add("metric,value");
        lines.add("total_incidents," + reportService.totalIncidents());
        lines.add("open_incidents," + reportService.openIncidents());
        lines.add("closed_incidents," + reportService.closedIncidents());
        lines.add("critical_incidents," + searchService.criticalIncidents().size());
        return writeCsv("report_summary", lines);
    }

    private String exportSeverityCsv() {
        List<String> lines = new ArrayList<>();
        lines.add("severity,count");
        for (Map.Entry<Severity, Integer> entry : reportService.bySeverity().entrySet()) {
            lines.add(entry.getKey() + "," + entry.getValue());
        }
        return writeCsv("report_severity", lines);
    }

    private String exportAnalystCsv() {
        List<String> lines = new ArrayList<>();
        lines.add("analyst,count");
        Map<String, Integer> byAnalyst = reportService.byAnalyst();
        if (byAnalyst.isEmpty()) {
            lines.add("none,0");
        } else {
            for (Map.Entry<String, Integer> entry : byAnalyst.entrySet()) {
                lines.add(csvEscape(entry.getKey()) + "," + entry.getValue());
            }
        }
        return writeCsv("report_analyst", lines);
    }

    private String exportIncidentsCsv(List<Incident> incidents, String reportName) {
        List<String> lines = new ArrayList<>();
        lines.add("id,title,severity,priority,status,analyst,asset,created,tags");
        for (Incident incident : incidents) {
            lines.add(
                    incident.getId() + ","
                            + csvEscape(incident.getTitle()) + ","
                            + incident.getSeverity() + ","
                            + incident.getPriority() + ","
                            + incident.getStatus() + ","
                            + csvEscape(incident.getAnalyst()) + ","
                            + csvEscape(incident.getAsset()) + ","
                            + incident.getCreatedAt().format(dateTimeFormat) + ","
                            + csvEscape(String.join("|", incident.getTags()))
            );
        }
        return writeCsv(reportName, lines);
    }

    private String exportAuditCsv(List<AuditLog> logs, String reportName) {
        List<String> lines = new ArrayList<>();
        lines.add("timestamp,actor,action,details");
        for (AuditLog log : logs) {
            lines.add(
                    log.getTimestamp().format(dateTimeFormat) + ","
                            + csvEscape(log.getActor()) + ","
                            + csvEscape(log.getAction()) + ","
                            + csvEscape(log.getDetails())
            );
        }
        return writeCsv(reportName, lines);
    }

    private String writeCsv(String filePrefix, List<String> lines) {
        String safePrefix = filePrefix.replaceAll("[^a-zA-Z0-9_\\-]", "_");
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        Path exportDir = Path.of("exports");
        Path outputFile = exportDir.resolve(safePrefix + "_" + stamp + ".csv");
        try {
            Files.createDirectories(exportDir);
            Files.write(outputFile, lines, StandardCharsets.UTF_8);
            return "CSV exported: " + outputFile.toAbsolutePath();
        } catch (IOException ex) {
            return "Export failed: " + ex.getMessage();
        }
    }

    private String csvEscape(String value) {
        String text = value == null ? "" : value;
        boolean needsQuote = text.contains(",") || text.contains("\"") || text.contains("\n");
        if (!needsQuote) return text;
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private String crop(String text, int size) {
        if (text == null) return "";
        if (text.length() <= size) return text;
        return text.substring(0, Math.max(0, size - 3)) + "...";
    }

    private void drawLine(String unit) {
        System.out.println(unit.repeat(50));
    }

    private void printCentered(String text, int width) {
        int space = Math.max(0, (width - text.length()) / 2);
        System.out.println(" ".repeat(space) + text);
    }

    private void pause() {
        System.out.println();
        System.out.print("Press Enter to continue...");
        scanner.nextLine();
        System.out.println();
    }
}
