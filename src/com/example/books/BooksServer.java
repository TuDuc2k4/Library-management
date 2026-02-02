package com.example.books;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.example.home.HomeController;
import com.example.templating.MiniThyme;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.stream.Collectors;

public class BooksServer {
    private static final int PORT = 8080;
    private static final Path TEMPLATE_ROOT = Path.of("resources").resolve("templates");
    private static final MiniThyme thyme = new MiniThyme(TEMPLATE_ROOT);

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/home", new HomeHandler());
        server.createContext("/", new HomeHandler());
        BookController controller = new BookController();
        server.createContext("/api/books", new BooksHandler(controller));
        server.createContext("/books", new BooksPageHandler(controller));
        server.createContext("/books/add", new AddBookHandler(controller));
        server.createContext("/books/edit", new EditBookHandler(controller));
        server.createContext("/books/delete", new DeleteBookHandler(controller));
        server.setExecutor(null);
        server.start();
        System.out.println("Server chạy tại http://localhost:" + PORT);
    }

    static class HomeHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "Method Not Allowed", "text/plain");
                return;
            }
            HomeController hc = new HomeController();
            String view = hc.index();
            Path index = TEMPLATE_ROOT.resolve(view + ".html");
            if (!Files.exists(index)) {
                send(exchange, 404, "index.html not found", "text/plain");
                return;
            }
            byte[] content = Files.readAllBytes(index);
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            exchange.sendResponseHeaders(200, content.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(content);
            }
        }
    }

    static class BooksHandler implements HttpHandler {
        private final BookController controller;
        BooksHandler(BookController controller) {
            this.controller = controller;
        }
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "Method Not Allowed", "text/plain");
                return;
            }
            List<Book> books = controller.getBooks();
            String json = toJsonArray(books);
            send(exchange, 200, json, "application/json; charset=utf-8");
        }
    }

    static class BooksPageHandler implements HttpHandler {
        private final BookController controller;
        BooksPageHandler(BookController controller) { this.controller = controller; }
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "Method Not Allowed", "text/plain"); return;
            }
            try {
                Map<String,Object> model = new HashMap<>();
                model.put("books", controller.getBooks());
                String html = thyme.render("books", model);
                send(exchange, 200, html, "text/html; charset=utf-8");
            } catch (Exception e) {
                send(exchange, 500, "Render error: " + e.getMessage(), "text/plain");
            }
        }
    }

    static class AddBookHandler implements HttpHandler {
        private final BookController controller;
        AddBookHandler(BookController controller) { this.controller = controller; }
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    String html = thyme.render("add-book", Map.of());
                    send(exchange, 200, html, "text/html; charset=utf-8");
                    return;
                }
                if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    Map<String,String> form = parseForm(exchange);
                    controller.addBook(form.getOrDefault("title",""), form.getOrDefault("author",""));
                    redirect(exchange, "/books");
                    return;
                }
                send(exchange, 405, "Method Not Allowed", "text/plain");
            } catch (Exception e) {
                send(exchange, 500, "Error: " + e.getMessage(), "text/plain");
            }
        }
    }

    static class EditBookHandler implements HttpHandler {
        private final BookController controller;
        EditBookHandler(BookController controller) { this.controller = controller; }
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String path = exchange.getRequestURI().getPath(); // /books/edit or /books/edit/{id}
                String[] parts = path.split("/");
                Integer id = parts.length >= 4 ? Integer.parseInt(parts[3]) : null;

                if ("GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                    if (id == null) { send(exchange, 400, "Missing id", "text/plain"); return; }
                    Book book = controller.findById(id).orElse(null);
                    if (book == null) { send(exchange, 404, "Not found", "text/plain"); return; }
                    Map<String,Object> model = Map.of(
                            "id", book.getId(),
                            "title", book.getTitle(),
                            "author", book.getAuthor()
                    );
                    String html = thyme.render("edit-book", model);
                    send(exchange, 200, html, "text/html; charset=utf-8");
                    return;
                }
                if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    if (id == null) { send(exchange, 400, "Missing id", "text/plain"); return; }
                    Map<String,String> form = parseForm(exchange);
                    controller.updateBook(id, form.getOrDefault("title",""), form.getOrDefault("author",""));
                    redirect(exchange, "/books");
                    return;
                }
                send(exchange, 405, "Method Not Allowed", "text/plain");
            } catch (Exception e) {
                send(exchange, 500, "Error: " + e.getMessage(), "text/plain");
            }
        }
    }

    static class DeleteBookHandler implements HttpHandler {
        private final BookController controller;
        DeleteBookHandler(BookController controller) { this.controller = controller; }
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath(); // /books/delete/{id}
            String[] parts = path.split("/");
            if (parts.length >= 4) {
                try {
                    int id = Integer.parseInt(parts[3]);
                    controller.deleteBook(id);
                    redirect(exchange, "/books");
                } catch (Exception e) {
                    send(exchange, 400, "Bad request", "text/plain");
                }
            } else {
                send(exchange, 400, "Missing id", "text/plain");
            }
        }
    }

    private static String toJsonArray(List<Book> books) {
        return books.stream()
                .map(b -> String.format("{\"id\":%d,\"title\":\"%s\",\"author\":\"%s\"}",
                        b.getId(), escape(b.getTitle()), escape(b.getAuthor())))
                .collect(Collectors.joining(",", "[", "]"));
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void send(HttpExchange exchange, int status, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String,String> parseForm(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readAllBytes();
        String body = new String(bytes, StandardCharsets.UTF_8);
        Map<String,String> map = new HashMap<>();
        for (String pair : body.split("&")) {
            if (pair.isEmpty()) continue;
            String[] kv = pair.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(k, v);
        }
        return map;
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().add("Location", location);
        exchange.sendResponseHeaders(302, -1);
        exchange.close();
    }
}
