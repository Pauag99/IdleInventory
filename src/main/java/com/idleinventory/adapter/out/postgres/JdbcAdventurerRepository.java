package com.idleinventory.adapter.out.postgres;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import com.idleinventory.application.port.in.MaterialView;
import com.idleinventory.application.port.out.MaterialMovement;
import com.idleinventory.application.port.out.MovementReceipt;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.port.out.VersionedAdventurer;
import com.idleinventory.application.port.out.AdventurerRepository;
import com.idleinventory.domain.Adventurer;
import com.idleinventory.domain.EquipmentItem;
import com.idleinventory.domain.EquipmentSlot;
import com.idleinventory.domain.EquipmentType;
import org.springframework.dao.DataIntegrityViolationException;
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
    public MaterialView executeMovement(MaterialMovement movement, Function<VersionedAdventurer, MaterialView> change) {
        return transactions.execute(status -> {
            // Avoid translating an unknown adventurer into a foreign-key failure.
            if (jdbc.queryForObject("SELECT count(*) FROM adventurers WHERE id = ?", Long.class, movement.adventurerId()) == 0) {
                throw new AdventurerNotFoundException(movement.adventurerId());
            }
            // The unique key waits for an in-flight identical key, also across application instances.
            int claimed = jdbc.update("""
                    INSERT INTO movement_receipts(adventurer_id, idempotency_key, operation, material_code, amount)
                    VALUES (?, ?, ?, ?, ?) ON CONFLICT (adventurer_id, idempotency_key) DO NOTHING
                    """, movement.adventurerId(), movement.key(), movement.operation().name(), movement.materialCode(), movement.amount());
            if (claimed == 0) {
                return jdbc.queryForObject("""
                        SELECT operation, material_code, amount, result_quantity FROM movement_receipts
                        WHERE adventurer_id = ? AND idempotency_key = ?
                        """, (rows, index) -> new MovementReceipt(new MaterialMovement(movement.adventurerId(), movement.key(),
                                MaterialMovement.Operation.valueOf(rows.getString("operation")), rows.getString("material_code"),
                                rows.getInt("amount")), new MaterialView(movement.adventurerId(), rows.getString("material_code"),
                                rows.getInt("result_quantity"))).replay(movement), movement.adventurerId(), movement.key());
            }
            var snapshot = findVersionedById(movement.adventurerId()).orElseThrow(() -> new AdventurerNotFoundException(movement.adventurerId()));
            var result = change.apply(snapshot);
            update(snapshot.adventurer(), snapshot.version());
            jdbc.update("UPDATE movement_receipts SET result_quantity = ? WHERE adventurer_id = ? AND idempotency_key = ?",
                    result.quantity(), movement.adventurerId(), movement.key());
            return result;
        });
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
            insertEquipment(adventurer);
        });
    }

    @Override
    public Optional<VersionedAdventurer> findVersionedById(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("Adventurer id must not be null");
        }
        // UNION ALL reads the complete aggregate in one statement/snapshot without multiplying
        // materials by equipment rows, as a join between both collections would do.
        ResultSetExtractor<Optional<VersionedAdventurer>> extractor = rows -> {
            if (!rows.next()) return Optional.empty();
            var adventurer = new Adventurer(rows.getObject("id", UUID.class), rows.getString("name"));
            long version = rows.getLong("version");
            var assignments = new HashMap<UUID, EnumSet<EquipmentSlot>>();
            do {
                var code = rows.getString("material_code");
                if (code != null && rows.getInt("quantity") > 0) {
                    adventurer.addMaterial(code, rows.getInt("quantity"));
                }
                var itemId = rows.getObject("equipment_id", UUID.class);
                var slot = rows.getString("slot");
                if (slot != null) {
                    assignments.computeIfAbsent(itemId, ignored -> EnumSet.noneOf(EquipmentSlot.class))
                            .add(EquipmentSlot.valueOf(slot));
                } else if (itemId != null) {
                    var type = rows.getString("item_type");
                    EquipmentType classification = type.equals("WEAPON")
                            ? new EquipmentType.Weapon(EquipmentType.WeaponType.valueOf(rows.getString("weapon_type")),
                                    EquipmentType.Grip.valueOf(rows.getString("grip")))
                            : EquipmentType.Gear.valueOf(type);
                    var item = new EquipmentItem(itemId, rows.getString("equipment_code"), classification);
                    if (rows.getBoolean("locked")) item.lock();
                    adventurer.addEquipment(item);
                }
            } while (rows.next());
            // Validate the full set before equip can silently fill a missing hand.
            assignments.forEach((itemId, slots) -> {
                var target = slots.iterator().next();
                if (!adventurer.getEquipment(itemId).type().slotsFor(target).equals(slots)) {
                    throw new DataIntegrityViolationException("Invalid slots for equipment " + itemId + ": " + slots);
                }
                adventurer.equip(itemId, target);
            });
            return Optional.of(new VersionedAdventurer(adventurer, version));
        };
        return jdbc.query("""
                WITH target AS (SELECT id, name, version FROM adventurers WHERE id = ?)
                SELECT a.id, a.name, a.version, m.material_code, m.quantity,
                       NULL::uuid AS equipment_id, NULL::text AS equipment_code, NULL::boolean AS locked,
                       NULL::text AS item_type, NULL::text AS weapon_type, NULL::text AS grip, NULL::text AS slot
                FROM target a LEFT JOIN material_stocks m ON m.adventurer_id = a.id
                UNION ALL
                SELECT a.id, a.name, a.version, NULL::text, NULL::integer,
                       e.equipment_id, e.equipment_code, e.locked, e.item_type, e.weapon_type, e.grip, NULL
                FROM target a JOIN equipment_items e ON e.adventurer_id = a.id
                UNION ALL
                SELECT a.id, a.name, a.version, NULL, NULL, s.equipment_id, NULL, NULL, NULL, NULL, NULL, s.slot
                FROM target a JOIN equipment_slots s ON s.adventurer_id = a.id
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
            jdbc.update("DELETE FROM equipment_items WHERE adventurer_id = ?", adventurer.id());
            insertMaterials(adventurer);
            insertEquipment(adventurer);
        });
    }

    private void insertMaterials(Adventurer adventurer) {
        adventurer.materialInventory().forEach((code, quantity) -> jdbc.update(
                "INSERT INTO material_stocks(adventurer_id, material_code, quantity) VALUES (?, ?, ?)",
                adventurer.id(), code, quantity));
    }

    private void insertEquipment(Adventurer adventurer) {
        var items = new HashMap<>(adventurer.equipmentInventory());
        var slots = new EnumMap<EquipmentSlot, UUID>(EquipmentSlot.class);
        for (var slot : EquipmentSlot.values()) {
            adventurer.equippedAt(slot).ifPresent(item -> {
                items.putIfAbsent(item.id(), item);
                slots.put(slot, item.id());
            });
        }
        items.values().forEach(item -> insertItem(adventurer.id(), item));
        slots.forEach((slot, itemId) -> jdbc.update(
                "INSERT INTO equipment_slots(adventurer_id, slot, equipment_id) VALUES (?, ?, ?)",
                adventurer.id(), slot.name(), itemId));
    }

    private void insertItem(UUID adventurerId, EquipmentItem item) {
        String sql = """
                INSERT INTO equipment_items(adventurer_id, equipment_id, equipment_code, locked,
                                            item_type, weapon_type, grip)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        switch (item.type()) {
            case EquipmentType.Gear gear -> jdbc.update(sql, adventurerId, item.id(), item.equipmentCode(),
                    item.isLocked(), gear.name(), null, null);
            case EquipmentType.Weapon weapon -> jdbc.update(sql, adventurerId, item.id(), item.equipmentCode(),
                    item.isLocked(), "WEAPON", weapon.type().name(), weapon.grip().name());
        }
    }

    private static void requireAdventurer(Adventurer adventurer) {
        if (adventurer == null) {
            throw new IllegalArgumentException("Adventurer must not be null");
        }
    }
}
