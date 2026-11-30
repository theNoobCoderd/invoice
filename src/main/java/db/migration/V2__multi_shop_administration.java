package db.migration;

import java.sql.*;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

public class V2__multi_shop_administration extends BaseJavaMigration {
    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        String primaryKey;
        try (ResultSet keys = connection.getMetaData().getPrimaryKeys(null, "sales_book", "membership")) {
            if (!keys.next()) throw new SQLException("Membership primary key not found");
            primaryKey = keys.getString("PK_NAME");
        }
        String quote = connection.getMetaData().getIdentifierQuoteString();
        if (quote == null || quote.isBlank()) quote = "\"";
        String quotedName = quote + primaryKey.replace(quote, quote + quote) + quote;
        try (Statement sql = connection.createStatement()) {
            sql.execute("ALTER TABLE sales_book.membership DROP CONSTRAINT " + quotedName);
            sql.execute("ALTER TABLE sales_book.membership ADD CONSTRAINT membership_user_shop_pk PRIMARY KEY (user_id, shop_id)");
            sql.execute("CREATE INDEX membership_shop_idx ON sales_book.membership(shop_id)");
            sql.execute("CREATE TABLE sales_book.platform_admin (user_id UUID PRIMARY KEY)");
            sql.execute("""
                    CREATE TABLE sales_book.admin_audit (
                      id UUID PRIMARY KEY, actor_id UUID NOT NULL, created_at TIMESTAMP WITH TIME ZONE NOT NULL,
                      action VARCHAR(30) NOT NULL, shop_id UUID NOT NULL, member_id UUID,
                      old_value VARCHAR(120), new_value VARCHAR(120)
                    )
                    """);
        }
    }
}
