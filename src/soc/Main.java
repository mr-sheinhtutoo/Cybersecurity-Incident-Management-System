package soc;

public class Main {
    public static void main(String[] args) {
        FakeDatabase database = new FakeDatabase();
        database.initialize();
        database.seed();

        Menu menu = new Menu(database);
        menu.start();
    }
}
