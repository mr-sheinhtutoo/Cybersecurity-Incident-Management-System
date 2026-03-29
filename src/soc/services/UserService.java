package soc.services;

import soc.FakeDatabase;
import soc.enums.Role;
import soc.models.User;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class UserService {
    private final FakeDatabase database;
    private final AuditService auditService;
    private User currentUser;

    public UserService(FakeDatabase database, AuditService auditService) {
        this.database = database;
        this.auditService = auditService;
    }

    public User login(String username, String password) {
        for (User user : database.getUsers()) {
            if (!user.isActive()) continue;
            if (user.getUsername().equalsIgnoreCase(username) && user.getPassword().equals(password)) {
                currentUser = user;
                currentUser.setLastLogin(LocalDateTime.now());
                auditService.log(user.getUsername(), "LOGIN", "User logged in");
                return currentUser;
            }
        }
        return null;
    }

    public void logout() {
        if (currentUser != null) {
            auditService.log(currentUser.getUsername(), "LOGOUT", "User logged out");
        }
        currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isAdmin() {
        return currentUser != null && currentUser.getRole() == Role.ADMIN;
    }

    public User findByUsername(String username) {
        for (User user : database.getUsers()) {
            if (user.getUsername().equalsIgnoreCase(username)) {
                return user;
            }
        }
        return null;
    }

    public List<User> getAllUsers() {
        List<User> users = database.getUsers();
        users.sort(Comparator.comparing(User::getUsername));
        return users;
    }

    public User createUser(String username, String password, Role role, String actor) {
        if (findByUsername(username) != null) return null;

        User user = new User(database.nextUserId(), username.trim(), password, role);
        database.getUsers().add(user);
        auditService.log(actor, "USER_CREATED", "Created user " + user.getUsername() + " (" + role + ")");
        return user;
    }
}
