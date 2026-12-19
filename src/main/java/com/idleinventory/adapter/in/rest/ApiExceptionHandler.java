package com.idleinventory.adapter.in.rest;

import java.net.URI;
import java.util.UUID;

import com.idleinventory.application.AdventurerAlreadyExistsException;
import com.idleinventory.application.AdventurerNotFoundException;
import com.idleinventory.application.AdventurerVersionConflictException;
import com.idleinventory.application.IdempotencyConflictException;
import com.idleinventory.domain.IncompatibleSlotException;
import com.idleinventory.domain.ItemEquippedException;
import com.idleinventory.domain.InsufficientMaterialStockException;
import com.idleinventory.domain.MaterialStockOverflowException;
import com.idleinventory.domain.EquipmentItemAlreadyExistsException;
import com.idleinventory.domain.EquipmentItemNotFoundException;
import com.idleinventory.domain.EquipmentItemLockedException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(IncompatibleSlotException.class)
    public ResponseEntity<Object> incompatibleSlot(IncompatibleSlotException exception) {
        return equipmentProblem(HttpStatus.CONFLICT, "Equipment item is incompatible with this slot.", "equipment-incompatible");
    }

    @ExceptionHandler(ItemEquippedException.class)
    public ResponseEntity<Object> alreadyEquipped(ItemEquippedException exception) {
        return equipmentProblem(HttpStatus.CONFLICT, "Equipment item is already equipped.", "equipment-equipped");
    }

    @ExceptionHandler(EquipmentItemAlreadyExistsException.class)
    public ResponseEntity<Object> equipmentDuplicate(EquipmentItemAlreadyExistsException exception) {
        return equipmentProblem(HttpStatus.CONFLICT, "Equipment item already exists.", "equipment-duplicate");
    }

    @ExceptionHandler(EquipmentItemNotFoundException.class)
    public ResponseEntity<Object> equipmentNotFound(EquipmentItemNotFoundException exception) {
        return equipmentProblem(HttpStatus.NOT_FOUND, "Equipment item not found.", "equipment-not-found");
    }

    @ExceptionHandler(EquipmentItemLockedException.class)
    public ResponseEntity<Object> equipmentLocked(EquipmentItemLockedException exception) {
        return equipmentProblem(HttpStatus.CONFLICT, "Locked equipment item cannot be removed.", "equipment-locked");
    }

    private static ResponseEntity<Object> equipmentProblem(HttpStatus status, String detail, String type) {
        var body = details(status, detail);
        body.setType(URI.create("urn:idleinventory:problem:" + type));
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    @ExceptionHandler(IdempotencyConflictException.class)
    public ResponseEntity<Object> idempotencyConflict(IdempotencyConflictException exception) {
        var body = details(HttpStatus.CONFLICT, "The idempotency key was already used for a different movement.");
        body.setType(URI.create("urn:idleinventory:problem:idempotency-conflict"));
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    @ExceptionHandler(AdventurerVersionConflictException.class)
    public ResponseEntity<Object> versionConflict(AdventurerVersionConflictException exception) {
        var body = details(HttpStatus.CONFLICT, "The adventurer was modified by another operation. Refresh before trying again.");
        body.setType(URI.create("urn:idleinventory:problem:concurrent-modification"));
        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }

    @ExceptionHandler(AdventurerNotFoundException.class)
    public ResponseEntity<Object> notFound(AdventurerNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "Adventurer not found.");
    }

    @ExceptionHandler(AdventurerAlreadyExistsException.class)
    public ResponseEntity<Object> duplicate(AdventurerAlreadyExistsException exception) {
        return problem(HttpStatus.CONFLICT, "An adventurer with this id already exists.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Object> invalidInput(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, "The request contains missing or invalid data.");
    }

    @ExceptionHandler(InsufficientMaterialStockException.class)
    public ResponseEntity<Object> insufficientStock(InsufficientMaterialStockException exception) {
        return problem(HttpStatus.CONFLICT, "Insufficient material stock.");
    }

    @ExceptionHandler(MaterialStockOverflowException.class)
    public ResponseEntity<Object> stockOverflow(MaterialStockOverflowException exception) {
        return problem(HttpStatus.CONFLICT, "Material stock exceeds the maximum quantity.");
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var detail = switch (status.value()) {
            case 400 -> "The request contains missing or invalid data, or malformed JSON.";
            case 415 -> "The request Content-Type must be application/json.";
            default -> "The request could not be processed.";
        };
        return super.handleExceptionInternal(exception, details(status, detail), headers, status, request);
    }

    private static ResponseEntity<Object> problem(HttpStatus status, String detail) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(details(status, detail));
    }

    private static ProblemDetail details(HttpStatusCode status, String detail) {
        var problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:idleinventory:problem:http-" + status.value()));
        problem.setInstance(URI.create("urn:uuid:" + UUID.randomUUID()));
        return problem;
    }
}
