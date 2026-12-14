package com.idleinventory.configuration;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

import javax.sql.DataSource;

import com.idleinventory.adapter.out.memory.InMemoryAdventurerRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
class PostgresMigrationTest {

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
        assertThat(flyway.info().applied()).hasSize(2);
        assertThat(flyway.info().current().getVersion().getVersion()).isEqualTo("2");
        assertThat(repository).isInstanceOf(InMemoryAdventurerRepository.class);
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
