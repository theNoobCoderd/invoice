package org.example;

import java.sql.DriverManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MigrationUpgradeTest {
    @Test
    void preservesExistingMembershipAndSalesDuringUpgrade() throws Exception {
        String url = System.getProperty("upgrade.jdbc.url",
                "jdbc:h2:mem:upgrade;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
        String user = System.getProperty("upgrade.jdbc.user", "sa");
        String password = System.getProperty("upgrade.jdbc.password", "");
        var old = Flyway.configure().dataSource(url, user, password).schemas("sales_book")
                .defaultSchema("sales_book").target("1").load();
        old.migrate();
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO sales_book.shop(id,name) VALUES
                    ('22222222-2222-2222-2222-222222222222','Old shop'),
                    ('44444444-4444-4444-4444-444444444444','Second shop')
                    """);
            statement.execute("""
                    INSERT INTO sales_book.membership(user_id,shop_id) VALUES
                    ('11111111-1111-1111-1111-111111111111','22222222-2222-2222-2222-222222222222')
                    """);
            statement.execute("""
                    INSERT INTO sales_book.menu_item(id,shop_id,name,price,active,version) VALUES
                    ('66666666-6666-6666-6666-666666666666','22222222-2222-2222-2222-222222222222','Coffee',10.10,true,0)
                    """);
            statement.execute("""
                    INSERT INTO sales_book.sale(id,shop_id,created_by,created_at,total,request_id,request_hash,status,void_reason,voided_by,voided_at)
                    VALUES ('77777777-7777-7777-7777-777777777777','22222222-2222-2222-2222-222222222222',
                    '11111111-1111-1111-1111-111111111111',CURRENT_TIMESTAMP,10.10,
                    '88888888-8888-8888-8888-888888888888','test','VOIDED','Mistake',
                    '11111111-1111-1111-1111-111111111111',CURRENT_TIMESTAMP)
                    """);
            statement.execute("""
                    INSERT INTO sales_book.sale_line(id,sale_id,item_id,item_name,unit_price,quantity,line_total)
                    VALUES ('99999999-9999-9999-9999-999999999999','77777777-7777-7777-7777-777777777777',
                    '66666666-6666-6666-6666-666666666666','Coffee',10.10,1,10.10)
                    """);
        }
        Flyway.configure().dataSource(url, user, password).schemas("sales_book")
                .defaultSchema("sales_book").load().migrate();
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            statement.execute("""
                    INSERT INTO sales_book.membership(user_id,shop_id) VALUES
                    ('11111111-1111-1111-1111-111111111111','44444444-4444-4444-4444-444444444444')
                    """);
            try (var result = statement.executeQuery("""
                    SELECT (SELECT count(*) FROM sales_book.membership),
                    (SELECT count(*) FROM sales_book.sale WHERE total = 10.10 AND status = 'VOIDED' AND void_reason = 'Mistake'),
                    (SELECT count(*) FROM sales_book.sale_line WHERE item_name = 'Coffee')
                    """)) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(2);
                assertThat(result.getInt(2)).isEqualTo(1);
                assertThat(result.getInt(3)).isEqualTo(1);
            }
        }
    }
}
