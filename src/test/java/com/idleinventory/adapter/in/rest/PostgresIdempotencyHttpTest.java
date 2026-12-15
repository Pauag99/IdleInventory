package com.idleinventory.adapter.in.rest;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;

@EnabledIfEnvironmentVariable(named = "POSTGRES_TESTS", matches = "true")
@ActiveProfiles("postgres")
class PostgresIdempotencyHttpTest extends IdempotencyHttpTest {}
