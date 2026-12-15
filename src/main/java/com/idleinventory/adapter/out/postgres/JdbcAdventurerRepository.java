package com.idleinventory.adapter.out.postgres;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

public final class JdbcAdventurerRepository implements AdventurerRepository {

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public JdbcAdventurerRepository(JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = Objects.requireNonNull(jdbc, "JdbcTemplate must not be null");
        this.transactions = new TransactionTemplate(Objects.requireNonNull(transactionManager,
                "Transaction manager must not be null"));
    }

    @Override
    public void register(Adventurer adventurer) {
        requireAdventurer(adventurer);
        transactions.executeWithoutResult(status -> {
            int inserted = jdbc.update("INSERT INTO adventurers(id, name) VALUES (?, ?) ON CONFLICT (id) DO NOTHING",
                    adventurer.id(), adventurer.name());
            if (inserted == 0) {
                throw new AdventurerAlreadyExistsException(adventurer.id());
            }
            insertMaterials(adventurer);
        });
    }

    @Override
    public Optional<VersionedAdventurer> findVersionedById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        // A single statement reads the identity and all materials from one database snapshot.
        ResultSetExtractor<Optional<VersionedAdventurer>> extractor = rows -> {
            if (!rows.next()) return Optional.empty();
            var adventurer = new Adventurer(rows.getObject("id", UUID.class), rows.getString("name"));
            long version = rows.getLong("version");
            do {
                var code = rows.getString("material_code");
                if (code != null && rows.getInt("quantity") > 0) {
                    adventurer.addMaterial(code, rows.getInt("quantity"));
                }
            } while (rows.next());
            return Optional.of(new VersionedAdventurer(adventurer, version));
        };
        return jdbc.query("""
                SELECT a.id, a.name, a.version, m.material_code, m.quantity
                FROM adventurers a LEFT JOIN material_stocks m ON m.adventurer_id = a.id
                WHERE a.id = ?
                """, extractor, id);
    }

    @Override
    public void update(Adventurer adventurer, long expectedVersion) {
        requireAdventurer(adventurer);
        if (expectedVersion < 0) throw new IllegalArgumentException("Version must not be negative");
        transactions.executeWithoutResult(status -> {
            int updated = jdbc.update("UPDATE adventurers SET name = ?, version = version + 1 WHERE id = ? AND version = ?",
                    adventurer.name(), adventurer.id(), expectedVersion);
            if (updated == 0) {
                if (jdbc.queryForObject("SELECT count(*) FROM adventurers WHERE id = ?", Long.class, adventurer.id()) == 0) {
                    throw new AdventurerNotFoundException(adventurer.id());
                }
                throw new AdventurerVersionConflictException(adventurer.id());
            }
            jdbc.update("DELETE FROM material_stocks WHERE adventurer_id = ?", adventurer.id());
            insertMaterials(adventurer);
        });
    }

    private void insertMaterials(Adventurer adventurer) {
        adventurer.materialInventory().forEach((code, quantity) -> jdbc.update(
                "INSERT INTO material_stocks(adventurer_id, material_code, quantity) VALUES (?, ?, ?)",
                adventurer.id(), code, quantity));
    }

    private static void requireAdventurer(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
    }
}
