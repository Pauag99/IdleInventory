package com.idleinventory.configuration;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import javax.sql.DataSource;

import com.idleinventory.adapter.out.postgres.JdbcAdventurerRepository;
import com.idleinventory.application.port.out.AdventurerRepository;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PostgresMigrationTest {

    @Test
    void versionMigrationPreservesExistingAdventurerAndMaterials() throws SQLException {
        String schema = "issue26_" + UUID.randomUUID().toString().replace("-", "");
        try (var isolated = dataSource.getConnection()) {
            var originalSchema = isolated.getSchema();
            var migrationDataSource = new SingleConnectionDataSource(isolated, true);
            try {
                Flyway.configure().dataSource(migrationDataSource).schemas(schema).defaultSchema(schema)
                        .target("2").load().migrate();
                try (var old = migrationDataSource.getConnection()) {
                    old.setSchema(schema);
                    try (var insert = old.prepareStatement("INSERT INTO adventurers(id, name) VALUES (?, ?)")) {
                        insert.setObject(1, id); insert.setString(2, "Existing adventurer"); insert.executeUpdate();
                    }
                    try (var insert = old.prepareStatement("INSERT INTO material_stocks VALUES (?, ?, ?)")) {
                        insert.setObject(1, id); insert.setString(2, "ORE"); insert.setInt(3, 5); insert.executeUpdate();
                    }
                }
                Flyway.configure().dataSource(migrationDataSource).schemas(schema).defaultSchema(schema).load().migrate();
                try (var upgraded = migrationDataSource.getConnection()) {
                    upgraded.setSchema(schema);
                    try (var statement = upgraded.prepareStatement("""
                            SELECT a.name, a.version, m.quantity FROM adventurers a
                            JOIN material_stocks m ON m.adventurer_id = a.id WHERE a.id = ?
                            """)) {
                        statement.setObject(1, id);
                        try (var rows = statement.executeQuery()) {
                            assertThat(rows.next()).isTrue();
                            assertThat(rows.getString(1)).isEqualTo("Existing adventurer");
                            assertThat(rows.getLong(2)).isZero();
                            assertThat(rows.getInt(3)).isEqualTo(5);
                        }
                    }
                }
            } finally {
                isolated.setSchema(originalSchema);
                try (var statement = isolated.createStatement()) {
                    // Identifier is generated above, contains only a fixed prefix and hexadecimal digits.
                    statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
                }
            }
        }
    }

    @Autowired private DataSource dataSource;
    @Autowired private Flyway flyway;
    @Autowired private AdventurerRepository repository;
    private Connection connection;
    private final UUID id = UUID.randomUUID();

    @BeforeEach
    void beginTransaction() throws SQLException {
        connection = dataSource.getConnection();
        connection.setAutoCommit(false);
        execute("INSERT INTO adventurers(id, name) VALUES (?, ?)", id, "Ada");
    }

    @AfterEach
    void rollback() throws SQLException {
        if (connection != null) {
            try { connection.rollback(); } finally { connection.close(); }
        }
    }

    @Test
    void migrationsAreRecordedAndNotRepeated() throws SQLException {
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        assertThat(flyway.info().applied()).hasSize(3);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("3");
        assertThat(repository).isInstanceOf(JdbcAdventurerRepository.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n", "\u2003", "\u001c", "\u3000"})
    void rejectsBlankOrNullNames(String name) throws SQLException {
        rejects(name == null ? "23502" : "23514",
                "INSERT INTO adventurers(id, name) VALUES (?, ?)", UUID.randomUUID(), name);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n", "\u2003", "\u001c", "\u3000"})
    void rejectsBlankOrNullCodes(String code) throws SQLException {
        rejects(code == null ? "23502" : "23514",
                "INSERT INTO material_stocks VALUES (?, ?, ?)", id, code, 1);
    }

    @Test
    void protectsQuantitiesAndRequiredValues() throws SQLException {
        rejects("23514", "INSERT INTO material_stocks VALUES (?, ?, ?)", id, "ORE", -1);
        rejects("23502", "INSERT INTO material_stocks VALUES (?, ?, ?)", id, "ORE", null);
        rejects("23502", "INSERT INTO adventurers(id, name) VALUES (?, ?)", null, "Ada");
        rejects("23502", "INSERT INTO material_stocks VALUES (?, ?, ?)", null, "ORE", 1);
        execute("INSERT INTO material_stocks VALUES (?, ?, ?)", id, "ZERO", 0);
        execute("INSERT INTO material_stocks VALUES (?, ?, ?)", id, "MAX", Integer.MAX_VALUE);
    }

    @Test
    void enforcesPrimaryAndForeignKeys() throws SQLException {
        rejects("23505", "INSERT INTO adventurers(id, name) VALUES (?, ?)", id, "Replacement");
        rejects("23503", "INSERT INTO material_stocks VALUES (?, ?, ?)", UUID.randomUUID(), "ORE", 1);
        execute("INSERT INTO material_stocks VALUES (?, ?, ?)", id, "ORE", 1);
        rejects("23505", "INSERT INTO material_stocks VALUES (?, ?, ?)", id, "ORE", 2);
    }

    @Test
    void preservesExactCodesAndCase() throws SQLException {
        for (var code : new String[]{"ORE", "ore", " ORE "}) {
            execute("INSERT INTO material_stocks VALUES (?, ?, ?)", id, code, 1);
        }
        try (var statement = connection.prepareStatement(
                "SELECT material_code FROM material_stocks WHERE adventurer_id = ? ORDER BY material_code")) {
            statement.setObject(1, id);
            try (var rows = statement.executeQuery()) {
                for (var expected : new String[]{" ORE ", "ORE", "ore"}) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getString(1)).isEqualTo(expected);
                }
                assertThat(rows.next()).isFalse();
            }
        }
    }

    private void rejects(String state, String sql, Object... values) throws SQLException {
        var savepoint = connection.setSavepoint();
        try {
            assertThatThrownBy(() -> execute(sql, values)).isInstanceOf(SQLException.class)
                    .satisfies(error -> assertThat(((SQLException) error).getSQLState()).isEqualTo(state));
        } finally {
            connection.rollback(savepoint);
            connection.releaseSavepoint(savepoint);
        }
    }

    private void execute(String sql, Object... values) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < values.length; index++) statement.setObject(index + 1, values[index]);
            statement.executeUpdate();
        }
    }
}
