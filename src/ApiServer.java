import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.Executors;

/**
 * Mevcut BookOperation / DBOperations sınıflarını değiştirmeden web arayüzü sunar.
 */
public class ApiServer {

    private static final int PORT = 8080;
    private final BookOperation books;
    private final Object lock = new Object();
    private final Path webRoot;

    public ApiServer(BookOperation books, Path webRoot) {
        this.books = books;
        this.webRoot = webRoot;
    }

    public static void main(String[] args) throws Exception {
        BookOperation op = new BookOperation();
        Path web = Path.of("web").toAbsolutePath().normalize();
        if (!Files.isDirectory(web)) {
            web = Path.of(System.getProperty("user.dir"), "web").toAbsolutePath();
        }
        new ApiServer(op, web).start();
        System.out.println("MyLibrary: http://localhost:" + PORT);
    }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
    }

    private void handleApi(HttpExchange ex) throws IOException {
        if ("OPTIONS".equalsIgnoreCase(ex.getRequestMethod())) {
            cors(ex);
            ex.sendResponseHeaders(204, -1);
            ex.close();
            return;
        }

        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();

        try {
            switch (method + " " + path) {
                case "GET /api/health" -> json(ex, 200, "{\"ok\":true}");
                case "GET /api/books" -> getBooks(ex);
                case "GET /api/stats" -> getStats(ex);
                case "GET /api/categories" -> getCategories(ex);
                case "GET /api/authors" -> getAuthors(ex);
                case "POST /api/books" -> postBook(ex);
                case "POST /api/books/mark-read" -> markRead(ex);
                default -> json(ex, 404, "{\"error\":\"Bulunamadı\"}");
            }
        } catch (SQLException e) {
            json(ex, 500, "{\"error\":" + JsonUtil.quote("Veritabanı: " + e.getMessage()) + "}");
        } catch (IllegalArgumentException e) {
            json(ex, 400, "{\"error\":" + JsonUtil.quote(e.getMessage()) + "}");
        }
    }

    private void getBooks(HttpExchange ex) throws IOException, SQLException {
        Map<String, String> q = query(ex);
        String filter = q.getOrDefault("filter", "all");
        String category = q.getOrDefault("category", "").trim();
        String author = q.getOrDefault("author", "").trim();

        ArrayList<Book> list;
        synchronized (lock) {
            if (!author.isEmpty()) {
                list = books.yazarKitaplar(author);
            } else if (!category.isEmpty()) {
                list = books.kategorikKitaplar(category);
            } else {
                list = switch (filter) {
                    case "read" -> books.okunanKitaplar();
                    case "unread" -> books.okunmayanKitaplar();
                    default -> books.tümKitaplar();
                };
            }
            if (!author.isEmpty() || !category.isEmpty()) {
                if ("read".equals(filter)) {
                    list.removeIf(b -> !b.situation);
                } else if ("unread".equals(filter)) {
                    list.removeIf(b -> b.situation);
                }
            }
        }
        json(ex, 200, "{\"books\":" + JsonUtil.booksToJson(list) + "}");
    }

    private void getStats(HttpExchange ex) throws IOException, SQLException {
        ArrayList<Book> all;
        synchronized (lock) {
            all = books.tümKitaplar();
        }
        int read = 0;
        for (Book b : all) if (b.situation) read++;
        json(ex, 200, "{\"total\":" + all.size() + ",\"read\":" + read + ",\"unread\":" + (all.size() - read) + "}");
    }

    private void getCategories(HttpExchange ex) throws IOException, SQLException {
        ArrayList<Book> all;
        synchronized (lock) {
            all = books.tümKitaplar();
        }
        Set<String> cats = new TreeSet<>();
        for (Book b : all) {
            if (b.category != null && !b.category.isBlank()) cats.add(b.category);
        }
        StringBuilder arr = new StringBuilder("[");
        int i = 0;
        for (String c : cats) {
            if (i++ > 0) arr.append(",");
            arr.append(JsonUtil.quote(c));
        }
        json(ex, 200, "{\"categories\":" + arr + "}");
    }

    private void getAuthors(HttpExchange ex) throws IOException, SQLException {
        ArrayList<Book> all;
        synchronized (lock) {
            all = books.tümKitaplar();
        }
        Set<String> authors = new TreeSet<>();
        for (Book b : all) {
            if (b.author != null && !b.author.isBlank()) authors.add(b.author);
        }
        StringBuilder arr = new StringBuilder("[");
        int i = 0;
        for (String a : authors) {
            if (i++ > 0) arr.append(",");
            arr.append(JsonUtil.quote(a));
        }
        json(ex, 200, "{\"authors\":" + arr + "}");
    }

    private void postBook(HttpExchange ex) throws IOException, SQLException {
        Map<String, String> body = JsonUtil.parseObject(readBody(ex));
        String name = trim(body.get("name"));
        String author = trim(body.get("author"));
        String category = trim(body.get("category"));
        if (name == null || author == null || category == null) {
            throw new IllegalArgumentException("name, author ve category zorunlu");
        }
        boolean situation = "true".equalsIgnoreCase(body.get("situation"));
        Book book = new Book(name, author, category, situation);

        DBOperations db = new DBOperations();
        Connection c = db.getConnection();
        try {
            db.setData(c, book);
        } finally {
            c.close();
        }
        json(ex, 201, "{\"message\":\"Kayıt eklendi\"}");
    }

    private void markRead(HttpExchange ex) throws IOException, SQLException {
        Map<String, String> body = JsonUtil.parseObject(readBody(ex));
        String name = trim(body.get("name"));
        if (name == null) throw new IllegalArgumentException("name zorunlu");
        synchronized (lock) {
            books.makeOkundu(name);
        }
        json(ex, 200, "{\"message\":\"Kayıt güncellendi\"}");
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        if (!"GET".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(405, -1);
            ex.close();
            return;
        }
        String path = ex.getRequestURI().getPath();
        if ("/".equals(path) || path.isEmpty()) path = "/index.html";

        Path file = webRoot.resolve(path.substring(1)).normalize();
        if (!file.startsWith(webRoot) || !Files.isRegularFile(file)) {
            ex.sendResponseHeaders(404, -1);
            ex.close();
            return;
        }

        String ct = "application/octet-stream";
        String n = file.getFileName().toString();
        if (n.endsWith(".html")) ct = "text/html; charset=utf-8";
        else if (n.endsWith(".css")) ct = "text/css; charset=utf-8";
        else if (n.endsWith(".js")) ct = "application/javascript; charset=utf-8";

        byte[] bytes = Files.readAllBytes(file);
        var h = ex.getResponseHeaders();
        h.set("Content-Type", ct);
        if (n.endsWith(".html") || n.endsWith(".css") || n.endsWith(".js")) {
            h.set("Cache-Control", "no-cache, no-store, must-revalidate");
        }
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String trim(String s) {
        if (s == null || s.isBlank()) return null;
        return s.trim();
    }

    private static Map<String, String> query(HttpExchange ex) {
        Map<String, String> out = new LinkedHashMap<>();
        String raw = ex.getRequestURI().getRawQuery();
        if (raw == null) return out;
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            out.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return out;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static void json(HttpExchange ex, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        cors(ex);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void cors(HttpExchange ex) {
        var h = ex.getResponseHeaders();
        h.set("Access-Control-Allow-Origin", "*");
        h.set("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        h.set("Access-Control-Allow-Headers", "Content-Type");
    }
}
