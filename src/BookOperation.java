import java.sql.*;
import java.util.ArrayList;


public class BookOperation {

    DBOperations operator = new DBOperations();

    Connection c = operator.getConnection();

    public BookOperation() throws SQLException {
    }

    public ArrayList<Book> tümKitaplar() {
        return operator.getData(c,"select * from kitaplik.mylibrary");
    }

    public ArrayList<Book> okunanKitaplar() {
        return operator.getData(c,"select * from kitaplik.mylibrary where Okundu = 1");
    }

    public ArrayList<Book> okunmayanKitaplar() {
        return operator.getData(c,"select * from kitaplik.mylibrary where Okundu = 0");
    }

    public ArrayList<Book> kategorikKitaplar(String kategori){
        String message = "select * from kitaplik.mylibrary where kategori = '" + kategori + "'";
        return operator.getData(c,message);
    }

    public ArrayList<Book> yazarKitaplar(String yazar_adi){
        String message = "select * from kitaplik.mylibrary where yazar_adi = '" + yazar_adi + "'";
        return operator.getData(c,message);
    }

    public void makeOkundu(String kitap_adi) {
        String message = """
                UPDATE kitaplik.mylibrary
                SET Okundu = 1 
                WHERE kitap_adi = '%s'
                """.formatted(kitap_adi);
        operator.updateData(c,message);
    }
}
