package com.example.books;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;

public class BookController {
    private final AtomicInteger seq = new AtomicInteger(1020);
    private final List<Book> store;

    public BookController() {
        store = init();
        seq.set(store.stream().mapToInt(Book::getId).max().orElse(1000));
    }

    public List<Book> getBooks() {
        return store;
    }

    public Optional<Book> findById(int id) {
        return store.stream().filter(b -> b.getId() == id).findFirst();
    }

    public void addBook(String title, String author) {
        int id = seq.incrementAndGet();
        store.add(new Book(id, title, author));
    }

    public void updateBook(int id, String title, String author) {
        findById(id).ifPresent(b -> {
            // replace by new instance
            int idx = store.indexOf(b);
            store.set(idx, new Book(id, title, author));
        });
    }

    public void deleteBook(int id) {
        findById(id).ifPresent(b -> store.remove(b));
    }

    private List<Book> init() {
        return new ArrayList<>(Arrays.asList(
                new Book(1001, "J2EE", "Huy Cuong"),
                new Book(1002, "Clean Code", "Robert C. Martin"),
                new Book(1003, "Effective Java", "Joshua Bloch"),
                new Book(1004, "Java Concurrency in Practice", "Brian Goetz"),
                new Book(1005, "Head First Design Patterns", "Eric Freeman"),
                new Book(1006, "Spring in Action", "Craig Walls"),
                new Book(1007, "Hibernate Tips", "Vlad Mihalcea"),
                new Book(1008, "Microservices Patterns", "Chris Richardson"),
                new Book(1009, "Domain-Driven Design", "Eric Evans"),
                new Book(1010, "Refactoring", "Martin Fowler"),
                new Book(1011, "The Pragmatic Programmer", "Andrew Hunt"),
                new Book(1012, "Clean Architecture", "Robert C. Martin"),
                new Book(1013, "Designing Data-Intensive Applications", "Martin Kleppmann"),
                new Book(1014, "Test-Driven Development", "Kent Beck"),
                new Book(1015, "Groovy in Action", "Dierk König"),
                new Book(1016, "Kotlin in Action", "Dmitry Jemerov"),
                new Book(1017, "Algorithms", "Robert Sedgewick"),
                new Book(1018, "Patterns of Enterprise Application Architecture", "Martin Fowler"),
                new Book(1019, "Working Effectively with Legacy Code", "Michael Feathers"),
                new Book(1020, "Effective Unit Testing", "Lasse Koskela")
        ));
    }
}
