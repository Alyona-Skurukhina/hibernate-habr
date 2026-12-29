package ru.habr.hibernate;

public class Main {
    public static void main(String[] args) {
        String dbMode = (args.length > 0) ? args[0].toLowerCase() : "h2";
        new HabrApplication().run(dbMode);
    }
}
