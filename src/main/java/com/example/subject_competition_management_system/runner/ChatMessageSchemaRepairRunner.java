package com.example.subject_competition_management_system.runner;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

@Component
public class ChatMessageSchemaRepairRunner implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;

    public ChatMessageSchemaRepairRunner(JdbcTemplate jdbcTemplate, DataSource dataSource) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataSource = dataSource;
    }

    @Override
    public void run(String... args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            if (columnExists(metaData, "chat_messages", "ai_payload")) {
                return;
            }

            String databaseProduct = metaData.getDatabaseProductName();
            if (databaseProduct != null && databaseProduct.toLowerCase().contains("mysql")) {
                jdbcTemplate.execute("ALTER TABLE chat_messages ADD COLUMN ai_payload LONGTEXT NULL AFTER content");
            } else {
                jdbcTemplate.execute("ALTER TABLE chat_messages ADD COLUMN ai_payload CLOB");
            }
            System.out.println(">>> [ChatMessageSchemaRepairRunner] Added chat_messages.ai_payload column.");
        } catch (Exception ex) {
            System.out.println(">>> [ChatMessageSchemaRepairRunner] Skipped schema repair: " + ex.getMessage());
        }
    }

    private boolean columnExists(DatabaseMetaData metaData, String tableName, String columnName) throws Exception {
        try (ResultSet columns = metaData.getColumns(null, null, tableName, columnName)) {
            if (columns.next()) {
                return true;
            }
        }
        try (ResultSet columns = metaData.getColumns(null, null, tableName.toUpperCase(), columnName.toUpperCase())) {
            return columns.next();
        }
    }
}
