import java.sql.*;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
void main() throws SQLException {

    BookOperation op = new BookOperation();

    ArrayList<Book> liste = op.tümKitaplar();

    for(int i = 0;i < liste.size();i++) {
        System.out.println(liste.get(i).name);
    }
}
