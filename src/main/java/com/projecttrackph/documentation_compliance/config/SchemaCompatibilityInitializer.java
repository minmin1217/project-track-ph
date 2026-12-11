package com.projecttrackph.documentation_compliance.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Ensures existing databases created before new enum constants were added can store
 * updated AuditAction / MilestoneSubmissionStatus values without stale CHECK/ENUM constraints.
 */
@Configuration
public class SchemaCompatibilityInitializer {
    private static final Logger log = LoggerFactory.getLogger(SchemaCompatibilityInitializer.class);

    @Bean
    @Order(0)
    ApplicationRunner relaxStaleEnumConstraints(DataSource dataSource) {
        return args -> {
            try (Connection conn = dataSource.getConnection()) {
                String product = conn.getMetaData().getDatabaseProductName();
                if (product == null) return;
                String lower = product.toLowerCase(java.util.Locale.ROOT);
                if (lower.contains("h2")) {
                    dropH2CheckConstraints(conn, "AUDIT_LOGS");
                    dropH2CheckConstraints(conn, "MILESTONE_SUBMISSIONS");
                } else if (lower.contains("mysql") || lower.contains("mariadb")) {
                    try (Statement st = conn.createStatement()) {
                        st.execute("ALTER TABLE audit_logs MODIFY COLUMN action VARCHAR(60) NOT NULL");
                    } catch (Exception ex) {
                        log.debug("Skipped MySQL audit_logs.action alter: {}", ex.getMessage());
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not verify enum column compatibility on startup: {}", ex.getMessage());
            }
        };
    }

    private void dropH2CheckConstraints(Connection conn, String tableName) {
        List<String> constraintNames = new ArrayList<>();
        String sql = "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS " +
                     "WHERE UPPER(TABLE_NAME) = ? AND CONSTRAINT_TYPE = 'CHECK'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    constraintNames.add(rs.getString(1));
                }
            }
        } catch (Exception ex) {
            log.debug("Could not inspect H2 CHECK constraints for {}: {}", tableName, ex.getMessage());
            return;
        }
        for (String name : constraintNames) {
            if (!name.matches("[A-Za-z0-9_]+")) continue;
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE \"" + tableName + "\" DROP CONSTRAINT IF EXISTS \"" + name + "\"");
                log.info("Dropped stale H2 CHECK constraint {} on {}", name, tableName);
            } catch (Exception ex) {
                log.debug("Could not drop constraint {} on {}: {}", name, tableName, ex.getMessage());
            }
        }
    }
}
