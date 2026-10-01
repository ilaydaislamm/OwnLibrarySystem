import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.ArrayList;
import java.util.Properties;

public class DBOperations {
    private String userName = "root";
    private String password = "";
    private String dbUrl = "jdbc:mysql://localhost:3306/kitaplik";

    public DBOperations() {
        loadConfig();
    }

    private void loadConfig() {
        Properties props = new Properties();

        Path file = Path.of(System.getProperty("user.dir"), "config.properties");
        try {
            if (Files.isRegularFile(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    props.load(in);
                }
                if (props.containsKey("db.url")) dbUrl = props.getProperty("db.url").trim();
                if (props.containsKey("db.user")) userName = props.getProperty("db.user").trim();
                if (props.containsKey("db.password")) password = props.getProperty("db.password");
            }
        } catch (Exception e) {
            throw new RuntimeException("config.properties okunamadı: " + e.getMessage(), e);
        }

        String fromEnvUrl = System.getenv("DB_URL");
        String fromEnvUser = System.getenv("DB_USER");
        String fromEnvPass = System.getenv("DB_PASSWORD");
        if (fromEnvUrl != null && !fromEnvUrl.isBlank()) dbUrl = fromEnvUrl.trim();
        if (fromEnvUser != null && !fromEnvUser.isBlank()) userName = fromEnvUser.trim();
        if (fromEnvPass != null) password = fromEnvPass;

        if (password == null || password.isEmpty()) {
            throw new RuntimeException(
                    "Veritabanı şifresi tanımlı değil. "
                            + "Proje kökünde config.properties oluşturun (config.properties.example dosyasına bakın) "
                            + "veya DB_PASSWORD ortam değişkeni verin."
            );
        }
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(dbUrl, userName, password);
    }

    public ArrayList<Book> getData(Connection c, String sqlMessage) {
        ArrayList<Book> books = new ArrayList<Book>();
        ResultSet resultset;
        Statement statement;
        try {
            statement = c.createStatement();
            resultset = statement.executeQuery(sqlMessage);
            while(resultset.next()) {
                String name = resultset.getString("kitap_adi");
                String author = resultset.getString("yazar_adi");
                String category = resultset.getString("Kategori");
                boolean situation = resultset.getBoolean("Okundu");

                Book newBook = new Book(name,author,category,situation);
                books.add(newBook);
            }
        }catch (SQLException e){
            System.out.println(e.getMessage());
        }

        return books;
    }

    public void setData(Connection c,Book newBook) throws SQLException{
        PreparedStatement statement = null;
        String message = "insert into kitaplik.mylibrary (kitap_adi,yazar_adi,kategori,Okundu) values(?,?,?,?)";

        try {
            statement = c.prepareStatement(message);
            statement.setString(1,newBook.name);
            statement.setString(2, newBook.author);
            statement.setString(3,newBook.category);
            statement.setBoolean(4, newBook.situation);
            statement.executeUpdate();
        }catch(SQLException e) {
            System.out.println(e.getMessage());
        }

        System.out.println("Kayıt eklendi");

    }


    public void updateData(Connection c,String message) {
        PreparedStatement statement = null;
        try {
            statement = c.prepareStatement(message);
            statement.executeUpdate();
            System.out.println("Kayıt güncellendi");
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}
