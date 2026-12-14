package com.chemlab.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Sua cau truc CSDL ma spring.jpa.hibernate.ddl-auto=update KHONG tu lam duoc
 * (update chi them bang / cot moi, khong sua kieu cot da co).
 *
 * Truong hop can sua: CSDL MySQL tao tu truoc co cot users.role kieu ENUM('STUDENT','TEACHER','ADMIN')
 * (Hibernate 6 mac dinh tao ENUM tren MySQL). Khi them vai tro CHECKER, luu tai khoan kiem duyet vien
 * se loi "Data truncated for column 'role'". Doi cot sang VARCHAR(20) cho khop voi mapping moi
 * trong User.java. Chay truoc DataSeeder; voi H2 (moi lan khoi dong tao lai bang) thi bo qua.
 */
@Component
@Order(0)
public class SchemaMigration implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaMigration.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public SchemaMigration(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        try (Connection connection = dataSource.getConnection()) {
            String product = connection.getMetaData().getDatabaseProductName();
            if (product == null || !product.toLowerCase().contains("mysql")) return;
        } catch (Exception e) {
            log.warn("Khong doc duoc thong tin CSDL, bo qua SchemaMigration: {}", e.getMessage());
            return;
        }
        try {
            String type = jdbcTemplate.query(
                    "SELECT COLUMN_TYPE FROM information_schema.COLUMNS "
                  + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'users' AND COLUMN_NAME = 'role'",
                    rs -> rs.next() ? rs.getString(1) : null);
            if (type != null && type.toLowerCase().startsWith("enum") && !type.toUpperCase().contains("'CHECKER'")) {
                jdbcTemplate.execute("ALTER TABLE users MODIFY COLUMN role VARCHAR(20) NOT NULL");
                log.info("Da doi cot users.role tu {} sang VARCHAR(20) de ho tro vai tro CHECKER", type);
            }
        } catch (Exception e) {
            log.warn("Khong doi duoc kieu cot users.role, hay chay tay: "
                    + "ALTER TABLE users MODIFY COLUMN role VARCHAR(20) NOT NULL. Loi: {}", e.getMessage());
        }
    }
}
