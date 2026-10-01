import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public final class JsonUtil {

    private JsonUtil() {}

    public static String booksToJson(ArrayList<Book> books) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < books.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append(bookToJson(books.get(i)));
        }
        sb.append("]");
        return sb.toString();
    }

    public static String bookToJson(Book book) {
        return "{"
                + "\"name\":" + quote(book.name) + ","
                + "\"author\":" + quote(book.author) + ","
                + "\"category\":" + quote(book.category) + ","
                + "\"situation\":" + book.situation
                + "}";
    }

    public static String quote(String s) {
        if (s == null) return "null";
        return "\"" + s
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                + "\"";
    }

    public static Map<String, String> parseObject(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        if (json == null || json.isBlank()) return out;
        String body = json.trim();
        if (body.startsWith("{")) body = body.substring(1);
        if (body.endsWith("}")) body = body.substring(0, body.length() - 1);

        for (String part : body.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")) {
            int colon = part.indexOf(':');
            if (colon < 0) continue;
            String key = unquote(part.substring(0, colon).trim());
            String value = part.substring(colon + 1).trim();
            out.put(key, "true".equals(value) || "false".equals(value) ? value : unquote(value));
        }
        return out;
    }

    private static String unquote(String s) {
        s = s.trim();
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
            return s.substring(1, s.length() - 1)
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
        }
        return s;
    }
}
